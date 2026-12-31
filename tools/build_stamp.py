#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The commit a class directory was built from, written when it was built and checked before any number is printed.

main, 31 December: «كل رقم البوابة بيطبعه لازم يبدأ بهاش الكوميت اللي اتبنى منه، ولو الهاش مش HEAD → البوابة تفشل
ومتطبعش رقم خالص. الرقم بلا هاش مش رقم.» The trigger was real: build/classes was built at 18:35, the commit landed
at 18:36, and the gate printed 731/85 for code that was not the code about to be pushed - the second time in two days
a number came out of old classes.

A file's date cannot answer this. Checkout, copy and restore all rewrite dates without changing what a class holds,
so the hash is written by the build itself, at build time, and it carries «-dirty» when the tree it was built from had
uncommitted changes: classes built from a dirty tree belong to no commit, and no number may claim one.

    python3 tools/build_stamp.py --write build/classes
    python3 tools/build_stamp.py --check build/classes

The stamp's second line says whether the commit was already on origin when the classes were built. An unpushed commit
still passes - the code is the code - but the gate says «الكود ده مش مدفوع» out loud (main, 31 December): a green number
from a commit that is not on origin is lost if the tree is, and then there is nothing to go back to.

--check exits non-zero, and prints both hashes, when the stamp is missing, carries «-dirty», or names a commit that is
not HEAD. A gate that runs it prints no number at all in that case.
"""
import os
import subprocess
import sys

STAMP = ".built-from"


def git(*a):
    r = subprocess.run(["git"] + list(a), capture_output=True, text=True)
    return r.stdout.strip()


def head():
    return git("rev-parse", "HEAD")


def dirty():
    """Uncommitted changes to what the classes are made of, or to the sets the numbers are counted over."""
    return bool(git("status", "--porcelain", "--", "src", "test", "tools", "data"))


def pushed():
    """Whether this commit is already on a remote branch: «is the code I just measured on origin»."""
    return bool(git("branch", "-r", "--contains", "HEAD").strip())


def write(d):
    h = head()
    if not h:
        print("NO GIT: %s cannot be stamped outside a git tree" % d)
        return 2
    stamp = h + ("-dirty" if dirty() else "")
    on_origin = pushed()
    with open(os.path.join(d, STAMP), "w", encoding="utf-8") as f:
        f.write(stamp + "\n" + ("pushed" if on_origin else "unpushed") + "\n")
    print("%s built from %s%s" % (d, stamp[:12], "" if on_origin else " (not pushed to origin)"))
    return 0


def check(d):
    p = os.path.join(d, STAMP)
    h = head()
    if not os.path.isfile(p):
        print("NO STAMP %s: no commit on record for these classes - build them, then measure" % d)
        return 1
    lines = open(p, encoding="utf-8").read().split()
    stamp = lines[0] if lines else ""
    if stamp.endswith("-dirty"):
        print("DIRTY %s: built from %s with uncommitted changes - those classes belong to no commit"
              % (d, stamp[:12]))
        return 1
    if stamp != h:
        print("STALE %s: built from %s, HEAD is %s - a number here would belong to neither" % (d, stamp[:12], h[:12]))
        return 1
    # A WARNING, NOT A FAILURE (main, 31 December): the code is the code, and a number from it is true; but a green
    # number from a commit that is not on origin disappears with the tree, and then there is nothing to go back to.
    if len(lines) > 1 and lines[1] == "unpushed":
        print("WARNING %s: this code is not pushed to origin — الكود ده مش مدفوع (commit %s)" % (d, stamp[:12]))
    print("OK %s @ %s" % (d, h[:12]))
    return 0


def main(argv):
    if len(argv) != 3 or argv[1] not in ("--write", "--check"):
        print(__doc__)
        return 2
    d = argv[2]
    if argv[1] == "--write":
        return write(d)
    return check(d)


if __name__ == "__main__":
    sys.exit(main(sys.argv))
