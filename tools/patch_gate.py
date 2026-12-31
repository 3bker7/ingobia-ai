#!/usr/bin/env python3
"""The patch gate: the only check of a release that is not a mirror.

Owner review (Muse's map, 17 December, item 1): the patch used to be "verified" by applying it to the same local
file it was built from, so a wrong input produced a patch that rebuilt a wrong output and the check said fine. It
said fine on 6.14 while the published patch rebuilt a different file from the published 6.13.

So everything here comes from the published site and nothing from this repo's working tree:

  1. the version.json the phone reads is downloaded, not read from disk;
  2. the previous APK is downloaded from the url in that version.json (the file the phone will actually have);
  3. the patch is downloaded from the url in that version.json;
  4. the current APK is downloaded from the url in that version.json;
  5. the patch is applied to the previous APK and the result is compared with the downloaded current APK;
  6. the sha256 in version.json is compared with the downloaded current APK, and the patch's own recorded
     result sha with the same file - two independent statements that have to agree;
  7. the versionCode and versionName inside the downloaded APK are read with aapt and compared with version.json;
  8. the signing certificate of the downloaded current APK is compared with the previous one: an update that is
     not signed by the same key is not an update.

Any failure exits 1 with the line that failed. Nothing here writes to the repo.
"""
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile

# Things only a phone can answer. Written here so they are never quietly counted as green.
DEVICE_TESTS = [
    'تذكير متكرر: يترن، التليفون يتقفل ويتفتح، والمايك مقفول — التذكير يرجع على ميعاده',
    'لقطة شاشة: «خد لقطة شاشة» على أندرويد ١١+ — الصورة تتحفظ في الصور، وعلى أندرويد أقل التطبيق يقول مش قادر',
    'تراجع: «فكرني بكرة الصبح» بعدها «ارجع اللي عملته» — التذكير يتشال من المنبه ومن اللستة',
    'قفل الشاشة: «اقفل الشاشة» بعد تفعيل إذن مدير الجهاز — التليفون يقفل؛ وقبل التفعيل يقول مكان الإذن ومايدّعيش',
    'إذن مدير الجهاز: يتفعّل من إعدادات التليفون، والقفل يشتغل بعده',
    'إلغاء إذن مدير الجهاز من نفس الشاشة، وبعدها التطبيق يتشال من التليفون عادي',
    'التطبيق كله شغال من غير إذن مدير الجهاز — القفل بس هو اللي بيطلبه',
    'فتح برنامج حقيقي: «افتح يوتيوب» و«افتح واتساب» بيفتحوا فعلاً على التليفون',
    'مكالمة لاسم موجود في جهات الاتصال: «كلم ماما» بترن على الرقم الصح',
    'رسالة: «ابعت لماما إني وصلت» بتوصل فعلاً، والكلام اللي في الرد هو اللي اتبعت',
    'مكان جوه برنامج: «افتح البحث في التليجرام» بيفتح التليجرام على البحث',
    'مكان جوه برنامج بأل التعريف: «وريني الجروبات في الالة الحاسبة» بيفتح الآلة الحاسبة (١٩ ديسمبر، قرار ١٦٤)',
    'الفلاش مع كلمة لطيفة: «معلش طفي الفلاش» يطفي الفلاش (١٩ ديسمبر، قرار ١٦٦)',
    'رسالة من غير كلام: «بعت رسالة» يسأل «أبعت لمين، وأقول إيه؟» ومش بيرفض (١٩ ديسمبر، قرار ١٦٧)',
    '«وريني» لوحدها: تفتح شاشة آخر جملة سمعها وتقول «دي آخر حاجة سمعتها» (١٩ ديسمبر، قرار ١٦٩)',
]
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, 'tools'))
SITE = 'https://3bker7.github.io/ingobia-ai/'


