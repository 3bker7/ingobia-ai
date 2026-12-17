#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""What stops a sentence that asks for nothing, once the model cannot say ASK or CANNOT.

Owner's question, 17 December: the shipped file has empty blocks for ASK and CANNOT, so the model can only choose
a command family or OTHER. Then the sentence with no goal has to fall to OTHER - stop - and not slide to the
nearest family. This measures exactly that, on sentences written for it and on the chatter rows the generator
already makes, and prints the count for both files.

A number here is: of the sentences with no goal, how many were stopped. The ones that were not are printed with
what the model said instead, because a name and a sentence are what makes the number checkable.
"""
import os
import sys

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, 'tools'))
sys.path.insert(0, os.path.join(ROOT, 'model'))
import model_compare as MC
import ingobia_model as M


def say(W, labels, sentence):
    f = M.feats(sentence)
    if not f.size:
        return 'OTHER'
    sc = W[:, f].sum(axis=1)
    return labels[int(sc.argmax())]


def run(name, W, labels, sentences):
    stopped, slid = 0, []
    for s in sentences:
        got = say(W, labels, s)
        if got == 'OTHER':
            stopped += 1
        else:
            slid.append((s, got))
    print('  %-8s %3d of %3d stopped (%5.1f%%)' % (name, stopped, len(sentences), 100.0 * stopped / len(sentences)))
    for s, got in slid[:8]:
        print('      slid to %-9s %s' % (got, s))
    return stopped


def main():
    phone = os.path.join(ROOT, 'assets', 'model.bin')
    fresh = os.path.expanduser('~/work/out_model/model.bin')
    _v, _f, n1, W1 = MC.load_bin(phone)
    _v2, _f2, n2, W2 = MC.load_bin(fresh)
    L1 = MC.phone_labels()
    L2 = L1 if n2 == len(L1) else list(M.LABELS)
    hand = [l.strip() for l in open(os.path.join(ROOT, 'data/external/no_goal.tsv'), encoding='utf-8')
            if l.strip() and not l.startswith('#')]
    chatter = []
    for name in ('dev', 'test_clean'):
        path = os.path.expanduser('~/work/data/%s.tsv' % name)
        if not os.path.exists(path):
            continue
        for line in open(path, encoding='utf-8'):
            p = line.rstrip('\n').split('\t')
            if len(p) >= 2 and p[0] == 'OTHER':
                chatter.append(p[1])
        if len(chatter) >= 600:
            break
    chatter = chatter[:600]
    print('no goal, hand written: %d sentences' % len(hand))
    a = run('phone', W1, L1, hand)
    b = run('fresh', W2, L2, hand)
    print('no goal, the generator\'s chatter: %d sentences' % len(chatter))
    c = run('phone', W1, L1, chatter)
    d = run('fresh', W2, L2, chatter)
    print('total: phone %d of %d stopped, fresh %d of %d stopped'
          % (a + c, len(hand) + len(chatter), b + d, len(hand) + len(chatter)))
    return 0


if __name__ == '__main__':
    sys.exit(main())
