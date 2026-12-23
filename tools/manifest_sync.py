#!/usr/bin/env python3
"""The repo's version.json and the site's must say the same thing.

    python3 tools/manifest_sync.py            # compare, exit 1 on disagreement
    python3 tools/manifest_sync.py --wait 90  # give the CDN up to N seconds to catch up

main's instruction, 23 December: three times now the same shape has bitten us - the patch key that pointed at the
wrong file, the orphan patch the site served after the manifest stopped naming it, the local build that overwrote the
shipped binary, and now a site serving 437 while a reader of the repo saw 435. Two places that must agree, and only
one of them updated by the step that changes the other.

So this compares the two, on the three fields that decide what a phone installs: versionCode, versionName, sha256.
It is wired into the publishing step (which now writes version.json to main as part of publishing) and into the
suite, so a disagreement fails loudly instead of waiting for somebody to go looking.
"""
import json
import sys
import time
import urllib.request

HERE = __file__.rsplit('/tools/', 1)[0]
LIVE = 'https://3bker7.github.io/ingobia-ai/version.json'
FIELDS = ('versionCode', 'versionName', 'sha256')


def local():
    with open(HERE + '/version.json', encoding='utf-8') as f:
        return json.load(f)


def live():
    req = urllib.request.Request(LIVE + '?cb=%d' % int(time.time() * 1000),
                                 headers={'Cache-Control': 'no-cache', 'User-Agent': 'ingobia-manifest-sync'})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read().decode('utf-8'))


def compare(a, b):
    bad = []
    for f in FIELDS:
        if a.get(f) != b.get(f):
            bad.append('%s: repo %r, site %r' % (f, a.get(f), b.get(f)))
    return bad


def main(argv):
    wait = 0
    if '--wait' in argv:
        wait = int(argv[argv.index('--wait') + 1])
    a = local()
    deadline = time.time() + wait
    while True:
        try:
            b = live()
            bad = compare(a, b)
        except Exception as e:
            bad = ['the site could not be read: %s' % e]
        if not bad:
            print('MANIFEST SYNC: PASS - repo and site both say %s (%s) %s'
                  % (a.get('versionCode'), a.get('versionName'), str(a.get('sha256'))[:12]))
            return 0
        if time.time() >= deadline:
            break
        time.sleep(10)
    print('MANIFEST SYNC: FAIL - the repo and the site disagree about what a phone would install')
    for line in bad:
        print('  ' + line)
    print('  Fix: the publishing step writes version.json to main as part of publishing. If the site is behind, the')
    print('  publish did not finish; if the repo is behind, nothing was published from this tree.')
    return 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