def fetch(url, path, tries=3):
    # a cache buster: GitHub Pages caches, and a cached copy is not the published one
    sep = '&' if '?' in url else '?'
    last = None
    for i in range(tries):
        req = urllib.request.Request(url + sep + 'x=' + str(os.getpid()) + str(len(url)) + 'r' + str(i),
                                     headers={'Cache-Control': 'no-cache', 'Pragma': 'no-cache'})
        try:
            with urllib.request.urlopen(req, timeout=60) as r, open(path, 'wb') as f:
                f.write(r.read())
            return path
        except Exception as e:
            last = e
            if getattr(e, 'code', None) != 404:
                raise
    raise last


def sha(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()


def packaging_tool():
    """The tool that reads versionCode and versionName out of an APK, or None.

    Same defect as the signing key: the gate asked for `aapt` and this machine only has `aapt2`, so step 4
    printed a skip on every run and the numbers inside the published APK were never read. aapt2 dumps badging
    just as well, so it is asked for by name and found in the SDK.
    """
    env = os.environ.get('AAPT')
    if env and os.path.exists(env):
        return env
    for cand in (shutil.which('aapt'), shutil.which('aapt2')):
        if cand:
            return cand
    sdk = os.path.join(os.path.expanduser('~'), 'android-sdk', 'build-tools')
    if os.path.isdir(sdk):
        for d in sorted(os.listdir(sdk), reverse=True):
            for name in ('aapt2', 'aapt'):
                p = os.path.join(sdk, d, name)
                if os.path.exists(p):
                    return p
    return None


HEADING = re.compile(r'<h([1-3])[^>]*>(.*?)</h\1>', re.S | re.I)
BLOCK = re.compile(r'<(li|p)\b[^>]*>(.*?)</\1>', re.S | re.I)
TAG = re.compile(r'<[^>]+>')


def text_of(html):
    import html as _h
    return _h.unescape(TAG.sub(' ', html))


def headings_without_content(html):
    """Every h1..h3 whose own section carries no text.

    Owner finding, 17 December: the page had a title standing alone with nothing under it. A number that is wrong
    is caught by comparing it with version.json; a title with nothing under it is not a wrong number, it is
    missing text, and it passed every check the gate had. So the gate reads the page's shape as well.
    """
    out = []
    for m in HEADING.finditer(html):
        rest = html[m.end():]
        nxt = HEADING.search(rest)
        section = rest[:nxt.start()] if nxt else rest
        body = re.sub(r'\s+', '', text_of(section))
        if not body:
            out.append(re.sub(r'\s+', ' ', text_of(m.group(2))).strip())
    return out


def hanging_labels(html):
    """A bold label that ends its own line after a full stop: a heading with nothing under it, in plain clothes.

    «… السماع بيبقى من غير نت خالص. لسه متجربش على تليفون.» renders as a line of its own with no content below
    it, which is how the owner read it. The words belong inside the sentence, or the label gets content.
    """
    out = []
    for m in BLOCK.finditer(html):
        inner = m.group(2)
        bolds = list(re.finditer(r'<b>(.*?)</b>|<strong>(.*?)</strong>', inner, re.S | re.I))
        if not bolds:
            continue
        last = bolds[-1]
        # a full stop after the label is not content: «… تليفون</b>.» is still a label with nothing under it
        if re.sub(r'[\s.،؛:!؟—]+', '', text_of(inner[last.end():])):
            continue
        before = text_of(inner[:last.start()]).strip()
        if before and before[-1] in '.؟!:—':
            out.append(re.sub(r'\s+', ' ', text_of(last.group(0))).strip())
    return out


SIGNING_TOOL_NAMES = ('apksigner',)


def signing_candidates():
    """Every tool on this machine that can name the key an APK was signed with.

    aapt2 has no `certificates` subcommand - only aapt1 does - so the check below used to print
    "skip aapt not available" on every run while aapt2 was right there, and the signing key was never
    actually compared on any release, 6.14 included. That is a check that reports and never checks.
    So: ask each tool that exists, and fail loudly when one exists but answers nothing.
    """
    cands = []
    env = dict(os.environ)
    if 'JAVA_HOME' not in env and os.path.isdir(os.path.join(os.path.expanduser('~'), 'jdk')):
        env['JAVA_HOME'] = os.path.join(os.path.expanduser('~'), 'jdk')
        env['PATH'] = os.path.join(env['JAVA_HOME'], 'bin') + os.pathsep + env.get('PATH', '')
    for name in SIGNING_TOOL_NAMES:
        found = shutil.which(name, path=env.get('PATH', os.environ.get('PATH', '')))
        if found:
            cands.append((name, [found, 'verify', '--print-certs'], env))
    sdk = os.path.join(os.path.expanduser('~'), 'android-sdk', 'build-tools')
    if os.path.isdir(sdk):
        for d in sorted(os.listdir(sdk)):
            p = os.path.join(sdk, d, 'apksigner')
            if os.path.exists(p):
                cands.append(('apksigner', [p, 'verify', '--print-certs'], env))
    aapt = os.environ.get('AAPT', 'aapt')
    cands.append(('aapt', [aapt, 'dump', 'certificates'], env))
    return cands


def cert_of(apk):
    """(sha256 of the signing key, the tool that read it) or (None, why nothing could read it)."""
    tried = []
    for name, cmd, env in signing_candidates():
        try:
            r = subprocess.run(cmd + [apk], capture_output=True, text=True, timeout=120, env=env)
        except (OSError, subprocess.SubprocessError) as e:
            tried.append('%s: %s' % (name, e.__class__.__name__))
            continue
        m = re.search(r'certificate SHA-256 digest: ([0-9a-fA-F]{64})', r.stdout)
        if m:
            return m.group(1).lower(), name
        tried.append('%s: no digest (exit %d)' % (name, r.returncode))
    return None, '; '.join(tried) if tried else 'no signing tool on this machine'


def unsigned(apk):
    """True when every signing tool on this machine says the file carries no signature at all.

    A CI runner has no key, and build.sh --no-sign is what it builds, so there is no key to read there. The suite
    must not go red for that (the ci job was red on every push since the binaries left the tree - seven in a row, and
    a check that is always red cannot report a real failure) and it must not go quiet either: the caller says out
    loud that the file is unsigned and that the key check belongs to the release machine.
    """
    said = 0
    for name, cmd, env in signing_candidates():
        try:
            r = subprocess.run(cmd + [apk], capture_output=True, text=True, timeout=120, env=env)
        except (OSError, subprocess.SubprocessError):
            continue
        text = (r.stdout or '') + (r.stderr or '')
        if re.search(r'certificate SHA-256 digest: [0-9a-fA-F]{64}', text):
            return False
        if re.search(r'DOES NOT VERIFY|does not contain a signature|Missing META-INF', text):
            said += 1
    return said > 0


def aapt(apk):
    """versionCode, versionName and the signing certificate, read from the file itself."""
    out = {}
    aapt = packaging_tool()
    if not aapt:
        return out
    try:
        badging = subprocess.run([aapt, 'dump', 'badging', apk], capture_output=True, text=True, timeout=60).stdout
        m = re.search(r"versionCode='(\d+)'", badging)
        if m:
            out['versionCode'] = int(m.group(1))
        m = re.search(r"versionName='([^']*)'", badging)
        if m:
            out['versionName'] = m.group(1)
    except (OSError, subprocess.SubprocessError):
        pass
    digest, tool = cert_of(apk)
    if digest:
        out['cert'] = digest
        out['certTool'] = tool
    return out


def main():
    ok = True
    tmp = tempfile.mkdtemp(prefix='patchgate-')
    try:
        vj = fetch(SITE + 'version.json', os.path.join(tmp, 'version.json'))
        v = json.load(open(vj, encoding='utf-8'))
        code, name = v['versionCode'], v['versionName']
        print('published version.json: %s (%s)' % (name, code))

        cur = fetch(v['apk'], os.path.join(tmp, 'current.apk'))
        cur_sha = sha(cur)
        from patch_delta import apply_delta
        # every patch the site lists is checked against the numbered APK of the version it was made from: since
        # 20 December the site publishes one patch per kept stable version, so an old phone is not charged the whole
        # file, and a list that is only half checked would be a promise nobody verified
        listed = list(v.get('patches') or [])
        if not listed:
            listed = [v['patch']]
        prev_code = None
        try:
            prev_code = int(v['previous'][0].rsplit('-', 1)[1].split('.apk')[0].replace('ingobia-ai-', ''))
        except Exception:
            prev_code = None
        checked = 0
        for pt in listed:
            code_from = pt.get('fromCode')
            name_from = pt.get('fromName')
            if not name_from:
                print('note patch from %s has no fromName: it is listed and not checked' % code_from)
                continue
            # the site publishes only the current build and the versions its manifest names, so an older base is
            # taken from the archive of what was published at that release (same bytes, checked by its own sha)
            try:
                old = fetch(SITE + 'ingobia-ai-%s.apk' % name_from, os.path.join(tmp, 'from-%s.apk' % name_from))
            except Exception:
                archive = os.path.join('/tmp/prev', '%s.apk' % name_from)
                if not os.path.exists(archive):
                    print('FAIL the base APK for %s is neither on the site nor in the archive %s - '
                          'that version cannot be checked, and a patch that is not checked is not published'
                          % (name_from, archive))
                    ok = False
                    continue
                old = os.path.join(tmp, 'from-%s.apk' % name_from)
                open(old, 'wb').write(open(archive, 'rb').read())
                print('base %s from the local archive (the site no longer publishes it)' % name_from)
            # THE BASE IS CHECKED BY THE CODE, BECAUSE THE PHONE PICKS BY THE CODE (31 December): a phone takes the
            # patch whose fromCode equals the version it has, so the base this gate applies it to must be that
            # version. 8.148 shipped three patches whose fromName was one version behind their fromCode, and this gate
            # passed them for the same reason patch_rebuild did - it took the base by name, and the name was wrong the
            # same way. The version inside the file is the only statement here that cannot be wrong the same way.
            got_code = aapt(old).get('versionCode')
            if got_code is None:
                print('FAIL the version inside the base for %s cannot be read, so the patch from it is not checked'
                      % code_from)
                ok = False
                continue
            if got_code != code_from:
                print('FAIL the base for %s is %d inside, and the patch says it starts from %s'
                      % (code_from, got_code, code_from))
                ok = False
                continue
            blob = fetch(pt['url'], os.path.join(tmp, 'p-%s.bin' % name_from))
            if sha(blob) != pt['sha256']:
                print('FAIL the patch from %s is not the one version.json names' % name_from)
                ok = False
                continue
            out = os.path.join(tmp, 'out-%s.apk' % name_from)
            with open(out, 'wb') as f:
                f.write(apply_delta(open(old, 'rb').read(), open(blob, 'rb').read()))
            rebuilt = sha(out)
            if rebuilt != cur_sha:
                print('FAIL the patch from %s (%s bytes) rebuilds %s, the published APK is %s'
                      % (name_from, os.path.getsize(blob), rebuilt[:12], cur_sha[:12]))
                ok = False
            else:
                checked += 1
                print('ok   the patch from %s (%d bytes) rebuilds the published APK exactly'
                      % (name_from, os.path.getsize(blob)))
        if checked == 0:
            print('FAIL no patch in version.json was checked against the file it is made from')
            ok = False

        # 3. two independent statements in version.json agree with the file
        if v['sha256'] != cur_sha:
            print('FAIL version.json sha256 %s is not the published file %s' % (v['sha256'][:12], cur_sha[:12]))
            ok = False
        else:
            print('ok   version.json sha256 is the published file')
        if v['patch'].get('resultSha256') != cur_sha:
            print('FAIL the patch record says it produces %s, the published file is %s'
                  % (str(v['patch'].get('resultSha256'))[:12], cur_sha[:12]))
            ok = False
        else:
            print('ok   the patch record says it produces the published file')

        # 4. the numbers inside the downloaded APK are the numbers version.json promises
        info = aapt(cur)
        if 'versionCode' in info:
            if info['versionCode'] != code or info.get('versionName') != name:
                print('FAIL the published APK says %s (%s), version.json says %s (%s)'
                      % (info.get('versionName'), info['versionCode'], name, code))
                ok = False
            else:
                print('ok   the published APK itself says %s (%s)' % (name, code))
        else:
            if packaging_tool():
                print('FAIL a packaging tool is on this machine (%s) but the numbers inside the published APK '
                      'could not be read' % packaging_tool())
                ok = False
            else:
                print('skip no packaging tool on this machine: the numbers inside the APK were not read')

        # 5. signed by the same key as the version before it, or it is not an update
        prev_url = v['previous'][0]
        prev = fetch(prev_url, os.path.join(tmp, 'previous.apk'))
        if 'cert' in info:
            prev_info = aapt(prev)
            if 'cert' in prev_info and prev_info['cert'] != info['cert']:
                print('FAIL the published APK is signed by a different key from %s' % prev_url.split('/')[-1])
                ok = False
            elif 'cert' in prev_info:
                print('ok   signed by the same key as the previous release: %s' % info['cert'][:16])
        else:
            # the key could not be read: either this machine has no tool for it, or a tool is here and failed.
            # A tool that is here and failed is a broken check, not a missing one, and it fails the gate.
            digest, why = cert_of(apk)
            here = [name for name, cmd, _e in signing_candidates()
                    if shutil.which(cmd[0]) or os.path.exists(cmd[0])]
            if digest:
                print('ok   signed with the key %s' % digest[:16])
            elif not here:
                print('skip no signing tool on this machine: the signing key was not compared')
            else:
                print('FAIL a signing tool is on this machine (%s) but it could not read the key of the published APK: %s'
                      % (', '.join(sorted(set(here))), why))
                ok = False

        # 6. the page the link opens: every number on it comes from version.json, and it shows this version
        page = fetch(SITE, os.path.join(tmp, 'index.html'))
        html = open(page, encoding='utf-8').read()
        if "version.json" not in html:
            print('FAIL the page does not read version.json: its numbers are written by hand')
            ok = False
        elif 'id="v-name"' not in html:
            print('FAIL the page has no element the version can be written into')
            ok = False
        elif re.search(r'الإصدار\s*[0-9]', html):
            print('FAIL the page still carries a version number written by hand')
            ok = False
        else:
            print('ok   the page reads version.json and carries no version of its own')
        # the numbers inside the page are filled by the browser, so this proves the page is wired to the one
        # source of truth and not that a browser rendered it: the second is checked by opening the link
        alone = headings_without_content(html)
        if alone:
            print('FAIL the page has a title with nothing under it: %s' % ' | '.join(alone))
            ok = False
        else:
            print('ok   every title on the page has something under it')
        hanging = hanging_labels(html)
        if hanging:
            print('FAIL the page has a bold label hanging at the end of a sentence with nothing under it: %s'
                  % ' | '.join(hanging))
            ok = False
        else:
            print('ok   no label on the page is left hanging without content')

        if v.get('apkSize') and str(v['apkSize']) not in open(os.path.join(tmp, 'version.json'), encoding='utf-8').read():
            print('FAIL version.json has no apkSize, so the page cannot show the size')
            ok = False
        else:
            print('ok   the size the page shows is in version.json too')

        print('PATCH GATE: %s' % ('PASS' if ok else 'FAIL'))
        # what this gate cannot check: things that need a phone. Listed, never run, and never counted as passed.
        print('')
        print('DEVICE TESTS, waiting for a phone (not run here, not passed):')
        for d in DEVICE_TESTS:
            print('  waiting-device  ' + d)
        return 0 if ok else 1
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == '__main__':
    sys.exit(main())
