#!/usr/bin/env python3
"""Every patch in version.json must rebuild the file being published, before anything leaves.

26 December, a live defect: five patches were published that did not rebuild the
published APK - a phone on 8.135 to 8.139 that took the patch got a file no zip
opener would accept. The cause was a base APK downloaded from the site that was
not the version it claimed (a cache served the same file for four of them), so
each patch rebuilt a file that was never published.

patch_gate.py checks this against the site, which is after the fact. This runs
before publishing: it downloads each base from the site with a cache-buster,
applies the local patch, and refuses the release if the result is not the APK
about to be published. A base that cannot be fetched is a failure, not a skip:
a patch that was not checked is a patch that can be broken.

    python3 tools/patch_rebuild.py [path-to-apk-being-published]
"""
import hashlib, json, os, sys, time, urllib.request

SITE = 'https://3bker7.github.io/ingobia-ai/'
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from patch_delta import apply_delta


def sha(b):
    return hashlib.sha256(b).hexdigest()


def get(url, tries=3):
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers={'Cache-Control': 'no-cache', 'Pragma': 'no-cache'})
            return urllib.request.urlopen(req, timeout=60).read()
        except Exception as e:
            last = e
            time.sleep(1 + i)
    raise last


def main():
    apk = sys.argv[1] if len(sys.argv) > 1 else 'ingobia-ai.apk'
    if not os.path.exists(apk):
        print('STOP: %s is not here, so the patches cannot be checked against it' % apk)
        return 1
    target = sha(open(apk, 'rb').read())
    v = json.load(open('version.json', encoding='utf-8'))
    print('checking every patch against %s (%s)' % (apk, target[:12]))
    bad = 0
    stamp = int(time.time())
    for p in v.get('patches') or []:
        name = p.get('fromName') or ''
        path = 'patches/%d-%d.bin' % (p['fromCode'], v['versionCode'])
        if not os.path.exists(path):
            print('FAIL %s: %s is named but not here' % (name, path))
            bad += 1
            continue
        blob = open(path, 'rb').read()
        if sha(blob) != p['sha256']:
            print('FAIL %s: %s is not the file version.json names' % (name, path))
            bad += 1
            continue
        # A 404 PAGE IS NOT A BASE (27 December): GitHub Pages answers a missing file with an HTML page and a 200,
        # so a download of a version the site no longer carries used to arrive as 9 KB of HTML and the delta was
        # applied to it. The result was a file that looked built and was not the published one. A base must be a zip
        # the size of an APK before it is used.
        def real_apk(b):
            return len(b) > 1000000 and b[:2] == b'PK'
        try:
            base = get(SITE + 'ingobia-ai-%s.apk?x=%d-%d' % (name, stamp, p['fromCode']))
            if not real_apk(base):
                raise IOError('the site answered %d bytes that are not an APK' % len(base))
        except Exception as first:
            # a base the site has pruned: the local archive holds the same bytes, and the check still decides by the
            # result, so a base that is not the right version cannot pass it
            # THE REPO'S OWN ARCHIVE FIRST (27 December): the plain address is whatever the site publishes today, so
            # using it for an older version applies a delta to the wrong file. The archive of that exact version is
            # in the repo, and the result is what decides, so a wrong archive still cannot pass.
            local = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                                 'ingobia-ai-%s.apk' % name)
            if not os.path.exists(local):
                local = os.path.join('/tmp/prev', '%s.apk' % name)
            if os.path.exists(local):
                base = open(local, 'rb').read()
                print('note %s: taken from the local archive, the site no longer publishes it' % name)
            else:
                # the version being replaced is the one the site publishes at the plain address until the new
                # release lands: its archive name appears only after that
                try:
                    base = get(SITE + 'ingobia-ai.apk?x=%d-%d' % (stamp, p['fromCode']))
                    if not real_apk(base):
                        raise IOError('the plain address answered %d bytes that are not an APK' % len(base))
                    print('note %s: taken from the plain address, its archive name is not published yet' % name)
                except Exception as e:
                    print('FAIL %s: the base APK could not be downloaded (%s, then %s)'
                          % (name, first.__class__.__name__, e.__class__.__name__))
                    bad += 1
                    continue
        try:
            out = apply_delta(base, blob)
        except Exception as e:
            print('FAIL %s: the patch does not apply to the published base (%s)' % (name, e.__class__.__name__))
            bad += 1
            continue
        got = sha(out)
        if got != target:
            print('FAIL %s: the patch rebuilds %s, not the file being published (%s)'
                  % (name, got[:12], target[:12]))
            bad += 1
        elif out[:2] != b'PK':
            print('FAIL %s: the rebuild is not a zip' % name)
            bad += 1
        else:
            print('ok   %s: %d bytes rebuild the published APK exactly' % (name, len(blob)))
    if bad:
        print('STOP: %d patch(es) do not rebuild the file being published; nothing is published' % bad)
        return 1
    print('every patch rebuilds the file being published')
    return 0


if __name__ == '__main__':
    sys.exit(main())
