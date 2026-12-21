#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""A set of Egyptian commands written by someone else, for measuring without tuning.

The generated corpus and every held-out seed come from the same generator, so a number on them says the app agrees
with itself. Main's instruction (21 December) was to find sentences that come from outside it. The open speech corpora
were read first and measured almost empty of commands (1,500 rows of MASC-Arabic, licence CC-BY-4.0: 10 rows held any
command verb, 2 fragments survived the filter, none of them a command to a phone - tools/hf_speech.py). This is the
other open source found: an Egyptian voice-command set published with function labels.

    Kandil7/egyptian-voice-commands - licence MIT, 817 rows across train/eval/test

Two things it is not, and both matter when reading the number it produces: it is WRITTEN, not transcribed from anyone
speaking, and its sentences are short and clean, which the corpus is not. So it measures the reading against a foreign
author's phrasings, not against a stranger's voice.

Nothing here tunes anything. The rows are copied verbatim, in the dataset's own order, with the dataset's own function
name kept as the kind; the intent is the app's family that function means, and a function the app has no family for
(time, device switches, emergency, contacts, missed calls) is OTHER, which the app must answer rather than act on.

Usage:
    python3 tools/foreign_set.py IN.jsonl [IN.jsonl ...] > data/corpus/foreign-eg.tsv
"""
import json
import sys

# the dataset's function -> the app's intent. A function with no family of its own is OTHER: the app has to answer it,
# and refusing out loud or asking is the right answer, not a wrong action.
FAMILY = {
    "open_app": "OPEN",
    "call_contact": "CALL",
    "send_whatsapp": "SEND",
    "send_voice_message": "SEND",
    "set_alarm": "REMIND",
    "read_time": "OTHER",
    "device_control": "OTHER",
    "emergency": "OTHER",
    "read_contacts": "OTHER",
    "read_missed_calls": "OTHER",
}

HEADER = """# Egyptian commands written by someone else: Kandil7/egyptian-voice-commands, licence MIT.
# Copied verbatim and in the dataset's own order. The dataset's function name is the kind; the intent is the app's
# family that function means, and a function the app has no family for is OTHER (answer it, do not act on it).
# Written, not transcribed from speech: this measures the reading of a stranger's phrasings, not of a stranger's voice.
# Columns: kind \t intent \t sentence
"""


def main(argv):
    out = [HEADER.rstrip("\n")]
    skipped = 0
    for path in argv:
        for line in open(path, encoding="utf-8"):
            line = line.strip()
            if not line:
                continue
            d = json.loads(line)
            msgs = d.get("messages") or []
            said = next((m.get("content") for m in msgs if m.get("role") == "user"), None)
            reply = next((m.get("content") for m in msgs if m.get("role") == "assistant"), "")
            if not said:
                skipped += 1
                continue
            try:
                fn = json.loads(reply).get("function") or ""
            except Exception:
                fn = ""
            if fn not in FAMILY:
                skipped += 1
                continue
            out.append("%s\t%s\t%s" % (fn, FAMILY[fn], " ".join(said.split())))
    sys.stdout.write("\n".join(out) + "\n")
    sys.stderr.write("rows written: %d, skipped: %d\n" % (len(out) - 1, skipped))


if __name__ == "__main__":
    main(sys.argv[1:])
