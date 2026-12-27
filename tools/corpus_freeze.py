#!/usr/bin/env python3
"""Freeze the corpus by its bytes, and print one fingerprint every number can be quoted with.

main, 27 December: «جمّد الكوربس بالبصمة. ملف المجموعتين يتكتب جنبه sha256 في الريبو، وأي رقم بيتقال لازم يبقى معاه بصمة
الكوربس اللي اتقاس عليه» and «ممنوع رقم يتقال من غير (بصمة كوربس + إصدار)».

Every .tsv under data/corpus is hashed, including the frozen v1 set, and the list is written to
data/corpus/SHA256SUMS. The fingerprint is the sha256 of that list: one short string that names the whole corpus, so a
number quoted with it can be re-measured and a corpus that changed cannot hide behind a row count that stayed the same.

    python3 tools/corpus_freeze.py           verify against the file that is checked in (exit 1 on any difference)
    python3 tools/corpus_freeze.py --write   write the file (only when the corpus is meant to change, and the change
                                             is logged in PLAN.md with the numbers before and after)
"""
import hashlib, os, sys

ROOT = 'data/corpus'
SUMS = os.path.join(ROOT, 'SHA256SUMS')


def files():
    out = []
    for base, _dirs, names in os.walk(ROOT):
        for n in sorted(names):
            if not n.endswith('.tsv'):
                continue
            p = os.path.join(base, n)
            out.append(p)
    return sorted(out)


def sha(p):
    h = hashlib.sha256()
    with open(p, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()


def rows(p):
    n = 0
    with open(p, encoding='utf-8') as f:
        for line in f:
            if line.strip() and not line.startswith('#'):
                n += 1
    return n


def listing():
    lines = []
    for p in files():
        lines.append('%s  %s  %d rows' % (sha(p), p, rows(p)))
    return lines


def fingerprint(lines):
    return hashlib.sha256('\n'.join(lines).encode('utf-8')).hexdigest()


def main():
    lines = listing()
    fp = fingerprint(lines)
    if '--write' in sys.argv:
        with open(SUMS, 'w', encoding='utf-8') as f:
            f.write('\n'.join(lines) + '\n')
        print('wrote %s' % SUMS)
        print('CORPUS %d files, fingerprint %s' % (len(lines), fp))
        return 0
    if not os.path.exists(SUMS):
        print('STOP: %s is not here, so the corpus is not frozen' % SUMS)
        return 1
    want = [l.rstrip('\n') for l in open(SUMS, encoding='utf-8') if l.strip()]
    if want != lines:
        print('STOP: the corpus does not match the frozen list')
        old = set(want)
        new = set(lines)
        for l in sorted(new - old)[:8]:
            print('  changed or added: %s' % l)
        for l in sorted(old - new)[:8]:
            print('  gone or changed:  %s' % l)
        print('A corpus change is a measurement change: log it in PLAN.md with the numbers before and after, then')
        print('run: python3 tools/corpus_freeze.py --write')
        return 1
    print('CORPUS %d files, fingerprint %s' % (len(lines), fp))
    return 0


if __name__ == '__main__':
    sys.exit(main())
