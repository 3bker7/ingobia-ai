#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""A class in out-test older than the source it came from fails the run (main, 31 December).

Why this exists: `out-test` held a `Clock.class` compiled before the source changed, so `DetailTest` reported «وطي
الصوت» coming out as an alarm at eight in the morning - a defect that was not in the code - while a probe running
the same stale class said the app was fine. The same hole can hide a GREEN that is not there: a stale class that
still passes is a test of code nobody has.

    python3 tools/stale_classes.py            # exits 1 and names the stale classes
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "out-test")


def classes_of(java):
    """The class name javac writes for this file: the path under src/ or test/, without that first segment.

    src/ai/ingobia/voice/Clock.java -> ai.ingobia.voice.Clock (out-test/ai/ingobia/voice/Clock.class)
    test/NoSwitchTest.java          -> NoSwitchTest             (out-test/NoSwitchTest.class)
    """
    rel = os.path.relpath(java, ROOT)
    parts = rel[:-5].split(os.sep)
    return ".".join(parts[1:])


def main(argv):
    if not os.path.isdir(OUT):
        print("stale_classes: out-test does not exist yet; nothing to compare")
        return 0
    stale = []
    for top in ("src", "test"):
        for dirpath, _, files in os.walk(os.path.join(ROOT, top)):
            for f in files:
                if not f.endswith(".java"):
                    continue
                java = os.path.join(dirpath, f)
                name = classes_of(java)
                cls = os.path.join(OUT, name.replace(".", os.sep) + ".class")
                if not os.path.exists(cls):
                    continue          # not compiled into out-test at all: the compile step's business
                if os.path.getmtime(cls) < os.path.getmtime(java):
                    stale.append("%s (source newer than class)" % name)
    if stale:
        print("STALE CLASSES: %d class file(s) older than their source - a run on them measures old code:" % len(stale))
        for s in stale[:20]:
            print("  " + s)
        return 1
    print("stale_classes: every class in out-test is at least as new as its source")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
