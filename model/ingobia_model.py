# -*- coding: utf-8 -*-
"""Ingobia on-device command model: hashed character/word n-gram features + a multinomial linear head,
trained with AdaGrad on CPU, exported as an int8 sparse table small enough to ship in the APK.

No neural framework, no GPU, no network at inference. The feature space is fixed and hashed, so the
exported model is a table of (bucket, weight) pairs that a phone can load and dot in microseconds.
"""
import os, re, zlib, json, random, time
import numpy as np

D = 1 << 18          # feature buckets (262,144)
MAXF = 48            # features kept per sentence
LABELS = ['CALL','SEND','STATUS','OPEN','SEARCH','TORCH','CALC','ALARM','TIMER','REMIND','NOTE','CALENDAR','VOLUME','OTHER']
LI = {l: i for i, l in enumerate(LABELS)}

DIAC = re.compile(r'[\u064B-\u0652\u0670\u0640]')
def norm(s):
    s = DIAC.sub('', s)
    for a, b in (('أ','ا'),('إ','ا'),('آ','ا'),('ى','ي'),('ة','ه'),('ؤ','و'),('ئ','ي')):
        s = s.replace(a, b)
    s = re.sub(r'[^\w\s\u0600-\u06FF]', ' ', s)
    return re.sub(r'\s+', ' ', s).strip()

_tc = {}
def h(x):
    return zlib.crc32(x.encode('utf-8')) & (D - 1)

def token_buckets(tok):
    f = _tc.get(tok)
    if f is not None:
        return f
    out = [h('w:' + tok)]
    t = '^' + tok + '$'
    for n in (3, 4):
        for i in range(len(t) - n + 1):
            out.append(h('c:' + t[i:i + n]))
    _tc[tok] = out
    return out

def feats(sentence):
    toks = norm(sentence).split()
    if not toks:
        return np.zeros(0, dtype=np.int64)
    out = []
    for t in toks:
        out.extend(token_buckets(t))
    for i in range(len(toks) - 1):
        out.append(h('b:' + toks[i] + '|' + toks[i + 1]))
    if len(out) > MAXF:
        out = out[:MAXF]
    return np.unique(np.asarray(out, dtype=np.int64))

def load_tsv(path, limit=None):
    X, Y, S = [], [], []
    with open(path, encoding='utf-8') as f:
        for line in f:
            line = line.rstrip('\n')
            if not line or line.startswith('#'):
                continue
            p = line.split('\t')
            if len(p) < 2:
                continue
            lab, s = p[0].strip(), p[1].strip()
            if lab not in LI:
                continue
            X.append(feats(s)); Y.append(LI[lab]); S.append(s)
            if limit and len(X) >= limit:
                break
    return X, np.asarray(Y, dtype=np.int64), S

class Model:
    def __init__(self, K=len(LABELS), lr=0.12, l2=1e-6):
        self.W = np.zeros((K, D), dtype=np.float32)
        self.G = np.zeros((K, D), dtype=np.float32)
        self.K, self.lr, self.l2 = K, lr, l2
        self.step = 0

    def scores(self, X, idx):
        B = len(idx)
        out = np.zeros((self.K, B), dtype=np.float32)
        cnt = np.zeros(B, dtype=np.float32)
        for j, i in enumerate(idx):
            f = X[i]
            if f.size == 0:
                continue
            out[:, j] = self.W[:, f].sum(axis=1)
            cnt[j] = f.size
        cnt[cnt == 0] = 1.0
        return out / cnt

    def train_batch(self, X, Y, idx):
        B = len(idx)
        if B == 0:
            return 0.0
        sizes = np.array([X[i].size for i in idx], dtype=np.int64)
        cnt = np.maximum(sizes, 1).astype(np.float32)
        sc = np.zeros((self.K, B), dtype=np.float32)
        for j, i in enumerate(idx):
            if X[i].size:
                sc[:, j] = self.W[:, X[i]].sum(axis=1)
        sc /= cnt
        sc -= sc.max(axis=0, keepdims=True)
        e = np.exp(sc)
        p = e / e.sum(axis=0, keepdims=True)
        loss = float(-np.log(p[Y[idx], np.arange(B)] + 1e-9).mean())
        delta = p
        delta[Y[idx], np.arange(B)] -= 1.0
        delta /= (B * cnt)                      # same normalisation as the forward pass
        keep = np.nonzero(sizes > 0)[0]
        flat = np.concatenate([X[idx[j]] for j in keep])
        rep = np.repeat(keep, sizes[keep])
        self.step += 1
        lr = self.lr / (1.0 + 0.0005 * self.step)
        for k in range(self.K):
            g = np.bincount(flat, weights=delta[k][rep], minlength=D).astype(np.float32)
            if self.l2:
                g += self.l2 * self.W[k]
            self.G[k] += g * g
            self.W[k] -= (lr * g / np.sqrt(self.G[k] + 1e-6)).astype(np.float32)
        return loss

    def predict(self, X, idx=None):
        idx = range(len(X)) if idx is None else idx
        sc = self.scores(X, list(idx))
        return sc.argmax(axis=0), sc

def report(name, pred, gold, sentences=None, show=0):
    n = len(gold)
    ok = int((pred == gold).sum())
    refused = int((pred == LI['OTHER']).sum() - ((gold == LI['OTHER']) & (pred == LI['OTHER'])).sum())
    wrong = n - ok - refused
    print(f'  {name:22s} {ok}/{n} right ({100.0*ok/n:.1f}%), {refused} refused, {wrong} wrong')
    if show:
        for i in range(min(show, n)):
            if pred[i] != gold[i]:
                print('     miss:', sentences[i], '| gold', LABELS[gold[i]], '| got', LABELS[pred[i]])
    return ok, n, refused, wrong

def export_sparse(model, tau):
    """(bucket, int8 weight) per class, with a per-class scale. This is what the phone loads."""
    rows = []
    total = 0
    for k in range(model.K):
        w = model.W[k]
        nz = np.nonzero(np.abs(w) > tau)[0]
        if nz.size == 0:
            rows.append((np.zeros(0, np.int32), np.zeros(0, np.int8), 1.0)); continue
        scale = float(np.abs(w[nz]).max()) / 127.0
        q = np.clip(np.round(w[nz] / scale), -127, 127).astype(np.int8)
        rows.append((nz.astype(np.int32), q, scale))
        total += nz.size * 5 + 8
    return rows, total

def apply_sparse(model, rows):
    W = np.zeros_like(model.W)
    for k, (idx, q, scale) in enumerate(rows):
        W[k, idx] = q.astype(np.float32) * scale
    return W
