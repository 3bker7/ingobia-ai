#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Who decided this?

Every line in the sources and in the decision log that attributes a decision to the owner has to say which of the
three it is, and two of the three need nothing more:

  BUILD DECISION      - the build's own decision, made here, with its reason written next to it
  MAIN INSTRUCTION    - the instruction came from main (the agent that speaks for the owner), not from the owner
  OWNER MESSAGE <id>  - the owner said it, and the message it came from is named

A line that says "the owner's decision" with no message id is a false attribution, and a false attribution shipped
twice: an "OWNER DECISION, 21 December" in Clock.java that he never said (fixed in 8.26), and "the owner's ruling
through the release gate" in decision-1077 and DidYouMean.java, which was main's instruction and not his (found by
main, 21 December). This check is the thing that stops the third one.

Run: python3 tools/claim_check.py [--list]
  --list prints every attribution found, with its verdict, and exits 0.
"""
import glob
import json
import os
import re
import sys

# the phrases that claim the owner decided something. Word identity, never a substring of a longer word.
CLAIMS = [
    "owner's decision", "owner decision", "owner's rule", "owner's own rule", "owner's ruling",
    "قرار أحمد", "أحمد قال", "قرار صاحب المشروع", "قرار المالك", "كلام أحمد",
]

LABELS = ["BUILD DECISION", "MAIN INSTRUCTION", "OWNER MESSAGE"]

# a real message id: the WhatsApp wamid, an agent message id, a phone message id, or a bare message number of six
# digits or more written next to the word "message"/"رسالة"
MESSAGE_ID = re.compile(r"(wamid[\w.:-]*|agentmsg-[A-Za-z0-9]+|msg-[A-Za-z0-9-]+|ph-?msg-[A-Za-z0-9-]+|"
                        r"(?:message|رسالة)\s*(?:no\.?|number|رقم)?\s*#?\s*\d{4,})", re.I)


def claims(line):
    low = line.lower()
    return [c for c in CLAIMS if c.lower() in low]


def verdict(text):
    """The label this text carries, or "" when it carries none."""
    for label in LABELS:
        if label.lower() in text.lower():
            return label
    return ""


def check_file(path, out):
    bad = 0
    with open(path, encoding="utf-8") as f:
        for n, line in enumerate(f, 1):
            found = claims(line)
            if not found:
                continue
            label = verdict(line)
            ok = bool(label)
            if label == "OWNER MESSAGE" and not MESSAGE_ID.search(line):
                ok = False
            out.append((path, n, found[0], label or "-", ok, line.strip()[:120]))
            if not ok:
                bad += 1
    return bad


def check_log(path, out):
    bad = 0
    if not os.path.exists(path):
        return bad
    with open(path, encoding="utf-8") as f:
        for n, line in enumerate(f, 1):
            line = line.strip()
            if not line:
                continue
            try:
                row = json.loads(line)
            except Exception:
                continue
            text = " ".join(str(row.get(k, "")) for k in ("note", "reason", "outcome"))
            found = claims(text)
            if not found:
                continue
            label = verdict(text)
            ok = bool(label)
            if label == "OWNER MESSAGE" and not MESSAGE_ID.search(text):
                ok = False
            out.append((path, n, found[0], label or "-", ok, text[:120]))
            if not ok:
                bad += 1
    return bad


def main(argv):
    out = []
    bad = 0
    for path in sorted(glob.glob("src/**/*.java", recursive=True)):
        bad += check_file(path, out)
    bad += check_log("kb/decisions.jsonl", out)
    listing = "--list" in argv
    for path, n, claim, label, ok, text in out:
        print(("ok   " if ok else "FAIL ") + "%s:%d [%s] label=%s :: %s" % (path, n, claim, label, text))
    print("CLAIM CHECK: %d attribution(s), %d without a label or a message id" % (len(out), bad))
    if listing:
        return 0
    if bad:
        print("FAIL a decision is attributed to the owner with no message id, or with no label at all.")
        print("     Write BUILD DECISION, MAIN INSTRUCTION, or OWNER MESSAGE plus the message id.")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
