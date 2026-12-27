#!/usr/bin/env python3
"""Archive the release under its own name on the site, and prove it is there before anything is pushed.

main, 27 December, three times in one day: the version being replaced went missing, so previous[0] named a file
nobody could download and the patch gate compared a release with the one before the one before. The rule now has a
step of its own, so it cannot be forgotten inside a longer script:

    python3 tools/archive_release.py SITE_DIR APK VERSION_NAME [PREV0_NAME]

It writes SITE_DIR/ingobia-ai-<VERSION_NAME>.apk, checks the bytes are the APK it was given, checks that the archive
of PREV0_NAME is in the same directory, and refuses (exit 1) if either is missing or different.

    python3 tools/archive_release.py --rehearse

runs the whole thing on a throwaway directory with a fake APK and a fake previous release: a publish step that was
only ever described in a comment is how this went wrong three times.
"""
import hashlib, os, shutil, sys, tempfile


def sha(p):
    h = hashlib.sha256()
    with open(p, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()


def archive(site, apk, version_name, prev0_name=None):
    bad = []
    if not os.path.isfile(apk):
        return ['the APK to archive is not here: %s' % apk]
    dst = os.path.join(site, 'ingobia-ai-%s.apk' % version_name)
    try:
        shutil.copyfile(apk, dst)
    except Exception as e:
        return ['the archive could not be written: %s' % e]
    if sha(dst) != sha(apk):
        bad.append('%s is not the APK it was copied from' % dst)
    if os.path.getsize(dst) < 1000000:
        bad.append('%s is too small to be an APK' % dst)
    if prev0_name:
        p = os.path.join(site, 'ingobia-ai-%s.apk' % prev0_name)
        if not os.path.isfile(p) or os.path.getsize(p) < 1000000:
            bad.append('the release before this one is not on the site: %s' % p)
    return bad


def rehearse():
    tmp = tempfile.mkdtemp(prefix='archive-rehearse-')
    try:
        apk = os.path.join(tmp, 'ingobia-ai.apk')
        with open(apk, 'wb') as f:
            f.write(b'PK' + os.urandom(1500000))
        site = os.path.join(tmp, 'site')
        os.makedirs(site)
        # the release before this one is already on the site, as it is in a real publish
        shutil.copyfile(apk, os.path.join(site, 'ingobia-ai-9.001.apk'))
        bad = archive(site, apk, '9.002', '9.001')
        if bad:
            print('REHEARSE FAIL: %s' % '; '.join(bad)); return 1
        if not os.path.isfile(os.path.join(site, 'ingobia-ai-9.002.apk')):
            print('REHEARSE FAIL: the archive was not written'); return 1
        # and a missing previous release must be refused, not waved through
        bad = archive(site, apk, '9.003', '9.999')
        if not bad:
            print('REHEARSE FAIL: a missing previous release was accepted'); return 1
        print('REHEARSE PASS: the release archives itself, the archive is byte-identical, and a missing previous '
              'release is refused')
        return 0
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def main():
    a = sys.argv[1:]
    if a[:1] == ['--rehearse']:
        return rehearse()
    if len(a) < 3:
        print(__doc__); return 2
    site, apk, vn = a[0], a[1], a[2]
    prev0 = a[3] if len(a) > 3 else None
    bad = archive(site, apk, vn, prev0)
    for b in bad:
        print('  ' + b)
    if bad:
        print('STOP: the release did not archive itself, so nothing is published')
        return 1
    print('archived ingobia-ai-%s.apk%s' % (vn, (' beside ingobia-ai-%s.apk' % prev0) if prev0 else ''))
    return 0


if __name__ == '__main__':
    sys.exit(main())
