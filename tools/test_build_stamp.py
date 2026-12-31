#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The guard's own test: a stamp that cannot fail is a stamp that proves nothing.

main, 31 December: «الرقم بلا هاش مش رقم.» The three ways a number can end up belonging to no commit are all checked
here - no stamp at all, a stamp from another commit, and a stamp written over a dirty tree - and the one good state
too, so the guard is known to pass something as well as to refuse.

    python3 tools/test_build_stamp.py
"""
import os
import shutil
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
TOOL = os.path.join(HERE, "build_stamp.py")


def head():
    return subprocess.run(["git", "rev-parse", "HEAD"], capture_output=True, text=True).stdout.strip()


def check(d):
    r = subprocess.run([sys.executable, TOOL, "--check", d], capture_output=True, text=True, encoding="utf-8")
    return r.returncode, (r.stdout + r.stderr).strip()


def main():
    h = head()
    if not h:
        print("test_build_stamp: not a git tree, nothing to measure")
        return 2
    d = tempfile.mkdtemp()
    bad = 0
    cases = [
        ("no stamp at all is refused", None, 1),
        ("the commit it was built from is accepted", h, 0),
        ("a stamp from another commit is refused", "0" * 40, 1),
        ("a stamp written over a dirty tree is refused", h + "-dirty", 1),
        # the push state is a warning, not a refusal: the code is the code, and the gate says it out loud
        ("an unpushed commit is accepted, and says so", h + "\nunpushed", 0),
        ("a pushed commit is accepted", h + "\npushed", 0),
    ]
    try:
        for name, stamp, want in cases:
            p = os.path.join(d, ".built-from")
            if stamp is None:
                if os.path.exists(p):
                    os.unlink(p)
            else:
                with open(p, "w", encoding="utf-8") as f:
                    f.write(stamp + "\n")
            code, out = check(d)
            if code != want:
                bad += 1
                print("FAIL %s: exit %d, wanted %d (%s)" % (name, code, want, out))
            # the warning has to be visible, not just tolerated
            if stamp is not None and stamp.endswith("unpushed") and "مش مدفوع" not in out:
                bad += 1
                print("FAIL %s: accepted but did not say the code is unpushed (%s)" % (name, out))
    finally:
        shutil.rmtree(d, ignore_errors=True)
    print("test_build_stamp: %d of %d" % (len(cases) - bad, len(cases)))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
