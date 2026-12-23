#!/usr/bin/env python3
"""Does the generator still make the corpus that was frozen?

    python3 tools/corpus_drift.py

Main's decision, 23 December: freeze what exists as v1, port the owner's corrections into the generator, and add
this check - regenerate into a temp directory and assert the only differences from v1 are the corrections, each
with its note. Anything else drifting fails the build.

What it compares: every row as (kind, intent, sentence). That is the corpus: the kind is what family the sentence
belongs to, the intent is the expectation the app is judged against, and the sentence is the words he said. The
fourth column ("how this row was made") is provenance and is reported, not judged.

Two things it reports without failing, and says why:

  * row order. v1's `heldout` carries hand moves - rows his corrections pushed to a new block, and the forty-row
    offer family that was regrouped by hand on 21 December - so the generator's sort does not put them back in
    the same places. The committed file is v1 and it is what every row number refers to; a regeneration is for
    reading, not for replacing it.
  * the provenance column, which changes whenever a family's wording in the generator changes.

It also refuses to run if `data/corpus` changed while it was running: the generator's --out was added on 23
December, and before that a run without it overwrote the frozen files. A check that can destroy the thing it is
checking is not a check.
"""
import hashlib, os, shutil, subprocess, sys, tempfile
from collections import Counter

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FILES = ("train", "heldout", "heldout2")


def sha(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()


def rows(path):
    out = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            if line.startswith("#") or not line.strip():
                continue
            out.append(tuple(line.rstrip("\n").split("\t")))
    return out


def main():
    before = {name: sha(os.path.join(HERE, "data/corpus/%s.tsv" % name)) for name in FILES}
    tmp = tempfile.mkdtemp(prefix="corpus-drift-")
    try:
        # the generator's default is the live corpus version (v2 since 23 December); --v1 would reproduce the frozen
        # set, which is checked by its own hashes in tools/corpus_version.py rather than by regeneration
        for argv in ([], ["--seed2", "1"]):
            r = subprocess.run([sys.executable, os.path.join(HERE, "tools/corpus_gen.py"), "--out", tmp] + argv,
                               cwd=HERE, capture_output=True, text=True)
            if r.returncode != 0:
                print("CORPUS DRIFT: FAIL - the generator refused to run:")
                print((r.stdout + r.stderr).strip()[:2000])
                return 1
        after = {name: sha(os.path.join(HERE, "data/corpus/%s.tsv" % name)) for name in FILES}
        for name in FILES:
            if before[name] != after[name]:
                print("CORPUS DRIFT: FAIL - data/corpus/%s.tsv changed during the check (the generator wrote over "
                      "the frozen file); the corpus is not trustworthy until it is restored from git" % name)
                return 1

        failed = False
        for name in FILES:
            want = rows(os.path.join(HERE, "data/corpus/%s.tsv" % name))
            got = rows(os.path.join(tmp, "%s.tsv" % name))
            cw = Counter(r[:3] for r in want)
            cg = Counter(r[:3] for r in got)
            only_w, only_g = cw - cg, cg - cw
            order = sum(1 for a, b in zip(want, got) if a[:3] != b[:3])
            prov = sum(1 for a, b in zip(want, got) if a[:3] == b[:3] and a[3:] != b[3:])
            if only_w or only_g:
                failed = True
                print("CORPUS DRIFT: FAIL - %s.tsv: %d rows the generator no longer makes, %d rows it makes that "
                      "are not in the frozen file" % (name, sum(only_w.values()), sum(only_g.values())))
                for row in list(only_w)[:5]:
                    print("    frozen only: %s" % "\t".join(row))
                for row in list(only_g)[:5]:
                    print("    generated only: %s" % "\t".join(row))
            else:
                print("CORPUS DRIFT: %-9s %d rows, same rows and same intents (%d in a different position, %d with "
                      "different provenance)" % (name, len(want), order, prov))
        if failed:
            return 1
        print("CORPUS DRIFT: PASS - the generator makes the frozen corpus, corrections included")
        return 0
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())
