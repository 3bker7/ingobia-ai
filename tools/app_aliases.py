"""Put the names the phone's own dictionary knows into the seed list.

`assets/apps.json` is what the app resolves an app name with: 43 apps with their Arabic, Latin and Franco names and
their aliases. The seed list (`data/apps-seed.tsv`) is what the variant table is generated from, and it carried one
name per app - so «سناب» was in the dictionary and not in the table, and «سناب» alone reached no app at all (the
mirror said NOTHING and the app's own entry rule said no). This reads the dictionary and adds the names the seed is
missing, each row saying where it came from, and prints what it added.

It never invents a package: a name is added under the package the dictionary gives it, and only when that package is
already in the seed.
"""

import json
import sys

SEED = 'data/apps-seed.tsv'
DICT = 'assets/apps.json'


def read_seed():
    rows, header = [], []
    with open(SEED, encoding='utf-8') as f:
        for line in f:
            if line.startswith('#'):
                header.append(line)
                continue
            if not line.strip():
                continue
            parts = line.rstrip('\n').split('\t')
            if len(parts) < 5:
                continue
            rows.append(parts)
    return header, rows


def main():
    header, rows = read_seed()
    known = set()
    by_pkg = {}
    for parts in rows:
        known.add(parts[1].strip())
        known.add(parts[2].strip())
        by_pkg.setdefault(parts[0].strip(), parts)
    data = json.load(open(DICT, encoding='utf-8'))
    added = []
    for app in data.get('apps', []):
        pkg = (app.get('key') or '').strip()
        if pkg not in by_pkg:
            continue
        base = by_pkg[pkg]
        names = [app.get('ar'), app.get('latin'), app.get('franco')] + list(app.get('aliases') or [])
        for name in names:
            name = (name or '').strip()
            if not name or name in known:
                continue
            known.add(name)
            added.append([pkg, name, '', base[3], base[4]])
    if not added:
        print('no new names')
        return
    with open(SEED, 'a', encoding='utf-8') as f:
        f.write('# names from the phone dictionary (assets/apps.json), added by tools/app_aliases.py\n')
        for parts in added:
            f.write('\t'.join(parts) + '\n')
    print('added %d names' % len(added))
    for parts in added[:10]:
        print('  %s %s' % (parts[0], parts[1]))


if __name__ == '__main__':
    main()
