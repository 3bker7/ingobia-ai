#!/usr/bin/env python3
"""Turn Muse's forty held-out lines into a table the measure can run, once.

Owner order (Muse's map, item 5, 17 December): the measure took its expected answer from the same label it was
scoring, so a wrongly labelled row counted as right. These forty lines come from outside: the sentence as the
recogniser will hear it, the sentence the user said, what should happen, and the author's own prediction - all
written before any code changed.

The file says it is opened once and never edited after the first run, so this refuses to overwrite an existing
table: a measure that can be edited after the result is a rehearsal.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = sys.argv[1] if len(sys.argv) > 1 else '/downloads/07-مجموعة-محتجزة-٤٠-54e0479f.md'
OUT = os.path.join(ROOT, 'data/external/held40.tsv')

SECTIONS = {'الحاسبة': 'CALC', 'المؤقت': 'TIMER', 'المنبه': 'ALARM', 'التذكير': 'REMIND',
            'المواعيد': 'CALENDAR', 'الرسايل': 'SEND', 'الواتساب': 'SEND', 'التطبيقات': 'OPEN'}
MARKS = {'✅': 'act', '⚠️': 'act', '❌': 'act', '❓': 'ask'}


def main():
    if os.path.exists(OUT):
        print('refusing to overwrite %s: this set is opened once' % OUT)
        return 1
    rows = []
    section = ''
    for line in open(SRC, encoding='utf-8'):
        s = line.strip()
        if s.startswith('## '):
            name = re.sub(r'[^\u0600-\u06FF ]', '', s[3:]).strip()
            section = ''
            for k, v in SECTIONS.items():
                if k in name:
                    section = v
                    break
            continue
        if not s.startswith('|'):
            continue
        cells = [c.strip() for c in s.strip('|').split('|')]
        if len(cells) < 6:
            continue
        if not re.match(r'^H\d+$', cells[0]):
            continue
        mark = None
        for ch in cells[5]:
            if ch in MARKS:
                mark = MARKS[ch]
                break
        rows.append((cells[0], section, cells[1], cells[2], cells[3], cells[4], mark or 'act', cells[5]))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, 'w', encoding='utf-8') as f:
        f.write('# Muse\'s forty held-out lines, 16 December, written before any code changed.\n')
        f.write('# id\tsection\theard\tsaid\tshould\treason\tmark\tprediction\n')
        for r in rows:
            f.write('\t'.join(x.replace('\t', ' ') for x in r) + '\n')
    print('wrote %d rows to %s' % (len(rows), OUT))
    marks = {}
    for r in rows:
        marks[r[6]] = marks.get(r[6], 0) + 1
    print('marks:', marks)
    return 0


if __name__ == '__main__':
    sys.exit(main())
