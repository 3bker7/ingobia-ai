#!/usr/bin/env python3
"""Which corpus a number was measured on, and whether it is still the corpus that was frozen.

    python3 tools/corpus_version.py            # print the version and check the files against it
    python3 tools/corpus_version.py --quiet    # one line, for the harness header

Main's decision, 23 December: the held-out set is frozen as v1 so a row number keeps meaning the same sentence.
Every number the harness prints carries the version, and a file that changed without a new version fails here -
because the alternative is two numbers measured on two different corpora compared as if they were the same one,
which is how 540, 548 and 575 became shared vocabulary in the first place.
"""
import hashlib, json, os, sys

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def sha(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()


def main(argv):
    quiet = '--quiet' in argv
    meta = json.load(open(os.path.join(HERE, 'data/corpus/VERSION.json'), encoding='utf-8'))
    bad = []
    # the frozen v1 stays on disk beside the live corpus, and it must still be the file whose numbers were reported
    for name, rec in (meta.get('v1') or {}).items():
        if not isinstance(rec, dict) or 'sha256' not in rec:
            continue
        path = os.path.join(HERE, 'data/corpus/v1/%s.tsv' % name)
        if not os.path.isfile(path):
            bad.append('the frozen v1 %s.tsv is missing' % name)
        elif rec.get('sha256') and sha(path) != rec['sha256']:
            bad.append('the frozen v1 %s.tsv changed: it is not the file the earlier numbers were measured on' % name)
    for name in ('heldout', 'heldout2', 'train'):
        want = meta.get(name, {}).get('sha256')
        path = os.path.join(HERE, 'data/corpus/%s.tsv' % name)
        if not os.path.isfile(path):
            bad.append('%s.tsv is missing' % name)
            continue
        got = sha(path)
        if want and got != want:
            bad.append('%s.tsv is not the frozen file: %s, version.json says %s' % (name, got[:12], want[:12]))
    line = 'CORPUS %s (heldout %d rows, sha %s)' % (
        meta.get('corpus', '?'), meta.get('heldout', {}).get('rows', 0),
        str(meta.get('heldout', {}).get('sha256', ''))[:12])
    print(line)
    for b in bad:
        print('  ' + b)
    if bad:
        print('CORPUS: FAIL - a changed corpus is a new version (v2), not an edit: data/corpus/VERSION.json')
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
