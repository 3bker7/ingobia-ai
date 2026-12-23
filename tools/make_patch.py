#!/usr/bin/env python3
"""Makes the small update patch between two signed APKs and prints the block version.json needs.

    python3 tools/make_patch.py old.apk new.apk FROM_CODE TO_CODE [FROM_NAME [TO_NAME]]

Writes patches/<FROM>-<TO>.bin and prints the JSON. The patch is only used by a phone that has exactly the
FROM version: anything else downloads the whole file (see PatchPick).
"""
import hashlib, json, os, subprocess, sys

def sha(p):
    h = hashlib.sha256()
    with open(p, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()

def main():
    if len(sys.argv) not in (5, 6, 7):
        print(__doc__); sys.exit(2)
    old, new, frm, to = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4])
    # THE NAME OF THE VERSION THE PATCH IS MADE FROM (23 December): the block used to carry only fromCode, and the
    # patch gate refuses a patch it cannot name the source of - so 438 was published with two patches the gate
    # could not check. The block now says it, and the publish check refuses a block that does not.
    from_name = sys.argv[5] if len(sys.argv) > 5 else None
    os.makedirs('patches', exist_ok=True)
    out = 'patches/%d-%d.bin' % (frm, to)
    r = subprocess.run([sys.executable, 'tools/patch_delta.py', old, new, out],
                       capture_output=True, text=True)
    print(r.stdout.strip())
    if r.returncode != 0 or 'identical True' not in r.stdout:
        print('STOP: the patch does not rebuild the new file'); sys.exit(1)
    block = {
        'fromCode': frm,
        **({'fromName': from_name} if from_name else {}),
        'url': 'https://3bker7.github.io/ingobia-ai/' + out,
        'sha256': sha(out),
        'size': os.path.getsize(out),
        'resultSha256': sha(new),
    }
    print(json.dumps({'patch': block}, ensure_ascii=False, indent=1))
    with open('/tmp/patch-block.json', 'w') as f:
        json.dump(block, f, ensure_ascii=False)

if __name__ == '__main__':
    main()
