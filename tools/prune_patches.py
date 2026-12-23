#!/usr/bin/env python3
"""Keep the patch directory a window, in the repo as well as on the site.

The publish step decides which patches reach the site, but nothing pruned the repo, so the files accumulated with
every release until `PatchSizeTest` went red on 23 December (14 files against a window of 12). One step now cleans
both: the patches `version.json` names are always kept, and the rest are removed oldest first until the directory is
inside the window.

    python3 tools/prune_patches.py [--keep N] [--dry-run]
"""
import json, os, sys

WINDOW = 12


def main():
    keep = WINDOW
    dry = '--dry-run' in sys.argv
    for i, a in enumerate(sys.argv):
        if a == '--keep' and i + 1 < len(sys.argv):
            keep = int(sys.argv[i + 1])
    v = json.load(open('version.json', encoding='utf-8'))
    named = set()
    if isinstance(v.get('patch'), dict):
        named.add(str(v['patch'].get('url', '')).rsplit('/', 1)[-1])
    for x in v.get('patches') or []:
        named.add(str(x.get('url', '')).rsplit('/', 1)[-1])
    here = sorted(f for f in os.listdir('patches') if f.endswith('.bin'))
    if len(here) <= keep:
        print('patches: %d files, inside the window of %d' % (len(here), keep))
        return 0
    # oldest first: the matrix is named from-to, and the release number is the last field
    def age(f):
        try:
            return int(f.rsplit('-', 1)[1].split('.')[0])
        except Exception:
            return 0
    removable = [f for f in here if f not in named]
    removable.sort(key=age)
    drop = removable[:len(here) - keep]
    if len(here) - len(drop) > keep:
        print('patches: %d files, %d named, %d removable - cannot get inside %d without dropping a named file'
              % (len(here), len(named), len(removable), keep))
        return 1
    for f in drop:
        p = os.path.join('patches', f)
        print(('would remove ' if dry else 'removed ') + p)
        if not dry:
            os.remove(p)
    print('patches: %d files after the prune (window %d)' % (len(here) - len(drop), keep))
    return 0


if __name__ == '__main__':
    sys.exit(main())
