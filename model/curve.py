# -*- coding: utf-8 -*-
"""Items 1, 2 and 4: the learning curve, the vocabulary overlap, and an export the Java reader can load.

Run from the repo root. Prints numbers only; nothing here writes into the repo except /tmp files.
"""
import os, sys, json, collections
import numpy as np

sys.path.insert(0, os.path.join(os.getcwd(), 'model'))
import ingobia_model as M
import gen as G

REPO = os.getcwd()
HELD = os.path.join(REPO, 'data/corpus/heldout.tsv')
TRAIN = os.path.join(REPO, 'data/corpus/train.tsv')
LABELS = list(M.LABELS)
LI = {l: i for i, l in enumerate(LABELS)}


def rows(path):
    out = []
    for line in open(path, encoding='utf-8'):
        if line.startswith('#') or not line.strip():
            continue
        p = line.rstrip('\n').split('\t')
        if len(p) < 3:
            continue
        out.append((p[0], p[1], p[2]))
    return out


held = rows(HELD)
train = rows(TRAIN)
held_clear = [r for r in held if r[1] in LI and not r[0].startswith('mangled')]
train_clear = [r for r in train if r[1] in LI and not r[0].startswith('mangled')]
print('rows: train %d (%d clear), held %d (%d clear)' % (
    len(train), len(train_clear), len(held), len(held_clear)))

# ---------------------------------------------------------------- 2. vocabulary overlap
def words(sents):
    c = collections.Counter()
    for s in sents:
        for w in M.norm(s).split():
            c[w] += 1
    return c


held_words = words([r[2] for r in held])
repo_words = words([r[2] for r in train])
gen_rows = G.gen(20000, False)
gen_sents = [s for _, s in gen_rows] if isinstance(gen_rows[0], (list, tuple)) else [s for s in gen_rows]
gen_words = words(gen_sents)
print('generator rows from model/gen.py: %d sentences, %d distinct words' % (len(gen_sents), len(gen_words)))
for name, vocab in (('repo corpus', repo_words), ('model/gen.py', gen_words)):
    seen = sum(1 for w in held_words if w in vocab)
    covered = sum(c for w, c in held_words.items() if w in vocab)
    total = sum(held_words.values())
    print('  %-12s covers %d of %d held word types (%.1f%%), %d of %d held word tokens (%.1f%%)'
          % (name, seen, len(held_words), 100.0 * seen / len(held_words),
             covered, total, 100.0 * covered / total))

# ---------------------------------------------------------------- 1. learning curve
def cut_tail(s, n=2):
    p = s.split()
    return ' '.join(p[:-n]) if len(p) > n else ''


Xh = [M.feats(r[2]) for r in held_clear]
Yh = np.asarray([LI[r[1]] for r in held_clear], dtype=np.int64)
Xh_cut = [M.feats(cut_tail(r[2])) for r in held_clear]
long_mask = np.asarray([r[0] == 'long' for r in held_clear])

Xt = [M.feats(r[2]) for r in train_clear]
Yt = np.asarray([LI[r[1]] for r in train_clear], dtype=np.int64)
order = np.arange(len(Xt))
rng = np.random.RandomState(7)
rng.shuffle(order)


def train_model(n_rows, epochs=8, seed=7):
    m = M.Model(K=len(LABELS))
    r = np.random.RandomState(seed)
    idx = order[:n_rows]
    for _ in range(epochs):
        o = r.permutation(idx)
        for b in range(0, len(o), 128):
            m.train_batch(Xt, Yt, o[b:b + 128])
    return m


def measure(m):
    p, _ = m.predict(Xh)
    p = np.asarray(p)
    acc = float((p == Yh).mean())
    lng = float((p[long_mask] == Yh[long_mask]).mean()) if long_mask.any() else float('nan')
    pc, _ = m.predict(Xh_cut)
    pc = np.asarray(pc)
    acc_cut = float((pc == Yh).mean())
    lng_cut = float((pc[long_mask] == Yh[long_mask]).mean()) if long_mask.any() else float('nan')
    return acc, lng, acc_cut, lng_cut, p


print('\nlearning curve on %d clear held rows (repo corpus as training data):' % len(held_clear))
print('  %-8s %8s %8s %10s %10s %10s' % ('rows', 'overall', 'long', 'overall-2w', 'long-2w', 'tail delta'))
points = []
for frac in (0.25, 0.5, 0.75, 1.0):
    n = max(200, int(len(Xt) * frac))
    m = train_model(n)
    acc, lng, acc_cut, lng_cut, pred = measure(m)
    points.append((n, acc, lng))
    print('  %-8d %7.1f%% %7.1f%% %9.1f%% %9.1f%% %+9.1f' % (
        n, 100 * acc, 100 * lng, 100 * acc_cut, 100 * lng_cut, 100 * (lng_cut - lng)))

# per intent at the full point
m = train_model(len(Xt))
acc, lng, acc_cut, lng_cut, pred = measure(m)
print('\nper intent at %d rows (as written / last two words cut):' % len(Xt))
by_gold = collections.defaultdict(lambda: [0, 0, 0])
for i, r in enumerate(held_clear):
    g = r[1]
    by_gold[g][1] += 1
    if LABELS[pred[i]] == g:
        by_gold[g][0] += 1
pc, _ = m.predict(Xh_cut)
for g in sorted(by_gold, key=lambda k: -by_gold[k][1]):
    a, b, _ = by_gold[g]
    print('  %-9s %3d/%-3d = %5.1f%%' % (g, a, b, 100.0 * a / b))

# ---------------------------------------------------------------- 4. export in the phone's format
rows_out, size = M.export_sparse(m, 0.0)
with open('/tmp/newmodel.bin', 'wb') as f:
    f.write(b'INGB')
    # the phone's reader has sixteen classes: the fourteen the trainer knows plus ASK and CANNOT, which the
    # rules answer and the model never wins. They are exported empty so the class order matches the reader.
    total_classes = len(LABELS) + 2
    f.write(bytes([18, total_classes, M.MAXF, 0]))   # the reader takes four bytes after the magic
    for k, (idx, q, scale) in enumerate(rows_out):
        f.write(np.float32(scale).tobytes())
        f.write(np.int32(len(idx)).tobytes())
        f.write(idx.astype(np.int32).tobytes())
        f.write(q.astype(np.int8).tobytes())
    for _ in range(2):
        f.write(np.float32(1.0).tobytes())
        f.write(np.int32(0).tobytes())
print('\nexported /tmp/newmodel.bin: %d bytes (shipped model is 630,961)' % os.path.getsize('/tmp/newmodel.bin'))

with open('/tmp/held_for_java.tsv', 'w', encoding='utf-8') as f:
    for i, r in enumerate(held_clear):
        f.write('%s\t%s\n' % (LABELS[pred[i]], r[2]))
print('wrote /tmp/held_for_java.tsv with the Python predictions for the port check')
