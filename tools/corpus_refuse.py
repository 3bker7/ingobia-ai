#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Write the refuse expectation into the fifth column of the three sets (main, 31 December).

A row whose sentence asks to switch off something the phone has no switch for is expected to be REFUSED, and the
refusal must name the thing. The words are in data/corpus/refuse-words.tsv, written from reading the rows; this tool
only carries them into the sets, so the scoring holds the app to the same list the app's own table implements.

    python3 tools/corpus_refuse.py            # what would change, nothing written
    python3 tools/corpus_refuse.py --write    # write the fifth column

Only a turn-off verb counts: «شغل الكاميرا» is the camera he wants opened, not a refusal.
"""
import io
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WORDS = os.path.join(ROOT, "data/corpus/refuse-words.tsv")
SETS = ["foreign-eg", "foreign-blind", "natural-eg"]
OFF = ("اطفي", "أطفي", "طفي", "اقفل", "أقفل", "قفل", "قفلي", "اطفيلي")


def words():
    out = []
    for line in io.open(WORDS, encoding="utf-8"):
        if line.startswith("#") or not line.strip():
            continue
        f = line.rstrip("\n").split("\t")
        if len(f) >= 3:
            out.append((f[0].strip(), f[1].strip(), f[2].strip()))
    return out


def norm(s):
    s = s.replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ى", "ي")
    return re.sub(r"[^\w\u0600-\u06FF]+", " ", s).strip().lower()


# «سجل صوت» is not a send: it is a recording, and the voice-message refusal already answers it (Addressed.CANNOT_VOICE)
SEND = ("ابعت", "ابعث", "ارسل", "أرسل", "حول", "شارك", "شاركي", "اكتب", "قول",
        "بعته", "بعتت", "بعت", "بعتله", "بعتلها", "أرسلت", "ارسلت", "حولت")


def refuse_for(sentence, table):
    t = norm(sentence)
    toks = t.split()
    # a send word carries the same rule: an unsupported verb is refused before the name is asked (main, 31 December)
    sends = any(v in toks for v in SEND)
    if not any(v in toks for v in OFF) and not sends:
        return ""
    # «اطفي وضع الالعاب» is a mode, and the phone has a screen for it: the mode word makes it Setting's business
    mode = "وضع" in toks
    for word, name, kind in table:
        w = norm(word)
        if " " in w or re.search(r"[\u0600-\u06FF]", w):
            if " " + w + " " in " " + t + " ":
                if mode and kind == "program":
                    continue
                return name
        elif w in toks:
            if kind == "send" and not sends:
                continue
            if kind != "send" and not any(v in toks for v in OFF):
                continue
            return name
    return ""


def main(argv):
    write = "--write" in argv
    table = words()
    for name in SETS:
        path = os.path.join(ROOT, "data/corpus/%s.tsv" % name)
        lines = io.open(path, encoding="utf-8").read().split("\n")
        out, marked = [], 0
        for line in lines:
            if line.startswith("#") or not line.strip():
                out.append(line)
                continue
            f = line.split("\t")
            if len(f) < 3:
                out.append(line)
                continue
            # the set has four columns today: kind, intent, sentence, expected hour. The fifth is the refuse name.
            while len(f) < 4:
                f.append("")
            r = refuse_for(f[2], table)
            if r:
                marked += 1
            f = f[:4]
            f.append(r)
            out.append("\t".join(f).rstrip("\t") if not r else "\t".join(f))
        print("%-14s %d rows expect a refusal" % (name, marked))
        if write:
            io.open(path, "w", encoding="utf-8").write("\n".join(out))
    if not write:
        print("(nothing written: pass --write)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
