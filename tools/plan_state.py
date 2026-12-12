#!/usr/bin/env python3
"""PLAN.md's guard and its generator.

Two jobs, both about the same rule: the plan is not a habit, it is part of the build.

  --check BASE HEAD   fail when a push changes code and does not change PLAN.md, and say which rows are open.
  --derive            close the rows the commits close. A commit closes a row only when its message carries
                      `Plan-Row: <n>` and `Plan-Test: <path>`, and only when that path exists in the repo at
                      HEAD. A pushed commit alone closes nothing: the proof has to be a real file, so nothing
                      can be marked done just by being pushed. `Plan-Reopen: <n>` in a later commit takes a
                      row back to شغال, for a row that was closed while its own text said the proof was
                      still missing.
"""
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PLAN = os.path.join(ROOT, "PLAN.md")

# what counts as code: a push that touches one of these and not PLAN.md is refused
SOURCE = re.compile(r"^(src/|test/|res/|assets/|data/|tools/|build\.sh$|AndroidManifest\.xml$|\.github/)")
PLAN_FILE = "PLAN.md"
STATES = ("خلص", "شغال", "الجاي", "بعدين")
DONE = "خلص"

ROW = re.compile(r"^###\s*([0-9]+)\)\s*(.*)$")
ARABIC_DIGITS = str.maketrans("٠١٢٣٤٥٦٧٨٩", "0123456789")


def latin(s):
    """The file is written in his numerals (١, ٢, ٣); the tool speaks in 1, 2, 3."""
    return s.translate(ARABIC_DIGITS)
STATE = re.compile(r"^\*\*الحالة:\*\*\s*(\S+)\s*$")
REPORT = re.compile(r"^\*\*التقرير:\*\*")


def git(*args):
    out = subprocess.run(["git", "-C", ROOT] + list(args), capture_output=True, text=True)
    return out.stdout


def parse(text):
    """Every row: its number, its title, where its body starts and ends, and its state."""
    lines = text.splitlines(True)
    found = []
    for i, line in enumerate(lines):
        m = ROW.match(latin(line.rstrip("\n")))
        if not m:
            continue
        start = i
        end = len(lines)
        for j in range(i + 1, len(lines)):
            if ROW.match(latin(lines[j].rstrip("\n"))) or lines[j].startswith("## "):
                end = j
                break
        num = int(m.group(1))
        state = ""
        for k in range(start, end):
            sm = STATE.match(lines[k].rstrip("\n"))
            if sm:
                state = sm.group(1)
        found.append({"num": num, "title": m.group(2).strip(), "start": start, "end": end, "state": state})
    return lines, found


def open_rows(rows):
    return [r for r in rows if r["state"] != DONE]


def check(base, head):
    if not base or set(base) == {"0"}:
        print("a new branch: nothing to compare, nothing to refuse")
        return 0
    changed = [c for c in git("diff", "--name-only", base, head).splitlines() if c.strip()]
    if not changed:
        print("no files changed")
        return 0
    src = [c for c in changed if SOURCE.match(c)]
    if not src:
        print("only docs changed: no plan row is owed")
        return 0
    if PLAN_FILE in changed:
        print("code changed and PLAN.md changed in the same push: " + str(len(src)) + " code file(s)")
        return 0
    text = open(PLAN, encoding="utf-8").read()
    _, rows = parse(text)
    print("PLAN.md did not change in this push, and these code files did:")
    for c in src[:20]:
        print("  " + c)
    if len(src) > 20:
        print("  ... and " + str(len(src) - 20) + " more")
    print("")
    print("Update the row this work belongs to in PLAN.md in the same push: its الحالة, its النتيجة")
    print("(what it produced, the test that proves it, what is still unverified), and its التقرير.")
    print("A commit can also close a row by carrying `Plan-Row: <n>` and `Plan-Test: <path>`, and a later")
    print("commit takes one back with `Plan-Reopen: <n>` when its proof turns out to be missing.")
    print("")
    print("Rows still open:")
    for r in open_rows(rows):
        print("  " + str(r["num"]) + ") " + r["title"] + "  [" + (r["state"] or "بلا حالة") + "]")
    return 1


def derive():
    text = open(PLAN, encoding="utf-8").read()
    lines, rows = parse(text)
    by_num = {r["num"]: r for r in rows}
    log = git("log", "--format=%h%x1f%B%x1e")
    entries = []
    for entry in log.split("\x1e"):
        if "\x1f" not in entry:
            continue
        sha, msg = entry.split("\x1f", 1)
        entries.append((sha.strip(), msg))
    entries.reverse()          # oldest first, so the newest instruction for a row is the one that stands
    # the last instruction a row received wins: a close is a commit with a proof that exists, and a reopen is
    # `Plan-Reopen: <n>`, for a row that was closed while its own text said the proof was still missing
    last = {}
    for sha, msg in entries:
        for n in [int(x) for x in re.findall(r"^Plan-Reopen:\s*([0-9]+)\s*$", msg, re.M)]:
            if n in by_num:
                last[n] = ("reopen", sha, None)
        nums = [int(n) for n in re.findall(r"^Plan-Row:\s*([0-9]+)\s*$", msg, re.M)]
        proofs = [p for p in re.findall(r"^Plan-Test:\s*(\S+)\s*$", msg, re.M)
                  if os.path.exists(os.path.join(ROOT, p))]
        if not nums or not proofs:
            continue
        for n in nums:
            if n in by_num:
                last[n] = ("close", sha, proofs[0])
    if not last:
        print("no commit carries a plan row with a proof that exists: nothing to derive")
        return 0
    for n in sorted(last, key=lambda n: by_num[n]["start"], reverse=True):
        how, sha, proof = last[n]
        r = by_num[n]
        was = r["state"]
        want = DONE if how == "close" else "شغال"
        for k in range(r["start"], r["end"]):
            if STATE.match(lines[k].rstrip("\n")):
                lines[k] = "**الحالة:** " + want + "\n"
            if REPORT.match(lines[k]) and how == "close":
                body = lines[k].rstrip("\n")
                if sha not in body:
                    lines[k] = body + " · كوميت `" + sha + "` (الدليل: `" + proof + "`)" + "\n"
        print("row " + str(n) + ": " + (was or "بلا حالة") + " -> " + want +
              (" (" + sha + ", " + proof + ")" if how == "close" else " (اتفتح تاني في " + sha + ")"))
    new = "".join(lines)
    if new != text:
        open(PLAN, "w", encoding="utf-8").write(new)
        print("PLAN.md rewritten")
    return 0


def main(argv):
    if len(argv) >= 2 and argv[1] == "--check":
        return check(argv[2] if len(argv) > 2 else "", argv[3] if len(argv) > 3 else "HEAD")
    if len(argv) >= 2 and argv[1] == "--derive":
        return derive()
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
