#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The counter's own tests (main, 31 December): the tool that measures the hour is measured first.

The bug this exists for: «الساعة ٩:٠٠ م» was read as nine instead of twenty-one, because the word shape was matched
before the clock shape - so every line the app writes as a clock counted as a hit whether it was right or wrong.

    python3 tools/test_hour_in.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from foreign_score import hour_in

CASES = [
    ("هفكرك ٣١/١٢ الساعة ٩:٠٠ م", 21),
    ("هفكرك ٣١/١٢ الساعة ٣:٠٠ م", 15),
    ("هفكرك ٣١/١٢ الساعة ١٢:٠٠ م", 12),
    ("هفكرك ٣١/١٢ الساعة ١٢:٠٠ ص", 0),
    ("هفكرك ٣١/١٢ الساعة ٩:٠٠ ص", 9),
    ("أفكرك الساعة ٢ الضهر؟", 14),
    ("الساعة ٦ المغرب؟", 18),
    ("الساعة ٣ العصر؟", 15),
    ("أفكرك الساعة ١٠ بالليل؟", 22),
    ("الساعة ٨ الصبح؟", 8),
    ("الساعة ١٢ الضهر", 12),
    ("الساعة ١٢ بالليل", 0),
    ("الساعة ٧ الصبح ولا بالليل؟", 7),
    ("المنبه الساعة كام؟", None),
    ("مفهمتش — قولها تاني بكلامك", None),
]


def main():
    bad = 0
    for line, want in CASES:
        got = hour_in(line)
        if got != want:
            bad += 1
            print("FAIL «%s»: read %s, wanted %s" % (line, got, want))
    print("test_hour_in: %d of %d" % (len(CASES) - bad, len(CASES)))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
