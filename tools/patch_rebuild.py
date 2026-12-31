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
import hashlib, json, os, re, subprocess, sys, tempfile, time, urllib.request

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


ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def aapt2_path():
    """The tool that reads a version out of an APK, wherever this box keeps it."""
    dirs = []
    for env in ('ANDROID_HOME', 'ANDROID_SDK_ROOT'):
        v = os.environ.get(env)
        if v:
            dirs.append(os.path.join(v, 'build-tools'))
    dirs.append(os.path.expanduser('~/android-sdk/build-tools'))
    for d in dirs:
        if not os.path.isdir(d):
            continue
        for sub in sorted(os.listdir(d), reverse=True):
            p = os.path.join(d, sub, 'aapt2')
            if os.access(p, os.X_OK):
                return p
    return None


def version_of(path):
    """(versionCode, versionName) the APK itself carries - None when it cannot be read."""
    tool = aapt2_path()
    if tool is None or not os.path.exists(path):
        return (None, None)
    try:
        out = subprocess.run([tool, 'dump', 'badging', path], capture_output=True, text=True, timeout=120).stdout
    except Exception:
        return (None, None)
    m = re.search(r"versionCode='(\d+)'", out)
    n = re.search(r"versionName='([^']*)'", out)
    return (int(m.group(1)) if m else None, n.group(1) if n else None)


_ARCHIVES = None


def archives():
    """code -> (path, name) for every release archive this repo holds."""
    global _ARCHIVES
    if _ARCHIVES is None:
        _ARCHIVES = {}
        for f in sorted(os.listdir(ROOT)):
            if not (f.startswith('ingobia-ai-') and f.endswith('.apk')):
                continue
            full = os.path.join(ROOT, f)
            code, name = version_of(full)
            if code is not None and code not in _ARCHIVES:
                _ARCHIVES[code] = (full, name)
    return _ARCHIVES


def real_apk(b):
    """A 404 page is not a base: GitHub Pages answers a missing file with HTML and a 200."""
    return len(b) > 1000000 and b[:2] == b'PK'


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
        # THE BASE IS CHOSEN BY THE CODE, BECAUSE THAT IS HOW THE PHONE CHOOSES (31 December). A phone picks the
        # patch whose fromCode equals the version it has (Updater: fromCode == installedCode); this check used to take
        # the base by NAME, from version.json's fromName. 8.148 shipped with three patches whose fromName was one
        # version behind their fromCode: each rebuilt the published file from the wrong base, the check passed because
        # the name and the patch were wrong the same way, and a phone on 8.147 was handed a file no zip opener takes.
        # Now the base is found by code, the code is read from the APK itself, and a base whose code cannot be read is
        # a failure - a patch that was not checked is a patch that can be broken.
        base = None
        local, local_name = archives().get(p['fromCode'], (None, None))
        if local is not None:
            if p.get('fromName') and local_name and local_name != p['fromName']:
                print('FAIL %s: fromName says %s, but the archive whose inside is %d is %s'
                      % (name, p['fromName'], p['fromCode'], local_name))
                bad += 1
                continue
            base = open(local, 'rb').read()
            print('note %s: base %s from the repo archive, its own code is %d'
                  % (name, local_name, p['fromCode']))
        else:
            try:
                base = get(SITE + 'ingobia-ai-%s.apk?x=%d-%d' % (name, stamp, p['fromCode']))
                if not real_apk(base):
                    raise IOError('the site answered %d bytes that are not an APK' % len(base))
            except Exception as e:
                print('FAIL %s: the base APK could not be downloaded (%s)' % (name, e.__class__.__name__))
                bad += 1
                continue
            tmp = tempfile.NamedTemporaryFile(suffix='.apk', delete=False)
            try:
                tmp.write(base)
                tmp.close()
                got_code, got_name = version_of(tmp.name)
            finally:
                try:
                    os.unlink(tmp.name)
                except Exception:
                    pass
            if got_code is None:
                print("FAIL %s: the base's own version cannot be read, so this patch is not checked" % name)
                bad += 1
                continue
            if got_code != p['fromCode']:
                print('FAIL %s: the base on the site is %d (%s), and this patch says it starts from %d'
                      % (name, got_code, got_name, p['fromCode']))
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
