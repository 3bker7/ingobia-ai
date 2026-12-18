"""Write the app names the phone's dictionary knows, for the rules that read a name and not the corrector.

`assets/apps.json` is what the app resolves a name with. `assets/apps.tsv` is the generated variant table, and it is
also what `TextEngine` turns into the words the corrector knows - so adding a name there changes how every sentence is
corrected, and measured on 17 December it cost five mangled Facebook names their app (971 right / 143 asked / 9 wrong
against 974 / 145 / 4). This file is the same names for the entry rule only: `KnownApps` reads it, `TextEngine` never
does.
"""

import json
import sys

OUT = 'assets/app-names.tsv'


def main():
    data = json.load(open('assets/apps.json', encoding='utf-8'))
    seen, rows = set(), []
    for app in data.get('apps', []):
        names = [app.get('ar'), app.get('latin'), app.get('franco')] + list(app.get('aliases') or [])
        for name in names:
            name = (name or '').strip()
            if not name or name in seen:
                continue
            seen.add(name)
            primary = '1' if name == (app.get('ar') or '').strip() else '0'
            rows.append((name, (app.get('key') or '').strip(), primary))
    with open(OUT, 'w', encoding='utf-8') as f:
        f.write('# the phone dictionary\'s app names, for KnownApps only (tools/app_names.py)\n')
        f.write('# name\tpackage\tprimary (1 = the app own Arabic name)\n')
        only_primary = '--primary-only' in sys.argv
        for name, pkg, primary in rows:
            if only_primary and primary != '1':
                continue
            f.write('%s\t%s\t%s\n' % (name, pkg, primary))
    print('names=%d' % len(rows))


if __name__ == '__main__':
    main()
