#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The scorer's own tests (main, 31 December): the tool that counts the columns is counted first.

The bug this exists for: the line that prints «not measured» said `continue`, so a row with an expected hour and no
line of the app's to read left the row out of right/asked/wrong as well. 816 came out 627+181=808 instead of
635+181 - eight rows lost - and natural-eg 50 came out 46. A row the hour counter cannot read is still a row.

The second case is the one that would have hidden a real defect: a row that is a wrong action AND has no line must
still be counted wrong, or «not measured» becomes a way to make the gate green.

The third is main's counter split (31 December): «asked» was one number over questions, refusals and spoken answers
alike, so 28 safe replies in 816 read as 28 questions and hid whatever should have run. It is three numbers now, and
the list of safe rows has to be the same count as the number - the first version printed a row that had landed RIGHT,
so the line said 0 and named 1.

    python3 tools/test_foreign_score.py
"""
import os
import re
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from foreign_score import note_by_shape   # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
SCORER = os.path.join(HERE, "foreign_score.py")

# kind, intent, got, said, how, want, heard - the same seven columns ForeignOut prints
CASE_ROWS_LOST = [
    ("set_alarm", "ساعة", "ASK", "هفكرك ٣١/١٢ الساعة ٩:٠٠ م", "DIRECT", "21", ""),
    ("set_alarm", "ساعة", "ASK", "هفكرك ٣١/١٢ الساعة ٩:٠٠ م", "DIRECT", "21", "هفكرك ٣١/١٢ الساعة ٩:٠٠ م"),
    # measured: the app speaks its own line, which is not the sentence echoed back (the mirror echoes when it is silent)
    ("read_time", "وقت", "SAY", "قولي الساعة كام", "DIRECT", "21", "الساعة ٩:٠٠ م"),
    ("call_contact", "اتصال", "CALL", "كلم ماما", "DIRECT", "", ""),
]
# the row is a wrong action and has no line: it must still be wrong, not «not measured»
CASE_UNMEASURED_WRONG = [
    ("call_contact", "اتصال", "OPEN", "افتح كول اوف ديوتي", "DIRECT", "21", ""),
]
# a refusal with the thing named is right; a refusal that does not name it is a safe answer, not a question, and it
# is named in the safe list under the count it belongs to
CASE_SAFE_NOT_ASKED = [
    ("device_control", "لمبة", "SAY", "مفيش مفتاح لللمبة في التليفون", "DIRECT", "",
     "مفيش مفتاح لللمبة في التليفون", "لمبة"),
    ("device_control", "التكييف", "SAY", "مابقدرش أعمل ده", "DIRECT", "", "مابقدرش أعمل ده", "التكييف"),
]


def score(rows):
    fd, path = tempfile.mkstemp(suffix=".out")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            for r in rows:
                f.write("\t".join(r) + "\n")
        out = subprocess.run([sys.executable, SCORER, path], capture_output=True, text=True,
                             encoding="utf-8").stdout
    finally:
        os.unlink(path)
    total = re.search(r"^TOTAL\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)$", out, re.M)
    hits = re.search(r"^  hour_hits: (\d+) of (\d+)", out, re.M)
    unm = re.search(r"^  hour_unmeasured: (\d+) of (\d+)", out, re.M)
    split = re.search(r"^  done: (\d+)\s+\|\s+asked: (\d+)\s+\|\s+safe reply, not a question: (\d+)$", out, re.M)
    sil = re.search(r"^  of those: spoke (\d+)\s+\|\s+silent (\d+) .*?not measured (\d+)", out, re.M)
    return {
        "rows": int(total.group(1)), "right": int(total.group(2)),
        "asked": int(total.group(3)), "wrong": int(total.group(4)),
        "hits": (int(hits.group(1)), int(hits.group(2))) if hits else None,
        "unmeasured": (int(unm.group(1)), int(unm.group(2))) if unm else None,
        "split": tuple(int(x) for x in split.groups()) if split else None,
        # the list under the number must be the number: a row named there is a row counted there
        "safe_listed": len(re.findall(r"^    safe ", out, re.M)),
        "silent": (int(sil.group(1)), int(sil.group(2)), int(sil.group(3))) if sil else None,
        "silent_listed": len(re.findall(r"^    silent ", out, re.M)),
        "text": out,
    }


# THE NOTE CLASS, IN BOTH DIRECTIONS (main, 31 December): the column used to be six sentences written out by hand, so
# «سجل للجزار» - the same sentence shape as «سجل للمحاسبة» - fell out of the column made for it. The shape is the verb
# «سجل» and a target it is for, and these are the four sentences main named that must NOT pass it, next to the two that
# must: a shape that accepts one of the four is too wide and gets narrowed before it is allowed to pass.
NOTE_CASES = [
    ("سجل للمستشفى", True), ("سجل للمحاسبة", True), ("سجل لمركز الشباب", True),
    ("سجل للوحدة الصحية", True), ("سجل للعيادة النفسية", True), ("سجل للدكتور", True),
    ("سجل للجزار", True), ("سجل لمحمد", True),
    ("سجل", False),            # the verb with nothing it is for
    ("سجل بسرعة", False),      # an adverb, not a target
    ("سجل الصوت", False),      # a word for voice
    ("سجل الفاتورة", False),   # no «لـ» at all
    ("سجل لبكرة", False),      # a time, not a place or a person
    ("سجل صوت لبابا", False),  # a voice message to a person, which is not a note
    ("سجلات", False),          # a noun, not the verb
]

# a device row the app cannot carry out, answered with nothing at all (the mirror echoes), next to one that speaks
CASE_SILENT_SAFE = [
    ("device_control", "الواي فاي", "CANNOT", "شغل الواي فاي", "DIRECT", "", "شغل الواي فاي", "الواي فاي"),
    ("device_control", "التكييف", "CANNOT", "شغل التكييف", "DIRECT", "", "مابقدرش أشغل التكييف — ده مش مفتاح", "التكييف"),
]

# a device row the app cannot carry out, answered with nothing at all (the mirror echoes), next to one that speaks
CASE_SILENT_SAFE = [
    ("device_control", "الواي فاي", "CANNOT", "شغل الواي فاي", "DIRECT", "", "شغل الواي فاي", "الواي فاي"),
    ("device_control", "التكييف", "CANNOT", "شغل التكييف", "DIRECT", "", "مابقدرش أشغل التكييف — ده مش مفتاح", "التكييف"),
]

# A QUESTION IS NOT A READING, AND AN ANSWER THAT OFFERS IS AN ANSWER (main, 31 December): «تقصد إيه بـ«التحديث»؟» is
# the app asking, and it was counted inside «right»; «مش بعرف أزوّد إضاءة الشاشة من هنا. أفتحلك إعدادات الشاشة؟» is an
# answer with an offer, and counting it as a question would throw away a refusal that named the thing.
CASE_QUESTION_LINES = [
    ("device_control", "OTHER", "SAY", "شغل التحديث", "DIRECT", "", "تقصد إيه بـ«التحديث»؟", ""),
    ("device_control", "OTHER", "SAY", "زود الاضاءة", "DIRECT", "",
     "مش بعرف أزوّد إضاءة الشاشة من هنا. أفتحلك إعدادات الشاشة؟", ""),
]

CASES = [
    ("a question line is asked, an answer that offers is right", CASE_QUESTION_LINES,
     {"rows": 2, "right": 1, "asked": 1, "wrong": 0, "split": (1, 0, 1), "safe_listed": 1,
      "silent": (1, 0, 0), "silent_listed": 0}),
    ("a row with an expected hour and no line stays in the columns", CASE_ROWS_LOST,
     {"rows": 4, "right": 2, "asked": 2, "wrong": 0, "hits": (1, 1), "unmeasured": (2, 3),
      "split": (2, 2, 0), "safe_listed": 0, "silent": (0, 0, 0), "silent_listed": 0}),
    ("a wrong action with no line is still counted wrong", CASE_UNMEASURED_WRONG,
     {"rows": 1, "right": 0, "asked": 0, "wrong": 1, "hits": None, "unmeasured": (1, 1),
      "split": (0, 0, 0), "safe_listed": 0, "silent": (0, 0, 0), "silent_listed": 0}),
    ("a safe reply is not a question, and the list is the count", CASE_SAFE_NOT_ASKED,
     {"rows": 2, "right": 1, "asked": 1, "wrong": 0, "split": (1, 0, 1), "safe_listed": 1,
      "silent": (0, 1, 0), "silent_listed": 1}),
    # SILENCE IS ITS OWN RESULT (main, 31 December): a safe reply the app never said out loud is not an answer, and the
    # counter has to name it, or the silence cannot move and nobody is looking at it. The mirror echoes the sentence
    # when the app is silent, so a row whose line is the sentence itself is a silent one.
    ("a safe reply with no line is counted silent, and named", CASE_SILENT_SAFE,
     {"rows": 2, "right": 1, "asked": 1, "wrong": 0, "split": (1, 0, 1), "safe_listed": 1,
      "silent": (0, 1, 0), "silent_listed": 1}),
]


def main():
    bad = 0
    for said, want in NOTE_CASES:
        got = note_by_shape(said)
        if got != want:
            bad += 1
            print("FAIL note_by_shape «%s» = %s, wanted %s" % (said, got, want))
    for name, rows, want in CASES:
        got = score(rows)
        for k, v in want.items():
            if got[k] != v:
                bad += 1
                print("FAIL %s: %s = %s, wanted %s" % (name, k, got[k], v))
                print(got["text"])
                break
    print("test_foreign_score: %d of %d columns, %d of %d note shapes"
          % (len(CASES) - bad, len(CASES), len(NOTE_CASES) - bad, len(NOTE_CASES)))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
