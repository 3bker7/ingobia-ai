#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يفحص الكوربس: الشريحة المحجوزة محجوزة فعلًا، وكل تطبيق وكل جزء متغطي.

Checks the corpus rather than trusting the generator that wrote it. The generator can claim a sentence is
held out; only a separate reader can show it. Every check below reads the written files and the sources,
never the generator's own counters, and the script exits non-zero so the suite stops on a real leak.

What it checks:
  1. the slot vocabularies are disjoint, and the two template families share no shape;
  2. no held-out sentence is a training sentence;
  3. no held-out sentence is a phrase the app itself was taught (IntentModel.java);
  4. no held-out sentence is already in one of the app's own report sets (assets/heldout.tsv, unseen*.tsv,
     coverage-*.tsv): a sentence in two report sets is counted twice and means nothing;
  5. the manifest's counts match the files;
  6. every app in data/apps-seed.tsv appears in training at least twice, in two different phrasings, and
     every section in assets/sections.tsv appears at least once (plan row 22);
  7. every intent has at least 8 training rows;
  8. how much of the held-out grammar is also in the shipped model's own training grammar (model/gen.py),
     because the trained model's numbers on a shape it was trained on are not a comparison.

Run: python3 tools/corpus_check.py
"""
import json
import os
import re
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
import corpus_gen  # noqa: E402  (the vocabularies and the template families, to be checked)

FAIL = []


def fail(what):
    FAIL.append(what)
    print("FAIL " + what)


def ok(what):
    print("ok   " + what)


def rows(path):
    out = []
    with open(os.path.join(ROOT, path), encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line.strip() or line.lstrip().startswith("#"):
                continue
            out.append(line.split("\t"))
    return out


def key(s):
    """The sentence as the app compares it: letters folded, diacritics gone, spacing collapsed.

    Owner review, 17 December: the leak check compared literal text, so a held-out «خرائط» and a training «خرايط»
    - the same sentence to the app - passed as two. The check now compares the folded form and fails on a match.
    The measurement is untouched: this is the guard, not the yardstick.
    """
    s = (s or "").strip()
    s = re.sub(r"[\u064B-\u0652\u0640]", "", s)
    s = s.replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ى", "ي").replace("ة", "ه")
    s = s.replace("ؤ", "و").replace("ئ", "ي")
    s = re.sub(r"\s+", " ", s)
    return s.strip()


def sentences(path):
    return [r[2].strip() for r in rows(path) if len(r) >= 3]


def shape(template):
    """A template with its slots blanked, so two families can be compared by shape rather than by words."""
    return re.sub(r"\{\w+\}", "{X}", template).strip()


def main():
    train = sentences("data/corpus/train.tsv")
    held = sentences("data/corpus/heldout.tsv")
    if not train or not held:
        fail("a corpus file is empty or missing: run python3 tools/corpus_gen.py")
        return 1
    print("corpus: " + str(len(train)) + " training rows, " + str(len(held)) + " held-out rows")

    # 1. the vocabularies and the families
    slots = [("names", corpus_gen.NAMES_T, corpus_gen.NAMES_H),
             ("times", corpus_gen.TIMES_T, corpus_gen.TIMES_H),
             ("notes", corpus_gen.NOTES_T, corpus_gen.NOTES_H),
             ("queries", corpus_gen.QUERIES_T, corpus_gen.QUERIES_H),
             ("status", corpus_gen.STATUS_T, corpus_gen.STATUS_H),
             ("numbers", corpus_gen.NUMS_T, corpus_gen.NUMS_H),
             ("questions", corpus_gen.OFF_T, corpus_gen.OFF_H)]
    for name, t, h in slots:
        shared = set(t) & set(h)
        if shared:
            fail("the " + name + " vocabularies overlap: " + ", ".join(sorted(shared)[:5]))
        else:
            ok("the " + name + " vocabularies are disjoint (" + str(len(t)) + " / " + str(len(h)) + ")")

    train_shapes, held_shapes = set(), set()
    for family in (corpus_gen.T, corpus_gen.CLAUSE_T):
        for tpls in family.values():
            for t in (tpls if isinstance(tpls, list) else [tpls]):
                train_shapes.add(shape(t))
    for tpls in corpus_gen.GLUED_T.values():
        for t in tpls:
            train_shapes.add(shape(t))
    for t in corpus_gen.LONG_T + corpus_gen.SECTION_T + corpus_gen.COMPOUND_T:
        train_shapes.add(shape(t))
    for family in (corpus_gen.H, corpus_gen.CLAUSE_H):
        for tpls in family.values():
            for t in (tpls if isinstance(tpls, list) else [tpls]):
                held_shapes.add(shape(t))
    for tpls in corpus_gen.GLUED_H.values():
        for t in tpls:
            held_shapes.add(shape(t))
    for t in corpus_gen.LONG_H + corpus_gen.SECTION_H + corpus_gen.COMPOUND_H:
        held_shapes.add(shape(t))
    shared_shapes = train_shapes & held_shapes
    if shared_shapes:
        fail("a template shape is in both families: " + ", ".join(sorted(shared_shapes)[:5]))
    else:
        ok("the two template families share no shape (" + str(len(train_shapes)) + " / "
           + str(len(held_shapes)) + ")")

    # 1b. the third family's slots are its own, and none of its shapes is in either other family
    third_slots = [("third names", corpus_gen.NAMES_C, corpus_gen.NAMES_T + corpus_gen.NAMES_H),
                   ("third times", corpus_gen.TIMES_C, corpus_gen.TIMES_T + corpus_gen.TIMES_H),
                   ("third notes", corpus_gen.NOTES_C, corpus_gen.NOTES_T + corpus_gen.NOTES_H),
                   ("third queries", corpus_gen.QUERIES_C, corpus_gen.QUERIES_T + corpus_gen.QUERIES_H),
                   ("third status", corpus_gen.STATUS_C, corpus_gen.STATUS_T + corpus_gen.STATUS_H)]
    for name, mine, others in third_slots:
        shared = set(mine) & set(others)
        if shared:
            fail("the " + name + " overlap the other families: " + ", ".join(sorted(shared)[:5]))
        else:
            ok("the " + name + " are its own (" + str(len(mine)) + ")")
    third_shapes = set()
    for tpls in corpus_gen.C.values():
        for t in tpls:
            third_shapes.add(shape(t))
    clash = third_shapes & (train_shapes | held_shapes)
    if clash:
        fail("a third-family shape is in another family: " + ", ".join(sorted(clash)[:5]))
    else:
        ok("no third-family shape is in either other family (" + str(len(third_shapes)) + " shapes)")

    # 2. nothing held out is a training sentence
    train_set = set(train)
    train_keys = set(key(t) for t in train)
    leaked = [s for s in held if key(s) in train_keys]
    if leaked:
        fail(str(len(leaked)) + " held-out sentences are training sentences, first: " + leaked[0])
    else:
        ok("no held-out sentence is a training sentence")

    # 3. nothing held out is a phrase the app was taught
    taught = corpus_gen.taught_phrases()
    taught_keys = set(key(t) for t in taught)
    hits = [s for s in held if key(s) in taught_keys]
    if hits:
        fail(str(len(hits)) + " held-out sentences are taught phrases, first: " + hits[0])
    else:
        ok("no held-out sentence is a phrase the app was taught (" + str(len(taught)) + " taught phrases)")

    # 4. nothing held out is already in one of the app's own report sets
    report_sets = ["assets/heldout.tsv", "assets/coverage-shaped.tsv", "assets/coverage-unseen.tsv"] + \
                  ["assets/unseen%d.tsv" % i for i in range(2, 9)]
    already = set()
    for path in report_sets:
        full = os.path.join(ROOT, path)
        if not os.path.isfile(full):
            continue
        for r in rows(path):
            for cell in r:
                already.add(cell.strip())
    both = [s for s in held if key(s) in set(key(a) for a in already)]
    if both:
        fail(str(len(both)) + " held-out sentences are already in a report set, first: " + both[0])
    else:
        ok("no held-out sentence is already in one of the app's own report sets")

    # 4b. the third family is held out from everything, including the first held-out file
    third = sentences("data/corpus/heldout2.tsv")
    already_keys = set(key(a) for a in already)
    both3 = [s for s in third if key(s) in train_keys or key(s) in set(key(h) for h in held)
             or key(s) in taught_keys or key(s) in already_keys]
    if both3:
        fail(str(len(both3)) + " third-family sentences are not held out, first: " + both3[0])
    else:
        ok("the third family (" + str(len(third)) + " rows) is held out from training, the other slice, "
           "the taught phrases and the report sets")

    # 4c. the app's own held-out file is held out too. It was not: 23 of its 79 rows were taught sentences, so
    # the accuracy it reports was measured partly on what the app was trained on. The check above only looked at
    # data/corpus/heldout.tsv, which is how it passed (Ahmed's review, 15 December).
    own = sentences("assets/heldout.tsv")
    own_taught = [s for s in own if s in taught]
    own_train = [s for s in own if s in train_set]
    if own_taught or own_train:
        fail(str(len(own_taught)) + " rows of assets/heldout.tsv are taught sentences and "
             + str(len(own_train)) + " are training sentences, first: "
             + (own_taught or own_train)[0])
    else:
        ok("assets/heldout.tsv (" + str(len(own)) + " rows) is held out from the taught phrases and the training corpus")

    # 5. the manifest agrees with the files
    manifest_path = os.path.join(ROOT, "data/corpus/MANIFEST.json")
    manifest = json.load(open(manifest_path, encoding="utf-8"))
    if (manifest["rows"]["train"] != len(train) or manifest["rows"]["heldout"] != len(held)
            or manifest["rows"].get("heldout2", -1) != len(third)):
        fail("the manifest says " + str(manifest["rows"]) + " and the files hold " + str(len(train))
             + " / " + str(len(held)))
    else:
        ok("the manifest's row counts match the files")

    # 6. coverage: every app, more than one way; every section
    apps = [r[1].strip() for r in rows("data/apps-seed.tsv") if len(r) >= 4]
    thin = []
    for name in apps:
        ways = [s for s in train if name in s]
        if len(ways) < 2:
            thin.append(name)
    if thin:
        fail("apps with fewer than two training phrasings: " + ", ".join(thin[:8]))
    else:
        ok("every one of the " + str(len(apps)) + " apps is in training at least twice")

    sections = [r[1].split(",") for r in rows("assets/sections.tsv") if len(r) >= 2 and r[0] != "key"]
    missing = []
    for names in sections:
        if not any(any(n.strip() and n.strip() in s for s in train) for n in names):
            missing.append(names[0].strip())
    if missing:
        fail("sections with no training row: " + ", ".join(missing))
    else:
        ok("every one of the " + str(len(sections)) + " sections is in training")

    # 7. every intent has something to learn from
    counts = {}
    for r in rows("data/corpus/train.tsv"):
        if len(r) >= 3:
            counts[r[1]] = counts.get(r[1], 0) + 1
    weak = sorted(k for k, v in counts.items() if v < 8)
    if weak:
        fail("intents with fewer than 8 training rows: " + ", ".join(weak))
    else:
        ok("every intent has at least 8 training rows (" + str(len(counts)) + " intents)")

    # 8. the trained model's own training grammar, for honesty about its numbers
    gen = os.path.join(ROOT, "model/gen.py")
    if os.path.isfile(gen):
        text = open(gen, encoding="utf-8").read()
        model_shapes = set()
        for m in re.finditer(r"'([^']*\{[^']*)'", text):
            model_shapes.add(shape(m.group(1)))
        shared = sorted(held_shapes & model_shapes)
        print("note: " + str(len(shared)) + " of the " + str(len(held_shapes))
              + " held-out template shapes are also in model/gen.py's training grammar")
        for s in shared[:8]:
            print("        " + s)
        if shared:
            print("      the shipped model's numbers on those shapes are not a comparison: it was trained on them")

    if FAIL:
        print("CORPUS CHECK: FAIL (" + str(len(FAIL)) + ")")
        return 1
    print("CORPUS CHECK: PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
