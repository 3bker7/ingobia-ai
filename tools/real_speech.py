#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Real Egyptian speech, harvested from the web, into a corpus file of its own.

Main's instruction, 21 December: the generated corpus has reached its ceiling (eight seeds, zero wrong), so the rows
have to come from people who are not the generator. This reads YouTube auto-caption transcripts of Egyptian videos and
keeps the fragments that are shaped like a command - a sentence that OPENS with a command verb and is short enough to
be one order - together with the video it came from.

Two rules it holds itself to:

 1. Nothing is invented. A row is a fragment of the transcript, verbatim, with its video URL. The caption text is
    unpunctuated and noisy, so a fragment is cut at the verb and kept to at most seven words.
 2. A row's label comes from its own verb, mechanically, and only when the verb decides the family on its own
    (افتح/شغل → OPEN, كلم/اتصل/رن → CALL, ابعت → SEND, فكرني/نبهني/ذكرني → REMIND, احسب → CALC, سجل/اكتب → NOTE).
    A fragment whose verb does not decide is dropped rather than guessed at.

Usage:
    python3 tools/real_speech.py OUT.tsv TRANSCRIPT.txt [TRANSCRIPT.txt ...]

A transcript file is the JSON that youtubetotranscript.com returns, or a plain text file of the transcript.
"""
import json
import re
import sys

VERBS = [
    ("OPEN", ["افتح", "افتحلي", "شغل", "شغلي", "وريني", "ورينى", "شوف"]),
    ("CALL", ["كلم", "كلملي", "اتصل", "اتصللي", "رن", "رنلي"]),
    ("CANNOT", ["اقفل", "قفل", "طفي", "اطفي", "أطفي"]),
    ("SEARCH", ["دور", "دورلي", "ابحث", "ابحثلي"]),
    # verbs that are not a family of their own but still end an order: «افتح اعمل» is two verbs, not one command
    ("", ["اعمل", "خلي", "سيب", "جرب", "هات", "روح", "تعالى", "تعالي", "اضغط", "دوس"]),
    ("SEND", ["ابعت", "ابعثلي", "بعت", "قوللي"]),
    ("REMIND", ["فكرني", "فكرنى", "نبهني", "نبهنى", "ذكرني", "ذكرنى"]),
    ("CALC", ["احسب", "احسبلي", "كام"]),
    ("NOTE", ["سجل", "سجللي", "اكتب", "اكتبلي"]),
]

MAX_WORDS = 5

# words that make a fragment prose rather than an order: a caption is unpunctuated, so the fragment is cut here too
FILLER = ["زي", "حضراتكم", "شايفين", "يعني", "طبعا", "طبعاً", "ان", "إن", "اي", "أي", "حاجه", "حاجة", "حاجات",
          "اوامر", "أوامر", "صوتيه", "صوتية", "مهمه", "مهمة", "جدا", "جداً", "كده", "كدا", "بقي", "بقى", "دلوقتي",
          "بعد", "قبل", "عشان", "علشان", "بس", "لو", "لما", "ده", "دي", "هو", "هي"]

ARABIC = re.compile(r"[\u0600-\u06FF]")


def transcript_text(path):
    raw = open(path, encoding="utf-8", errors="ignore").read()
    try:
        d = json.loads(raw)
        if isinstance(d, list) and d and isinstance(d[0], dict):
            return d[0].get("text") or "", d[0].get("url") or path
        if isinstance(d, dict):
            return d.get("text") or "", d.get("url") or path
    except Exception:
        pass
    return raw, path


ALL_VERBS = set(w for _, words in VERBS for w in words)


def family(first):
    for intent, words in VERBS:
        for w in words:
            if first == w:
                return intent
    return ""


def harvest(text, url, out):
    # the caption is one long line: cut it into words and look for a command verb, then take up to MAX_WORDS from it
    words = re.sub(r"[^\u0600-\u06FF\s]", " ", text).split()
    i = 0
    while i < len(words):
        intent = family(words[i])
        if not intent:
            i += 1
            continue
        frag = words[i:i + MAX_WORDS]
        # an order stops at a filler word: everything after it is prose, not part of the command
        for k in range(1, len(frag)):
            if frag[k] in FILLER:
                frag = frag[:k]
                break
        # a fragment that runs into another verb is two orders in one breath, not one
        for k in range(1, len(frag)):
            if frag[k] in ALL_VERBS:
                frag = frag[:k]
                break
        if len(frag) >= 2:
            out.append((intent, " ".join(frag), url))
        i += len(frag) if len(frag) else 1


def main(argv):
    if len(argv) < 2:
        print(__doc__)
        return 2
    dest, sources = argv[0], argv[1:]
    rows, seen = [], set()
    for src in sources:
        text, url = transcript_text(src)
        found = []
        harvest(text, url, found)
        for intent, sentence, u in found:
            if sentence in seen:
                continue
            seen.add(sentence)
            rows.append((intent, sentence, u))
    header = ("# Real Egyptian speech, harvested from YouTube auto-caption transcripts. Not generated: every row is a\n"
              "# fragment of what somebody said in the video named on it, cut at a command verb and kept to seven words.\n"
              "# The label is the verb's own family, mechanically; a fragment whose verb does not decide is not here.\n"
              "# Columns: kind \t intent \t sentence \t where it came from\n")
    with open(dest, "w", encoding="utf-8") as f:
        f.write(header)
        for intent, sentence, u in rows:
            f.write("real\t%s\t%s\t%s\n" % (intent, sentence, u))
    print("written: %s (%d rows from %d transcript(s))" % (dest, len(rows), len(sources)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
