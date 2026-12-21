#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Keep the patch matrix small enough for the site to publish.

Main's ruling, 21 December (and again at 19:29): keep the last THREE releases plus the bases people are still on
(5.74 is the one Ahmed has), and serve the APK of each of those three so a patch can always be checked against the
file it is made from. A phone older than the window takes the whole APK instead of a patch; that is accepted, and a
site that cannot publish at all is not. Before this, the 8.60 APK was not served and patches/391-392.bin was gone,
so the gate could not verify the 392->393 patch: a number nobody can check is not a number.

    python3 tools/patch_window.py            # rewrite version.json and remove the files outside the window

The reason this exists: the published site passed GitHub Pages' limit because every release left its own patch set
behind (780 files, 531 MB), and the build failed with "Page build failed" and no other word. The suite now fails if the
patch directory grows past PATCH_MAX_MB, so it cannot come back quietly.
"""
import json
import os
import sys

WINDOW = 3           # the last three releases
BASES = {106}        # 5.74, the version Ahmed is on
PATCH_MAX_MB = 400


def main():
    d = json.load(open('version.json', encoding='utf-8'))
    code = d['versionCode']
    keep_codes = set(BASES)
    keep_codes.update(range(max(1, code - WINDOW), code))
    keep = [p for p in d['patches'] if p['fromCode'] in keep_codes]
    dropped = [p for p in d['patches'] if p['fromCode'] not in keep_codes]
    d['patches'] = keep
    if d.get('patch') and d['patch']['fromCode'] not in keep_codes:
        d['patch'] = keep[0] if keep else None
    json.dump(d, open('version.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    keep_names = set('%d-%d.bin' % (p['fromCode'], code) for p in keep)
    removed = 0
    for name in sorted(os.listdir('patches')):
        if not name.endswith('.bin'):
            continue
        if name in keep_names:
            continue
        os.remove(os.path.join('patches', name))
        removed += 1
    size = sum(os.path.getsize(os.path.join('patches', n)) for n in os.listdir('patches'))
    print('window keeps %d patches (dropped %d from the list), removed %d files, patches now %.1f MB'
          % (len(keep), len(dropped), removed, size / 1048576.0))
    return 0


if __name__ == '__main__':
    sys.exit(main())
