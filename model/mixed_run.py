# -*- coding: utf-8 -*-
"""Train on the generator's own 1.1M rows and measure on the repo's held file.

Same three numbers as the curve: overall, long family, and the tail-cut delta. This is the run that answers whether
the shipped weights' accuracy is reproducible from what the repository contains.
"""
import os, sys, time, collections
import numpy as np

sys.path.insert(0, os.path.join(os.getcwd(), 'model'))
import ingobia_model as M

DATA = os.path.expanduser('~/work/data')
LABELS = list(M.LABELS)
LI = {l: i for i, l in enumerate(LABELS)}
budget = float(sys.argv[1]) if len(sys.argv) > 1 else 85.0

t0 = time.time()
X, Y = [], []
for line in open(os.path.join(DATA, 'train.tsv'), encoding='utf-8'):
    p = line.rstrip('\n').split('\t')
    if len(p) < 2 or p[0] not in LI:
        continue
    X.append(M.feats(p[1]))
    Y.append(LI[p[0]])
# plus the repo corpus rows: the families the generator gets wrong (OPEN shapes, his own leads)
repo = 0
for line in open('data/corpus/train.tsv', encoding='utf-8'):
    if line.startswith('#') or not line.strip():
        continue
    p = line.rstrip('\n').split('\t')
    if len(p) < 3 or p[1] not in LI or p[0].startswith('mangled'):
        continue
    X.append(M.feats(p[2]))
    Y.append(LI[p[1]])
    repo += 1
Y = np.asarray(Y, dtype=np.int64)
print('generator rows %d + repo corpus rows %d in %.0fs' % (len(X) - repo, repo, time.time() - t0), flush=True)

m = M.Model(K=len(LABELS))
rng = np.random.RandomState(7)
epochs = 0
while time.time() - t0 < budget:
    order = rng.permutation(len(X))
    for b in range(0, len(order), 256):
        m.train_batch(X, Y, order[b:b + 256])
        if time.time() - t0 > budget:
            break
    epochs += 1
    print('  epoch %d done at %.0fs' % (epochs, time.time() - t0), flush=True)

held = []
for line in open('data/corpus/heldout.tsv', encoding='utf-8'):
    if line.startswith('#') or not line.strip():
        continue
    p = line.rstrip('\n').split('\t')
    if len(p) < 3 or p[1] not in LI or p[0].startswith('mangled'):
        continue
    held.append(p)


def cut(s, n=2):
    w = s.split()
    return ' '.join(w[:-n]) if len(w) > n else ''


Xh = [M.feats(r[2]) for r in held]
Yh = np.asarray([LI[r[1]] for r in held])
Xc = [M.feats(cut(r[2])) for r in held]
long_mask = np.asarray([r[0] == 'long' for r in held])
p = np.asarray(m.predict(Xh)[0])
pc = np.asarray(m.predict(Xc)[0])
acc = float((p == Yh).mean())
lng = float((p[long_mask] == Yh[long_mask]).mean())
acc_cut = float((pc == Yh).mean())
lng_cut = float((pc[long_mask] == Yh[long_mask]).mean())
print('MIXED: %d epochs on %d rows' % (epochs, len(X)))
print('  held clear rows: %d' % len(held))
print('  overall %.1f%% (%d/%d)   long %.1f%%   overall-2w %.1f%%   long-2w %.1f%%   tail delta %+.1f'
      % (100 * acc, int((p == Yh).sum()), len(Yh), 100 * lng, 100 * acc_cut, 100 * lng_cut,
         100 * (lng_cut - lng)))
by = collections.defaultdict(lambda: [0, 0])
for i, r in enumerate(held):
    by[r[1]][1] += 1
    if LABELS[p[i]] == r[1]:
        by[r[1]][0] += 1
print('  per intent:')
for g in sorted(by, key=lambda k: -by[k][1]):
    a, b = by[g]
    print('    %-9s %3d/%-3d = %5.1f%%' % (g, a, b, 100.0 * a / b))
