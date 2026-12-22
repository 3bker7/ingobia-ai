#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The corpus, the mirror beside the phone, per family.

Main, 22 December: «قيس الكوربس على المحاكي، مش على المِرور… أي فرق بين الاتنين = عيب حقيقي في التطبيق، مش في
القياس.» This reads two files and prints one table:

  * the mirror's answer for every row (`tools/PathHeld.java -rows <file>`, measured at the fixed instant);
  * the phone's answer for every row (`Measure.corpus` on an emulator, one line per row, codes only).

Both sides are judged by the same four buckets, so a difference is a difference in the app and not in the vocabulary:

  right  the app answered with the intent the corpus asks for
  asked  it asked him something instead (a designed answer, counted on its own)
  silent it did nothing at all (on the mirror this is NOTHING; on the phone it is a turn that never acted)
  wrong  it acted on a different meaning - the only column that must never move

A row where the phone's address book or app list decides (the mirror's PHONE column) is counted apart on both sides
and never as a defect: the emulator has no contacts and only the default apps, so on those rows the phone's answer is
about an empty phone, not about the app.

Usage: python3 tools/phone_table.py <mirror-rows.tsv> <corpus-phone.tsv> [<out.md>]
"""
import sys
import io
import os

FAMILIES = [
    ("منبه", "ALARM"),
    ("منبه", "REMIND"),
    ("مواعيد", "CALENDAR"),
    ("مؤقت", "TIMER"),
    ("حساب", "CALC"),
    ("مكالمات", "CALL"),
    ("أسماء", "SEND"),
]

# an answer that is not an action but is still a designed answer to a row outside the domain
ANSWER_FOR_OTHER = {"OTHER", "ASK", "CANNOT", "NOTHING", "STATE", "SAY"}

# what the app decided that is an answer rather than an action: the phone said something back to him
ANSWERS = {"ASK", "CANNOT", "REFUSED", "SAY", "REPEAT"}


def load_mirror(path):
    """The mirror's own answer and the bucket PathHeld itself put the row in.

    The bucket is read, never recomputed: two implementations of the same rule is two truths, and the first time
    they disagree the table and the number stop meaning the same thing.
    """
    rows = {}
    for line in io.open(path, encoding="utf-8"):
        f = line.rstrip("\n").split("\t")
        if len(f) < 5:
            continue
        rows[int(f[0])] = {"kind": f[1], "gold": f[2], "got": f[3], "bucket": f[4],
                           "sentence": f[5] if len(f) > 5 else ""}
    return rows


def load_phone(path):
    rows = {}
    for line in io.open(path, encoding="utf-8"):
        f = line.rstrip("\n").split("\t")
        if len(f) < 7:
            continue
        rows[int(f[0])] = {
            "kind": f[1], "gold": f[2], "decided": f[3], "verdict": f[4],
            "asked": f[5] == "1", "ms": int(f[6]) if f[6].isdigit() else 0,
            "codes": f[7] if len(f) > 7 else "",
        }
    return rows


def mirror_bucket(row):
    return row["bucket"]


def phone_bucket(row, mirror):
    decided, verdict = row["decided"], row["verdict"]
    gold = row["gold"]
    # the address book and the app list decide these rows, on both sides
    if mirror is not None and mirror["bucket"] == "decides":
        return "decides"
    if verdict == "timeout":
        return "silent"
    if verdict == "done":
        if decided == gold:
            return "right"
        if gold == "OTHER" and decided in ANSWER_FOR_OTHER:
            return "right"
        return "wrong"
    if verdict == "asked" or decided in ANSWERS:
        # the app answered: a question, a refusal out loud, or «I cannot». That is a designed answer, never silence.
        if gold == "ASK":
            return "right"
        if gold == "OTHER" and decided in ANSWER_FOR_OTHER:
            return "right"
        return "asked"
    # none: nothing happened at all
    if gold == "OTHER" and decided in ANSWER_FOR_OTHER:
        return "right"
    return "silent"


def family_of(row, mirror_row):
    gold, kind = row["gold"], row["kind"]
    if kind == "section":
        return "أقسام"
    for name, intent in FAMILIES:
        if gold == intent:
            return name
    if gold == "COMPOUND":
        return "مركبة"
    return "باقي العائلات"


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 2
    mirror = load_mirror(sys.argv[1])
    phone = load_phone(sys.argv[2])
    out_path = sys.argv[3] if len(sys.argv) > 3 else ""

    shared = sorted(set(mirror) & set(phone))
    only_mirror = sorted(set(mirror) - set(phone))
    only_phone = sorted(set(phone) - set(mirror))

    lines = []
    def say(s=""):
        lines.append(s)

    say("# الكوربس: المِرور مقابل التليفون")
    say()
    say("الملفان: `%s` (المِرور، `tools/PathHeld -rows`) و`%s` (التليفون، `Measure.corpus` على محاكي أندرويد)."
        % (sys.argv[1], sys.argv[2]))
    say()
    say("- صفوف المِرور: **%d**" % len(mirror))
    say("- صفوف التليفون: **%d**" % len(phone))
    say("- صفوف في الاتنين (الجدول بيتحسب عليهم بس): **%d**" % len(shared))
    mt = {"right": 0, "asked": 0, "silent": 0, "wrong": 0, "decides": 0}
    for i in mirror:
        mt[mirror[i]["bucket"]] += 1
    say("- المِرور بأحواضه اللي هو نفسه طبعها: **%d صح / %d اتسأل / %d سكت / %d غلط / %d التليفون بيحكم**"
        % (mt["right"], mt["asked"], mt["silent"], mt["wrong"], mt["decides"]))
    if only_mirror:
        say("- صفوف في المِرور ولسه ماتقاسوش على التليفون: **%d**" % len(only_mirror))
    corpus = "data/corpus/heldout.tsv"
    if os.path.exists(corpus):
        rows = 0
        compound = 0
        for line in io.open(corpus, encoding="utf-8"):
            f = line.rstrip("\n").split("\t")
            if line.startswith("#") or len(f) < 3:
                continue
            rows += 1
            if f[1].strip() == "COMPOUND":
                compound += 1
        say("- الكوربس كله: **%d صف**، منها **%d مركبة** مش في جدول المِرور أصلًا (`PathHeld` بيتخطاها)"
            % (rows, compound))
    if only_phone:
        say("- صفوف على التليفون مش في المِرور: **%d**" % len(only_phone))
    say()

    # ---- totals over the same rows ----
    mb = {"right": 0, "asked": 0, "silent": 0, "wrong": 0, "decides": 0}
    pb = {"right": 0, "asked": 0, "silent": 0, "wrong": 0, "decides": 0}
    differ = []
    for i in shared:
        m, p = mirror[i], phone[i]
        bm, bp = mirror_bucket(m), phone_bucket(p, m)
        mb[bm] += 1
        pb[bp] += 1
        if bm != bp and "decides" not in (bm, bp):
            differ.append((i, m, p, bm, bp))

    say("## نفس الصفوف: المِرور مقابل التليفون")
    say()
    say("| | قرأ صح | اتسأل | سكت | غلط | التليفون بيحكم |")
    say("|---|---|---|---|---|---|")
    say("| **المِرور** | %d | %d | %d | %d | %d |" % (mb["right"], mb["asked"], mb["silent"], mb["wrong"], mb["decides"]))
    say("| **التليفون** | %d | %d | %d | %d | %d |" % (pb["right"], pb["asked"], pb["silent"], pb["wrong"], pb["decides"]))
    say()
    say("على %d صف: **%d صف الحكم فيه مختلف** بين الاتنين (غير صفوف التليفون بيحكم)." % (len(shared), len(differ)))
    say()

    # ---- per family ----
    say("## بالعيلة")
    say()
    say("| العيلة | صفوف | المِرور صح | المِرور اتسأل | المِرور سكت | المِرور غلط | التليفون صح | التليفون اتسأل | التليفون سكت | التليفون غلط | التليفون بيحكم | مختلف |")
    say("|---|---|---|---|---|---|---|---|---|---|---|---|")
    fam = {}
    for i in shared:
        m, p = mirror[i], phone[i]
        name = family_of(p, m)
        t = fam.setdefault(name, {"n": 0, "mr": 0, "ma": 0, "ms": 0, "mw": 0, "pr": 0, "pa": 0, "ps": 0, "pw": 0,
                                  "dec": 0, "diff": 0})
        bm, bp = mirror_bucket(m), phone_bucket(p, m)
        t["n"] += 1
        if bm == "decides":
            t["dec"] += 1
        else:
            t["m" + {"right": "r", "asked": "a", "silent": "s", "wrong": "w"}[bm]] += 1
        if bp == "decides":
            t["dec"] += 0
        else:
            t["p" + {"right": "r", "asked": "a", "silent": "s", "wrong": "w"}[bp]] += 1
        if bm != bp and "decides" not in (bm, bp):
            t["diff"] += 1
    order = ["منبه", "مواعيد", "مؤقت", "حساب", "مكالمات", "أسماء", "أقسام", "مركبة", "باقي العائلات"]
    for name in order:
        t = fam.get(name)
        if not t:
            continue
        say("| %s | %d | %d | %d | %d | %d | %d | %d | %d | %d | %d | **%d** |"
            % (name, t["n"], t["mr"], t["ma"], t["ms"], t["mw"], t["pr"], t["pa"], t["ps"], t["pw"], t["dec"], t["diff"]))
    say()

    # ---- per intent ----
    say("## بالنية")
    say()
    say("| النية | صفوف | المِرور صح | المِرور اتسأل | المِرور سكت | المِرور غلط | التليفون صح | التليفون اتسأل | التليفون سكت | التليفون غلط | مختلف |")
    say("|---|---|---|---|---|---|---|---|---|---|---|")
    byi = {}
    for i in shared:
        m, p = mirror[i], phone[i]
        t = byi.setdefault(p["gold"], {"n": 0, "mr": 0, "ma": 0, "ms": 0, "mw": 0, "pr": 0, "pa": 0, "ps": 0,
                                       "pw": 0, "diff": 0})
        bm, bp = mirror_bucket(m), phone_bucket(p, m)
        t["n"] += 1
        if bm != "decides":
            t["m" + {"right": "r", "asked": "a", "silent": "s", "wrong": "w"}[bm]] += 1
        if bp != "decides":
            t["p" + {"right": "r", "asked": "a", "silent": "s", "wrong": "w"}[bp]] += 1
        if bm != bp and "decides" not in (bm, bp):
            t["diff"] += 1
    for gold in sorted(byi, key=lambda g: -byi[g]["n"]):
        t = byi[gold]
        say("| %s | %d | %d | %d | %d | %d | %d | %d | %d | %d | **%d** |"
            % (gold, t["n"], t["mr"], t["ma"], t["ms"], t["mw"], t["pr"], t["pa"], t["ps"], t["pw"], t["diff"]))
    say()

    # ---- every row where the two disagree ----
    say("## الصفوف اللي الحكم فيها مختلف (%d)" % len(differ))
    say()
    if differ:
        say("| سطر | نوع | المطلوب | المِرور | التليفون قرر | التليفون حكم | الجملة |")
        say("|---|---|---|---|---|---|---|")
        for i, m, p, bm, bp in differ[:200]:
            say("| %d | %s | %s | %s (%s) | %s (%s) | %s | %s |"
                % (i, m["kind"], m["gold"], m["got"], bm, p["decided"], p["verdict"], bp, m.get("sentence", "")))
        if len(differ) > 200:
            say("| … | | | | | | %d كمان |" % (len(differ) - 200))
    else:
        say("مفيش ولا صف الحكم فيه مختلف.")
    say()

    text = "\n".join(lines) + "\n"
    sys.stdout.write(text)
    if out_path:
        io.open(out_path, "w", encoding="utf-8").write(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
