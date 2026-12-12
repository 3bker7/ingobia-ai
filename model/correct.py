# -*- coding: utf-8 -*-
"""Learned self-correction: a noisy-channel spelling repair trained on the same corpus.

SymSpell-style delete index over the corpus vocabulary, candidates scored by unigram + bigram counts, so a
token the phone misheard is replaced by the most likely real word in his domain. Measured on tokens and on
the intent decision, not on a hand-picked example.
"""
import os, sys, math, collections
import numpy as np
sys.path.insert(0, os.path.expanduser('~/work'))
import ingobia_model as M

DATA = os.path.expanduser('~/work/data')

uni = collections.Counter(); bi = collections.Counter()
for line in open(os.path.join(DATA, 'lm_corpus.txt'), encoding='utf-8'):
    toks = M.norm(line).split()
    uni.update(toks)
    for a, b in zip(toks, toks[1:]):
        bi[(a, b)] += 1
VOC = {w for w, c in uni.items() if c >= 2 and len(w) >= 2}
TOT = sum(uni.values())
print('vocabulary', len(VOC), 'tokens', TOT, flush=True)

def dels(w):
    return {w[:i] + w[i+1:] for i in range(len(w))}
IDX = collections.defaultdict(list)
for w in VOC:
    for d in dels(w):
        IDX[d].append(w)
print('delete index', len(IDX), flush=True)

def dist2(a, b):
    if abs(len(a) - len(b)) > 2: return False
    if a == b: return True
    # bounded Levenshtein, early exit at >2
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        cur = [i]
        for j, cb in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (ca != cb)))
        if min(cur) > 2: return False
        prev = cur
    return prev[-1] <= 2

def score(w, prev, nxt):
    s = math.log((uni.get(w, 0) + 0.1) / TOT)
    if prev: s += 0.6 * math.log((bi.get((prev, w), 0) + 0.1) / (uni.get(prev, 0) + 1))
    if nxt:  s += 0.6 * math.log((bi.get((w, nxt), 0) + 0.1) / (uni.get(w, 0) + 1))
    return s

def correct(sentence):
    toks = M.norm(sentence).split()
    out = []
    for i, t in enumerate(toks):
        if t in VOC and uni[t] >= 3:
            out.append(t); continue
        cands = set(IDX.get(t, []))
        for d in dels(t):
            cands.update(IDX.get(d, []))
        cands = [c for c in cands if dist2(t, c)]
        if not cands:
            out.append(t); continue
        prev = out[-1] if out else None
        nxt = toks[i + 1] if i + 1 < len(toks) else None
        best = max(cands, key=lambda c: score(c, prev, nxt))
        out.append(best)
    return ' '.join(out)

W = np.load(os.path.join(os.path.expanduser('~/work/out_model'), 'W_joint.npz'))['W']
model = M.Model(); model.W = W.astype(np.float32)

Xc, Yc, Sc = M.load_tsv(os.path.join(DATA, 'test_clean.tsv'))
res = {}
for name in ['test_one', 'test_two']:
    Xm, Ym, Sm = M.load_tsv(os.path.join(DATA, name + '.tsv'))
    fixed_tok = tot_bad = 0
    for i in range(len(Sc)):
        a, b = Sc[i].split(), Sm[i].split()
        if len(a) != len(b):
            continue
        for x, y in zip(a, b):
            if x != y:
                tot_bad += 1
    Xfix = [M.feats(correct(s)) for s in Sm]
    pred_m, _ = model.predict(Xm)
    pred_f, _ = model.predict(Xfix)
    acc_m = float((pred_m == Ym).mean()); acc_f = float((pred_f == Ym).mean())
    # token level, same alignment as above
    for i in range(len(Sc)):
        a, b = Sc[i].split(), Sm[i].split()
        if len(a) != len(b): continue
        fixed = correct(Sm[i]).split()
        if len(fixed) != len(b): continue
        for x, y, z in zip(a, b, fixed):
            if x != y and M.norm(x) == z: fixed_tok += 1
    print(f'{name}: intent {100*acc_m:.2f}% -> {100*acc_f:.2f}% after correction '
          f'({100*fixed_tok/max(1,tot_bad):.1f}% of {tot_bad} corrupted tokens restored)', flush=True)
    res[name] = {'before': round(100*acc_m,2), 'after': round(100*acc_f,2), 'tokens_restored_pct': round(100*fixed_tok/max(1,tot_bad),1)}
print('rules were 72.2 / 68.7 on the same two sets', flush=True)
