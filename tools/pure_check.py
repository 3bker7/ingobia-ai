#!/usr/bin/env python3
"""The harness and the phone must compile the same code.

His rule, 15 December: a number measured on a computer is worth nothing if the computer compiled different files
from the ones that ship. The APK compiles everything under src with --release 11; the suite and the measurement
tools compile a hand-written list (PURE in test/run.sh). This check holds the two together:

  * no file is listed twice, and every listed file exists;
  * every .java under src is either in PURE or in test/pure-skip.txt with a reason;
  * nothing sits in pure-skip.txt that is not a real file;
  * the suite compiles at the same language level as the APK (--release 11).

Exit 1 with the list of what is wrong. It runs at the top of test/run.sh, so a file added without a decision
fails the suite instead of quietly making every computer number a lie.
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)


def read(path):
    with open(path, encoding='utf-8') as f:
        return f.read()


def main():
    run = read('test/run.sh')
    m = re.search(r'^PURE="([^"]*)"', run, re.M)
    if not m:
        print('pure_check: no PURE= line in test/run.sh')
        return 1
    pure = [p for p in m.group(1).split() if p]
    problems = []

    seen = {}
    for p in pure:
        seen[p] = seen.get(p, 0) + 1
    for p, n in sorted(seen.items()):
        if n > 1:
            problems.append('listed %d times: %s' % (n, p))
    for p in sorted(set(pure)):
        if not os.path.exists(p):
            problems.append('listed but no such file: %s' % p)

    skip = {}
    if os.path.exists('test/pure-skip.txt'):
        for raw in read('test/pure-skip.txt').splitlines():
            line = raw.strip()
            if not line or line.startswith('#'):
                continue
            parts = line.split(None, 1)
            skip[parts[0]] = parts[1] if len(parts) > 1 else ''
    for p in sorted(skip):
        if not os.path.exists(p):
            problems.append('skipped but no such file: %s' % p)
        if not skip[p].strip():
            problems.append('skipped with no reason given: %s' % p)

    in_pure = set(pure)
    for p in sorted(glob.glob('src/**/*.java', recursive=True)):
        if p not in in_pure and p not in skip:
            problems.append('in src but in neither PURE nor test/pure-skip.txt: %s' % p)

    # the same language level on both sides
    harness = [l for l in run.splitlines() if 'javac' in l and '$PURE' in l]
    build = read('build.sh')
    apk = [l for l in build.splitlines() if 'javac' in l and ('$APP_SOURCES' in l or 'src build/gen' in l)]
    if not apk or '--release 11' not in apk[0]:
        problems.append('build.sh no longer compiles the APK at --release 11: the check needs updating')
    # the sources the APK compiles are chosen by build.sh, so the check follows the list it really uses: every file
    # under src, minus the measurement door's directory when this is the published build (main, 22 December)
    if '$APP_SOURCES' in ''.join(apk):
        if 'find src' not in build:
            problems.append('build.sh builds the APK from a list that does not come from src')
    if not harness or '--release 11' not in harness[0]:
        problems.append('test/run.sh compiles the harness at a different language level from the APK')

    if problems:
        print('pure_check: the harness and the APK are not the same code')
        for p in problems:
            print('  ' + p)
        return 1
    print('pure_check: %d files in the harness, %d skipped with a reason, same --release 11 as the APK'
          % (len(set(pure)), len(skip)))
    return 0


if __name__ == '__main__':
    sys.exit(main())
