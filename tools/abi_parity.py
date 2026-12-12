#!/usr/bin/env python3
"""Every native library must exist for every ABI the app ships, or the build stops.

A one-ABI library set is how a phone that cannot load the engine gets a build that installs and then fails at
the first word. This compares the file names in each ABI directory and refuses on any difference.
"""
import os
import sys


def names(d):
    return sorted(f for f in os.listdir(d) if f.endswith('.so'))


def main(argv):
    if len(argv) < 2:
        print('usage: abi_parity.py <abi-dir>...', file=sys.stderr)
        return 2
    sets = {d: names(d) for d in argv[1:]}
    for d, ns in sets.items():
        if not ns:
            print(f'FAIL {d}: no native libraries at all')
            return 1
    base = sets[argv[1]]
    bad = 0
    for d, ns in sets.items():
        missing = [n for n in base if n not in ns]
        extra = [n for n in ns if n not in base]
        if missing:
            print(f'FAIL {d} is missing: {", ".join(missing)}')
            bad = 1
        if extra:
            print(f'FAIL {d} has libraries no other ABI has: {", ".join(extra)}')
            bad = 1
    if bad:
        return 1
    print(f'abi parity ok: {len(base)} libraries in {len(sets)} ABIs ({", ".join(sorted(sets))})')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
