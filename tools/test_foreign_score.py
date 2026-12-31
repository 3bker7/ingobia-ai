#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The scorer's own tests (main, 31 December): the tool that counts the columns is counted first.

The bug this exists for: the line that prints «not measured» said `continue`, so a row with an expected hour and no
line of the app's to read left the row out of right/asked/wrong as well. 816 came out 627+181=808 instead of
635+181 - eight rows lost - and natural-eg 50 came out 46. A row the hour counter cannot read is still a row.

The second case is the one that would have hidden a real defect: a row that is a wrong action AND has no line must
still be counted wrong, or «not measured» becomes a way to make the gate green.

    python3 tools/test_foreign_score.py
"""
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
SCORER = os.path.join(HERE, "foreign_score.py")

# kind, intent, got, said, how, want, heard - the same seven columns ForeignOut prints
CASE_ROWS_LOST = [
    ("set_alarm", "ساعة", "ASK", "هفكرك ٣١/١٢ الساعة ٩:٠٠ م", "DIRECT", "21", ""),
    ("set_alarm", "ساعة", "ASK", "هفكرك ٣١/١٢ الساعة ٩:٠٠ م", "DIRECT", "21", "هفكرك ٣١/١٢ الساعة ٩:٠٠ م"),
    # measured: the app speaks its own line, which is not the sentence echoed back (the mirror echoes when it is silent)
    ("read_time", "وقت", "SAY", "قولي الساعة كام", "DIRECT", "21", "الساعة ٩:٠٠ م"),
    ("call_contact", "اتصال", "CALL", "كلم ماما", "DIRECT", "", ""),
]
# the row is a wrong action and has no line: it must still be wrong, not «not measured»
CASE_UNMEASURED_WRONG = [
    ("call_contact", "اتصال", "OPEN", "افتح كول اوف ديوتي", "DIRECT", "21", ""),
]


def score(rows):
    fd, path = tempfile.mkstemp(suffix=".out")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            for r in rows:
                f.write("\t".join(r) + "\n")
        out = subprocess.run([sys.executable, SCORER, path], capture_output=True, text=True,
                             encoding="utf-8").stdout
    finally:
        os.unlink(path)
    total = re.search(r"^TOTAL\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)$", out, re.M)
    hits = re.search(r"^  hour_hits: (\d+) of (\d+)", out, re.M)
    unm = re.search(r"^  hour_unmeasured: (\d+) of (\d+)", out, re.M)
    return {
        "rows": int(total.group(1)), "right": int(total.group(2)),
        "asked": int(total.group(3)), "wrong": int(total.group(4)),
        "hits": (int(hits.group(1)), int(hits.group(2))) if hits else None,
        "unmeasured": (int(unm.group(1)), int(unm.group(2))) if unm else None,
        "text": out,
    }


CASES = [
    ("a row with an expected hour and no line stays in the columns", CASE_ROWS_LOST,
     {"rows": 4, "right": 2, "asked": 2, "wrong": 0, "hits": (1, 1), "unmeasured": (2, 3)}),
    ("a wrong action with no line is still counted wrong", CASE_UNMEASURED_WRONG,
     {"rows": 1, "right": 0, "asked": 0, "wrong": 1, "hits": None, "unmeasured": (1, 1)}),
]


def main():
    bad = 0
    for name, rows, want in CASES:
        got = score(rows)
        for k, v in want.items():
            if got[k] != v:
                bad += 1
                print("FAIL %s: %s = %s, wanted %s" % (name, k, got[k], v))
                print(got["text"])
                break
    print("test_foreign_score: %d of %d" % (len(CASES) - bad, len(CASES)))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
