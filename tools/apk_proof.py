#!/usr/bin/env python3
"""The binary carries every Arabic string the release source carries.

Why this exists: 466 was built from a tree where Home.java was still release-465's, and every gate said green,
because nothing compared the binary to the source it claims to be built from. Every reply, every question and
every word the app says is an Arabic literal in src/. A literal the source carries and the APK does not is proof
that the binary is not this tree's binary.

The rule works on any commit and carries no list of words: for every string literal in the release source that
contains Arabic letters, the literal must be findable in the APK's dex. Escape sequences are decoded first,
because the dex holds a real newline where the source writes \\n.

  tools/apk_proof.py build/ingobia-ai.apk     the release source against a build
  tools/apk_proof.py --self-check             the checker's own logic, no APK needed
"""
import glob
import os
import re
import sys
import zipfile

ARABIC = re.compile('[\u0600-\u06FF]')
# The measurement door is not in a release build (src/debug), and MeasureDoor is the release stub of it.
SKIP = ('MeasureDoor.java',)


def java_literals(text):
    """Every string literal in a Java file, with comments and character literals left out."""
    out, i, n = [], 0, len(text)
    while i < n:
        c = text[i]
        if c == '/' and i + 1 < n and text[i + 1] == '/':
            j = text.find('\n', i)
            i = n if j < 0 else j + 1
        elif c == '/' and i + 1 < n and text[i + 1] == '*':
            j = text.find('*/', i + 2)
            i = n if j < 0 else j + 2
        elif c == '"':
            j, buf = i + 1, []
            while j < n:
                if text[j] == '\\':
                    buf.append(text[j:j + 2])
                    j += 2
                    continue
                if text[j] == '"':
                    break
                buf.append(text[j])
                j += 1
            out.append(''.join(buf))
            i = j + 1
        elif c == "'":
            j = i + 1
            while j < n:
                if text[j] == '\\':
                    j += 2
                    continue
                if text[j] == "'":
                    break
                j += 1
            i = j + 1
        else:
            i += 1
    return out


def decode(lit):
    """The string Java compiles: \\n is a newline in the dex, not a backslash and an n."""
    out, i = [], 0
    while i < len(lit):
        c = lit[i]
        if c == '\\' and i + 1 < len(lit):
            e = lit[i + 1]
            out.append({'n': '\n', 't': '\t', 'r': '\r', '"': '"', "'": "'", '\\': '\\'}.get(e, '\\' + e))
            i += 2
        else:
            out.append(c)
            i += 1
    return ''.join(out)


def release_literals(root='.'):
    """The Arabic literals a release build compiles: every src file except the measurement door."""
    found = set()
    for path in glob.glob(os.path.join(root, 'src', '**', '*.java'), recursive=True):
        if os.path.basename(path) in SKIP or os.sep + 'debug' + os.sep in path:
            continue
        for raw in java_literals(open(path, encoding='utf-8').read()):
            if '\\u' in raw:
                continue  # a unicode escape is the same string spelled another way; not a sentence
            s = decode(raw)
            if len(s.strip()) >= 2 and ARABIC.search(s):
                found.add(s)
    return found


def dex_bytes(apk):
    with zipfile.ZipFile(apk) as z:
        return b''.join(z.read(n) for n in z.namelist() if n.endswith('.dex'))


def missing(apk, literals):
    """The literals the source carries and this binary does not."""
    d = dex_bytes(apk)
    return sorted(s for s in literals if s.encode('utf-8') not in d)


def self_check():
    """The checker separates a literal from a comment, decodes an escape, and finds a literal a dex lacks."""
    import tempfile
    bad = []
    with tempfile.TemporaryDirectory() as tmp:
        os.makedirs(os.path.join(tmp, 'src', 'ai'))
        open(os.path.join(tmp, 'src', 'ai', 'A.java'), 'w', encoding='utf-8').write(
            'class A {\n'
            '    // «كلمة في تعليق» is a comment, not a string\n'
            '    /* «كلمة في تعليق تاني» */\n'
            '    String a = "الوضع الداكن";\n'
            '    String b = "سطر\\nجديد";\n'
            "    char c = 'x';\n"
            '}\n')
        lits = release_literals(tmp)
        if 'الوضع الداكن' not in lits:
            bad.append('a real literal was not collected')
        if any('تعليق' in s for s in lits):
            bad.append('a literal inside a comment was collected')
        if 'سطر\nجديد' not in lits:
            bad.append('an escape was not decoded: the dex holds a newline, not a backslash and an n')
    # a dex that holds one of the two literals must report the other, or the check cannot separate
    dex = 'الوضع الداكن'.encode('utf-8')
    got = [s for s in ['الوضع الداكن', 'مش موجود'] if s.encode('utf-8') not in dex]
    if got != ['مش موجود']:
        bad.append('the comparison does not separate a literal the binary has from one it lacks: %r' % (got,))
    if bad:
        print('FAIL the APK proof cannot tell what it is looking at:')
        for b in bad:
            print('  ' + b)
        return 1
    print('apk proof: a literal is told from a comment, an escape is decoded, and a missing literal is reported')
    return 0


def main(argv):
    if '--self-check' in argv:
        return self_check()
    apks = [a for a in argv if not a.startswith('-')]
    if not apks:
        print(__doc__.strip().splitlines()[-1], file=sys.stderr)
        return 2
    lits = release_literals()
    worst = 0
    for apk in apks:
        if not os.path.isfile(apk):
            print('no APK at %s' % apk, file=sys.stderr)
            return 2
        miss = missing(apk, lits)
        if miss:
            worst = 1
            print('FAIL %s does not carry %d of the %d Arabic strings this source carries:' % (apk, len(miss), len(lits)))
            for s in miss[:20]:
                print('  «%s»' % s.replace('\n', '\\n'))
            if len(miss) > 20:
                print('  ... and %d more' % (len(miss) - 20))
        else:
            print('PASS %s carries all %d Arabic strings the release source carries' % (apk, len(lits)))
    return worst


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
