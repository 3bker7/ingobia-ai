#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The model on the phone against the model in the training run, on the same lines.

Owner order, 17 December (item 3): the retrained model is not shipped until it is measured against the one on the
phone - a model nobody measured is worse than an old one. So this reads two model.bin files (the phone's own file
and the one the training run exported), gives both the same sentences and the same features, and prints them side
by side: how many right, how many refused, how many wrong.

What it does NOT say: how the app does. A number here is the model on generated lines with the corpus' own labels;
the app's number on the owner's sentences is a different measure (tools/External40.java, and the path measures).
Every line below carries its denominator and the set it came from.
"""
import os
import sys
import re
import struct

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, 'model'))
import ingobia_model as M


def load_bin(path):
    """(labels, W) from the sparse file the phone loads: INGB, three bytes, then per class scale/n/idx/q."""
    with open(path, 'rb') as f:
        raw = f.read()
    if raw[:4] != b'INGB':
        raise SystemExit('%s does not start with INGB: it is not a model file' % path)
    version, nlabels, feat = raw[4], raw[5], raw[6]
    pos = 8
    W = np.zeros((nlabels, M.D), dtype=np.float32)
    scales = []
    for k in range(nlabels):
        scale, = struct.unpack('<f', raw[pos:pos + 4]); pos += 4
        n, = struct.unpack('<i', raw[pos:pos + 4]); pos += 4
        idx = np.frombuffer(raw[pos:pos + 4 * n], dtype=np.int32); pos += 4 * n
        q = np.frombuffer(raw[pos:pos + n], dtype=np.int8); pos += n
        W[k, idx] = q.astype(np.float32) * scale
        scales.append(scale)
    return version, feat, nlabels, W


def phone_labels():
    """The label order the app reads, from the app itself: IngobiaModel.LABELS has sixteen (the fourteen families
    plus ASK and CANNOT), while the training run's own list has fourteen. Reading the phone's order from the phone's
    file is the only way to compare the two without pretending they have the same classes."""
    src = open(os.path.join(ROOT, 'src/ai/ingobia/voice/IngobiaModel.java'), encoding='utf-8').read()
    m = re.search(r'LABELS\s*=\s*\{(.*?)\};', src, re.S)
    return re.findall(r'"([A-Z_]+)"', m.group(1))


def measure(W, path, labels):
    X, Y, S = M.load_tsv(path)
    right = refused = wrong = 0
    missed = []
    for i, feats in enumerate(X):
        gold = M.LABELS[Y[i]]
        if gold not in labels:
            continue
        sc = W[:, feats].sum(axis=1) if feats.size else np.zeros(len(labels), dtype=np.float32)
        got = labels[int(sc.argmax())]
        if got == gold:
            right += 1
        elif got == 'OTHER':
            refused += 1
            if len(missed) < 6:
                missed.append((S[i], gold, got))
        else:
            wrong += 1
            if len(missed) < 6:
                missed.append((S[i], gold, got))
    return right, right + refused + wrong, refused, wrong, missed


SETS = ['dev', 'test_clean', 'test_one', 'test_two', 'test_mix']
EXTRA = [os.path.expanduser('~/work/app_assets.tsv')]


def main():
    phone = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'assets', 'model.bin')
    fresh = sys.argv[2] if len(sys.argv) > 2 else os.path.expanduser('~/work/out_model/model.bin')
    v1, f1, n1, W1 = load_bin(phone)
    v2, f2, n2, W2 = load_bin(fresh)
    L1 = phone_labels()
    L2 = L1 if n2 == len(L1) else list(M.LABELS)
    print('phone: %s  %d classes in the file, %d in IngobiaModel.LABELS, feature set %d, %d KB'
          % (os.path.basename(phone), n1, len(L1), f1, os.path.getsize(phone) // 1024))
    print('fresh: %s  %d classes in the file, read as %s, feature set %d, %d KB'
          % (os.path.basename(fresh), n2, 'the app\'s order' if L2 is L1 else 'the training order', f2,
             os.path.getsize(fresh) // 1024))
    if n1 != len(L1) or n2 != len(L2):
        print('FAIL a model file and its label list disagree on how many classes there are (%d vs %d, %d vs %d): '
              'the class at each position would be renamed' % (n1, len(L1), n2, len(L2)))
        return 1
    if L1[:len(L2)] != L2:
        print('NOTE the training label order is not a prefix of the app\'s: %s vs %s' % (L2, L1))
    if f1 != f2:
        print('NOTE the two files were built for different feature sets (%d vs %d); the comparison still gives both '
              'the same features, but a phone with the old feature code would read the new file differently' % (f1, f2))
    worse = []
    for name in SETS:
        path = os.path.expanduser('~/work/data/%s.tsv' % name)
        if not os.path.exists(path):
            continue
        a = measure(W1, path, L1)
        b = measure(W2, path, L2)
        d = b[0] - a[0]
        print('  %-11s phone %5d/%5d (%5.2f%%)   fresh %5d/%5d (%5.2f%%)   %+d   refused %d->%d, wrong %d->%d'
              % (name, a[0], a[1], 100.0 * a[0] / a[1], b[0], b[1], 100.0 * b[0] / b[1], d, a[2], b[2], a[3], b[3]))
        if d < 0:
            worse.append((name, d, b[4]))
    for path in EXTRA:
        if not os.path.exists(path):
            continue
        a = measure(W1, path, L1)
        b = measure(W2, path, L2)
        print('  %-11s phone %5d/%5d (%5.2f%%)   fresh %5d/%5d (%5.2f%%)   %+d   refused %d->%d, wrong %d->%d'
              % ('app_assets', a[0], a[1], 100.0 * a[0] / a[1], b[0], b[1], 100.0 * b[0] / b[1], b[0] - a[0], a[2], b[2], a[3], b[3]))
    for name, d, missed in worse:
        print('  worse on %s by %d:' % (name, -d))
        for s, gold, got in missed:
            print('     %s | gold %s | fresh said %s' % (s, gold, got))
    return 0


if __name__ == '__main__':
    sys.exit(main())
