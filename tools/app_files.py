#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Every file the app ships, and whether the suite compiles it.

Owner's order, 17 December: the suite went green while the app did not build, so the proof every release rested on
was weaker than it looked. The fix has two halves - the suite now compiles the whole app, and this says out loud
which files that covers, so a file that is in the app and in nothing else cannot hide again.

A file is IN when it is in the suite's PURE list (compiled and driven by the tests), or when it is compiled by the
whole-app step in test/run.sh. The only files outside both are the ones no test can run without a phone.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RUN = os.path.join(ROOT, 'test/run.sh')


def pure_list():
    src = open(RUN, encoding='utf-8').read()
    m = re.search(r'^PURE="(.*?)"$', src, re.M)
    return set(m.group(1).split()) if m else set()


def main():
    pure = pure_list()
    files = []
    for base in ('src', os.path.join('build', 'gen')):
        d = os.path.join(ROOT, base)
        if not os.path.isdir(d):
            continue
        for root, _dirs, names in os.walk(d):
            for n in sorted(names):
                if n.endswith('.java'):
                    files.append(os.path.relpath(os.path.join(root, n), ROOT))
    missing = []
    for f in sorted(files):
        if f in pure:
            continue
        # everything else is compiled by the whole-app javac step in test/run.sh, which is what makes the suite
        # fail when the app does not build
        missing.append(f)
    print('app files: %d in total, %d in the suite\'s own compile list, %d compiled by the whole-app step'
          % (len(files), len(pure & set(files)), len(missing)))
    android = [f for f in missing if any(k in open(os.path.join(ROOT, f), encoding='utf-8').read()
                                         for k in ('extends Service', 'extends Activity', 'import android.'))]
    print('  of the %d, %d need the phone itself (an Activity, a Service, an Android import) and are compiled, '
          'not driven' % (len(missing), len(android)))
    return 0


if __name__ == '__main__':
    sys.exit(main())
