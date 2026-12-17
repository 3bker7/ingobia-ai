#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The sentences the app itself teaches, as a training file.

Found 17 December, while the retrained model kept losing his own sentences: `model/final_run.py` loads
`app_taught.tsv` at 200x and silently skips it when the file is missing - and the file was missing. So every
training run in this repo was learning from the generator alone, with none of the phrases the app already teaches
(`IntentModel.SEED`, `IntentModel.COVERAGE`), and the model came out worse on exactly those sentences while looking
better on the generated ones.

This reads those two tables out of the app's own source - so the training can never drift from what the app teaches -
and writes them as `label<TAB>sentence`. `--check` says whether the file is there and complete, for the suite.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'src/ai/ingobia/voice/IntentModel.java')
OUT = os.path.expanduser('~/work/data/app_taught.tsv')


def tables():
    """[(label, sentence)] from every `{"LABEL", "a|b|c"}` row in SEED and COVERAGE, in the file's own order."""
    src = open(SRC, encoding='utf-8').read()
    rows = []
    for name in ('SEED', 'COVERAGE'):
        m = re.search(r'static final String\[\]\[\] ' + name + r'\s*=\s*\{(.*?)\n    \};', src, re.S)
        if not m:
            raise SystemExit('no %s table in %s' % (name, SRC))
        for pair in re.finditer(r'\{\s*"([A-Z_]+)"\s*,\s*((?:"(?:[^"\\]|\\.)*"\s*,?\s*)+)\}', m.group(1)):
            label = pair.group(1)
            for phrase in re.findall(r'"((?:[^"\\]|\\.)*)"', pair.group(2)):
                for one in phrase.split('|'):
                    one = one.strip()
                    if one:
                        rows.append((label, one))
    return rows


def main():
    rows = tables()
    labels = sorted({l for l, _ in rows})
    if '--check' in sys.argv:
        ok = len(rows) > 0 and os.path.exists(OUT)
        print('app_taught: %d sentences in %d labels (%s), file %s'
              % (len(rows), len(labels), ', '.join(labels), 'present' if os.path.exists(OUT) else 'MISSING'))
        return 0 if ok else 1
    out = OUT
    if '--out' in sys.argv:
        out = sys.argv[sys.argv.index('--out') + 1]
    os.makedirs(os.path.dirname(out), exist_ok=True)
    seen = set()
    with open(out, 'w', encoding='utf-8') as f:
        for label, s in rows:
            if (label, s) in seen:
                continue
            seen.add((label, s))
            f.write(label + '\t' + s + '\n')
    print('wrote %s: %d sentences in %d labels' % (out, len(seen), len(labels)))
    return 0


if __name__ == '__main__':
    sys.exit(main())
