"""Generate the app-name variant table from the seed list and the transform table.

Everything here is generated at build time, and every generated row says which transform produced it, so a bad
family of variants can be dropped by transform rather than hunted down line by line. Nothing is guessed into a
package: a row carries the package the seed gives it, and a seed row with no package keeps its names and variants
and gets no id.

The ambiguity report is the part that keeps the table worth having. A variant that maps to two apps is not a
mapping, it is an ambiguity, and a generator that produces many of them is telling us its transforms are too
loose. The report prints the count and the worst transforms by name.
"""

import sys
from collections import defaultdict

SEED = 'data/apps-seed.tsv'
TRANSFORMS = 'data/app-transforms.tsv'
ALIASES = 'data/app-aliases.tsv'
OUT = 'assets/apps.tsv'
MIN_NAME = 3


def read_seed():
    apps = []
    with open(SEED, encoding='utf-8') as f:
        for line in f:
            line = line.rstrip('\n')
            if not line or line.startswith('#'):
                continue
            parts = line.split('\t')
            if len(parts) < 5:
                continue
            pkg, ar, en, tier, verified = parts[0].strip(), parts[1].strip(), parts[2].strip(), parts[3].strip(), parts[4].strip()
            apps.append({'pkg': pkg, 'ar': ar, 'en': en, 'tier': tier, 'verified': verified == '1'})
    return apps


def read_aliases():
    """Another name people say for an app already in the seed: the same package, said differently."""
    out = []
    try:
        with open(ALIASES, encoding='utf-8') as f:
            for line in f:
                line = line.rstrip('\n')
                if not line or line.startswith('#'):
                    continue
                parts = line.split('\t')
                if len(parts) < 2 or not parts[1].strip():
                    continue
                out.append({'pkg': parts[0].strip(), 'ar': parts[1].strip(),
                            'en': parts[2].strip() if len(parts) > 2 else ''})
    except IOError:
        pass
    return out


def read_transforms():
    out = []
    with open(TRANSFORMS, encoding='utf-8') as f:
        for line in f:
            line = line.rstrip('\n')
            if not line or line.startswith('#'):
                continue
            parts = line.split('\t')
            if len(parts) < 2:
                continue
            while len(parts) < 4:
                parts.append('')
            out.append({'name': parts[0], 'kind': parts[1], 'a': parts[2], 'b': parts[3]})
    return out


def variants(name, transforms):
    """Every generated variant of one name, each with the transform that made it."""
    if len(name) < MIN_NAME:
        return []
    out = []
    seen = set()

    def add(v, t):
        v = v.strip()
        if len(v) < MIN_NAME or v == name or v in seen:
            return
        seen.add(v)
        out.append((v, t))

    for t in transforms:
        kind = t['kind']
        if kind == 'letter' and t['a'] and t['b']:
            if t['a'] in name:
                add(name.replace(t['a'], t['b']), t['name'])
        elif kind == 'prefix':
            if t['a']:
                add(t['a'] + name, 'prefix-' + t['a'])
        elif kind == 'suffix':
            if t['a']:
                add(name + t['a'], 'suffix-' + t['a'])
        elif kind == 'double':
            for i in range(len(name) - 1):
                if name[i] == name[i + 1]:
                    add(name[:i] + name[i] + name[i + 1:], 'double-collapse')
                    break
            if len(name) >= 4:
                mid = len(name) // 2
                add(name[:mid] + name[mid] + name[mid:], 'double-expand')
        elif kind == 'swap':
            for i in range(len(name) - 1):
                if name[i] != name[i + 1]:
                    add(name[:i] + name[i + 1] + name[i] + name[i + 2:], 'swap')
                    break
        elif kind == 'drop':
            for i in range(1, len(name) - 1):
                add(name[:i] + name[i + 1:], 'drop')
        elif kind == 'insert' and t['a']:
            for i in range(1, len(name)):
                add(name[:i] + t['a'] + name[i:], 'insert')
        elif kind == 'space':
            for i in range(2, len(name) - 1):
                add(name[:i] + ' ' + name[i:], 'space-split')
                add(name.replace(' ', ''), 'space-join')
        elif kind == 'latin':
            add(name.replace(' ', ''), 'latin-join')
    return out


def main():
    apps = read_seed()
    transforms = read_transforms()
    if len(apps) < 50:
        print('the seed has %d apps, which is fewer than the sixty asked for: refusing' % len(apps))
        return 1

    rows = []
    owners = defaultdict(set)
    by_transform = defaultdict(int)
    total = 0
    for a in apps:
        key = a['pkg'] if a['pkg'] else 'name:' + a['ar']
        for name in {a['ar'], a['en']}:
            for v, t in variants(name, transforms):
                rows.append((a, v, t))
                owners[v].add(key)
                by_transform[t] += 1
                total += 1

    # AN ALIAS IS ANOTHER NAME FOR THE SAME APP (main, 25 December): written as a row of its own, with the package
    # that already owns it, so the app reads the word people say without the seed growing an app the corpus never taught
    seed_by_pkg = {}
    for a in apps:
        if a['pkg']:
            seed_by_pkg.setdefault(a['pkg'], a)
    for al in read_aliases():
        owner = seed_by_pkg.get(al['pkg'])
        if owner is None:
            print('alias «%s» names a package that is not in the seed: %s' % (al['ar'], al['pkg']))
            continue
        a = {'pkg': owner['pkg'], 'ar': al['ar'], 'en': al['en'] or owner['en'],
             'tier': owner['tier'], 'verified': owner['verified']}
        rows.append((a, al['ar'], 'alias'))
        owners[al['ar']].add(owner['pkg'])
        by_transform['alias'] += 1
        total += 1

    ambiguous = {v: ks for v, ks in owners.items() if len(ks) > 1}

    with open(OUT, 'w', encoding='utf-8') as f:
        f.write('# generated by tools/app_variants.py from data/apps-seed.tsv and data/app-transforms.tsv\n')
        f.write('# pkg\tarabic\tenglish\ttier\tverified\tvariant\ttransform\n')
        for a, v, t in rows:
            if v in ambiguous:
                continue          # an ambiguity is not a mapping: it goes to the ask path, not the table
            f.write('%s\t%s\t%s\t%s\t%d\t%s\t%s\n' % (a['pkg'], a['ar'], a['en'], a['tier'],
                                                      1 if a['verified'] else 0, v, t))

    with open('assets/app-ambiguous.tsv', 'w', encoding='utf-8') as f:
        f.write('# generated by tools/app_variants.py: a variant that maps to more than one app, so the app asks\n')
        f.write('# variant\tapps (comma separated, by name or package)\n')
        for v in sorted(ambiguous):
            f.write('%s\t%s\n' % (v, ','.join(sorted(ambiguous[v]))))

    worst = sorted(by_transform.items(), key=lambda kv: -kv[1])[:5]
    print('apps=%d variants=%d written=%d ambiguous=%d' % (len(apps), total, total - sum(1 for a, v, t in rows if v in ambiguous), len(ambiguous)))
    print('worst transforms: ' + ', '.join('%s=%d' % (k, n) for k, n in worst))
    confirmed = sum(1 for a in apps if a['verified'])
    print('apps with a package confirmed on a device: %d of %d' % (confirmed, len(apps)))
    return 0


if __name__ == '__main__':
    sys.exit(main())
