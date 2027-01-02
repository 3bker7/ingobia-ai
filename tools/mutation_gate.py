#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The mutation gate: one command, a tree, a kill percentage.

    python3 tools/mutation_gate.py --tree /path/to/ingobia-ai
    python3 tools/mutation_gate.py --tree . --only 3          # smoke run, first three mutations
    python3 tools/mutation_gate.py --tree . --list            # print the catalogue and stop

What it does, in this order:

 1. builds the tree the way test/run.sh does (PURE + test/stub + test/ShippedPath + every suite test
    + the BuildToken placeholder), into a scratch directory, and refuses to go on if it does not compile;
 2. compiles tools/ForeignOut against those classes;
 3. runs the three corpora to a baseline and runs the NLU battery, and refuses to go on if the battery
    is not green on the untouched tree - a red battery would "kill" every mutation and the number would
    be a lie;
 4. for each mutation: substitutes one string in one source file, compiles that file alone on top of the
    baseline classes, runs the three corpora and the battery, and calls it KILLED when any corpus output
    changes or any battery test fails, SURVIVED when nothing moves, TIMEOUT when a run hangs;
 5. restores every file it touched, always - including when it is interrupted - and prints the table and
    the percentage.

No javac needed: a box with only a JRE still has the compiler module, so the compile step goes through
the JDK's own compiler API (Compiler.java, written to the scratch directory at start).

The catalogue lives in MUTATIONS below, and extra ones can be added from a file with
--catalogue extra.py, which must define MUTATIONS = [(name, relative_path, old_text, new_text), ...].

The number this prints is the only number that may be quoted: it comes from an actual run.
"""
import argparse
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import time

CORPORA = ["foreign-eg", "foreign-blind", "natural-eg"]

# Every test that has to stay green on the untouched tree, and that a mutation has to break to count as
# killed. All of them exercise the understanding pipeline the corpora measure.
# AppWordTest joined on 1 January, by measurement: with the battery as it was, M14 («كل نص ساعة» becoming
# hourly) and M15 («كل ربع ساعة» becoming half) scored SURVIVED - 0 of 2 killed - while AppWordTest held both
# rules and failed on both injected versions (243 of 244 each). A battery that leaves out the test holding the
# rule counts a defect the suite catches as one nobody catches.
BATTERY = ["DayPartTest", "AlarmPartTest", "WhenEventTest", "RelativeTimeTest", "AskQuestionTest",
           "VolumeTest", "CapabilityTest", "SendGateTest", "AffixTest", "AddressedTest",
           "RemindAskTest", "ClockQTest", "AskWhenTest", "AppWordTest", "PartsTest", "CoverFoldTest", "NumbersTest",
           # ReasonFormTest joined on 2 January, by measurement: with the battery as it was, M10 («the trailing letter
           # is kept» in ReasonHour.bare) scored SURVIVED while the test holding it - written the same night, and
           # green on the current tree - sat in run.sh and not here. A test outside the battery is a test the gate
           # cannot see: the full run printed 95.5% with M10 surviving twice in a row.
           "ReasonFormTest", "ZeroLengthTest", "HourQuestionDigitsTest", "PassedTodayBothPathsTest", "BareWeekdayTest", "HourlyRepeatTest", "DayOfMonthQuestionTest", "MonthAwayLineTest", "RepeatNoHourTest", "ReminderSubjectTest", "PrayerBothPathsTest", "TimerNameTest", "TimeWordSpellingTest", "MessageBodyTest"]

# THE TREE COMES OUT THE WAY IT WENT IN. Until 1 January that was not true: a run cut off by SIGTERM - which is
# what `timeout` sends - died without restoring, and left Volume.java holding an injected mutation (the question
# guard read `if (false) return "";`). The next run then measured a tree that was already lying, and a person
# reading the diff would have seen a defect the gate invented. Every write to the tree goes through touch(), and
# a signal puts everything back before the process ends.
TOUCHED = {}

# A SIGNAL CAN BE CAUGHT. SIGKILL CANNOT (main, 2 January): on 2 January a full run was cut off by the time box,
# which kills with SIGKILL, and the handler below never ran - the tree was left holding a mutated Clock.java, and
# only the hash guard stopped a number being printed off it. So the original text is written to a journal on disk
# BEFORE the file is touched, and the next run puts it back before it reads anything. The restore is never left to
# a person noticing.
JOURNAL_NAME = "ingobia-mutation-journal.json"


def journal_path(tree):
    return os.path.join(tree, JOURNAL_NAME)


def journal_write(tree):
    """Record every original this run is holding, on disk, so a SIGKILL cannot lose it."""
    try:
        with open(journal_path(tree), "w", encoding="utf-8") as f:
            json.dump(TOUCHED, f)
    except OSError:
        pass


def journal_clear(tree):
    try:
        os.remove(journal_path(tree))
    except OSError:
        pass


def recover(tree):
    """Put back whatever a killed run left mutated. Returns the paths it restored."""
    path = journal_path(tree)
    if not os.path.exists(path):
        return []
    try:
        with open(path, encoding="utf-8") as f:
            saved = json.load(f)
    except (OSError, ValueError):
        print("RECOVER: a journal is here but cannot be read (%s); nothing was restored" % path)
        return []
    done = []
    for name, text in saved.items():
        try:
            with open(name, "w", encoding="utf-8") as f:
                f.write(text)
            done.append(name)
        except OSError:
            pass
    journal_clear(tree)
    for name in done:
        print("RECOVERED: %s put back the way the run before found it" % name)
    return done


def touch(path, text):
    """Write the tree, remembering what the file said first."""
    if path not in TOUCHED:
        with open(path, encoding="utf-8") as f:
            TOUCHED[path] = f.read()
        journal_write(TREE[0] if TREE else os.path.dirname(os.path.dirname(os.path.dirname(path))))
    with open(path, "w", encoding="utf-8") as f:
        f.write(text)


def restore_all():
    """Put every file this run changed back the way it found it."""
    for path, text in list(TOUCHED.items()):
        try:
            with open(path, "w", encoding="utf-8") as f:
                f.write(text)
        except OSError:
            pass
        TOUCHED.pop(path, None)
    if TREE:
        journal_clear(TREE[0])


# the tree this run is measuring, so touch() knows where the journal goes
TREE = []


def interrupted(signum, frame):
    """A signal is not an excuse to leave a mutated tree behind."""
    n = len(TOUCHED)
    restore_all()
    print("\nINTERRUPTED (signal %d): %d file(s) put back the way they were" % (signum, n))
    sys.exit(128 + signum)


def git(tree, *args):
    try:
        p = subprocess.run(["git", "-C", tree] + list(args), capture_output=True, text=True, timeout=60)
    except (OSError, subprocess.TimeoutExpired):
        return ""
    return p.stdout.strip() if p.returncode == 0 else ""

COMPILER = r"""
import javax.tools.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class Compiler {
    public static void main(String[] a) throws Exception {
        List<String> files = new ArrayList<>();
        for (String line : java.nio.file.Files.readAllLines(new File(a[0]).toPath(), StandardCharsets.UTF_8)) {
            line = line.trim();
            if (!line.isEmpty()) files.add(line);
        }
        File out = new File(a[1]);
        out.mkdirs();
        JavaCompiler c = ToolProvider.getSystemJavaCompiler();
        if (c == null) { System.out.println("NO COMPILER"); System.exit(2); }
        DiagnosticCollector<JavaFileObject> dc = new DiagnosticCollector<>();
        StandardJavaFileManager fm = c.getStandardFileManager(dc, null, StandardCharsets.UTF_8);
        List<String> opts = new ArrayList<>(Arrays.asList("-encoding", "UTF-8", "-nowarn", "-d", out.getPath()));
        if (a.length > 2) { opts.add("-classpath"); opts.add(a[2]); }
        boolean ok = c.getTask(null, fm, dc, opts, null, fm.getJavaFileObjectsFromStrings(files)).call();
        if (!ok) for (Diagnostic<? extends JavaFileObject> d : dc.getDiagnostics())
            System.out.println("ERR " + d);
        System.out.println(ok ? "COMPILE OK files=" + files.size() : "COMPILE FAIL files=" + files.size());
        System.exit(ok ? 0 : 1);
    }
}
"""

# The catalogue. Each line is one defect a person could make: a guard removed, a comparison flipped, a
# default changed, a refusal moved after the work it refuses.
MUTATIONS = [
    ("M01 reminder: the «بدري» refusal removed", "src/ai/ingobia/voice/Clock.java",
     'if (rnBadri.contains("بدري") || rnBadri.contains("بدرى")) return new Timer(0, 0, "", "بدري يعني الساعة كام؟");',
     'if (false) return new Timer(0, 0, "", "بدري يعني الساعة كام؟");'),
    # rewritten 1 January: the old text compared «متأخر» with the hamza against a normalised sentence, so the arm
    # could never fire and removing it changed nothing. The arm is live now and this removes it.
    ("M02 alarm: «متأخر» no longer asks", "src/ai/ingobia/voice/Clock.java",
     'if (n.contains("متاخر")) {\n            return new Alarm(0, "متأخر يعني الساعة كام؟");',
     'if (false) {\n            return new Alarm(0, "متأخر يعني الساعة كام؟");'),
    # rewritten 1 January: the line this replaced is no longer in the file, so the entry was SKIPPED and measuring
    # nothing. This is the same rule against the code as it is: a day to come with no hour is offered at eight.
    ("M03 reminder: the day-offset offer never fires", "src/ai/ingobia/voice/Clock.java",
     'String offR = dayOffsetWords(said);\n        if (offR.length() > 0) {',
     'String offR = dayOffsetWords(said);\n        if (offR.length() < 0) {'),
    # rewritten 1 January: `ms <= 0` turned into `ms < 0` is a change nothing can see - duration() answers -1 for
    # "no duration" and never 0 - so the entry measured nothing. This removes the guard, which is the defect a person
    # would feel: a timer with no length armed at the moment he is standing in.
    ("M04 timer: the length guard removed", "src/ai/ingobia/voice/Clock.java",
     'if (ms <= 0) return new Timer(0, 0, "", "قوللي المدة — مثلاً «مؤقت ١٠ دقايق»");',
     'if (false) return new Timer(0, 0, "", "قوللي المدة — مثلاً «مؤقت ١٠ دقايق»");'),
    ("M05 volume: ring words stop being a sound", "src/ai/ingobia/voice/Volume.java",
     'if (!has(w, THING) && !has(w, RING)) return "";',
     'if (!has(w, THING)) return "";'),
    ("M06 volume: the question guard removed", "src/ai/ingobia/voice/Volume.java",
     'if (has(w, ASK)) return "";',
     'if (false) return "";'),
    ("M07 volume: up needs both verbs", "src/ai/ingobia/voice/Volume.java",
     'if (upVerb && !downVerb) return Utilities.VOLUME_UP;',
     'if (upVerb && downVerb) return Utilities.VOLUME_UP;'),
    ("M08 volume: the ring test flipped to or", "src/ai/ingobia/voice/Volume.java",
     'return has(w, RING) && !has(w, THING);',
     'return has(w, RING) || !has(w, THING);'),
    # rewritten 1 January: the empty sentence's guard is a branch nothing in the app reaches, so turning it to noon
    # measured nothing. The rule a person meets is the fallthrough - a reason the table does not know gets eight.
    ("M09 reason hour: a reason not in the table gets noon", "src/ai/ingobia/voice/ReasonHour.java",
     '            }\n        }\n        return DEFAULT;\n    }',
     '            }\n        }\n        return 12;\n    }'),
    ("M10 reason hour: the trailing letter is kept", "src/ai/ingobia/voice/ReasonHour.java",
     'if (s.length() > 2 && (s.endsWith("ه") || s.endsWith("ة"))) s = s.substring(0, s.length() - 1);',
     'if (false) s = s.substring(0, s.length() - 1);'),
    # THE ZERO-LENGTH RULE HAD NO ENTRY (2 January): the defect was found by a probe and fixed with a test, and the
    # catalogue could not have caught a re-break of it because nothing here touched Length. Both halves of the fix get
    # an entry, because either one alone puts the defect back: the count refusing a zero, and the length treating a
    # zero as no length at all.
    ("M23 length: a zero count refused again", "src/ai/ingobia/voice/Length.java",
     'if (f >= 0 && f <= 400) return f;',
     'if (f > 0 && f <= 400) return f;'),
    ("M24 length: a stated zero treated as no length", "src/ai/ingobia/voice/Length.java",
     'if (n == 0) return 0;',
     'if (n == 0) continue;'),
    ("M11 reason hour: «عال» no longer stripped", "src/ai/ingobia/voice/ReasonHour.java",
     'String[] fronts = {"لل", "بال", "كال", "فال", "عال", "ال", "ل", "ب"};',
     'String[] fronts = {"لل", "بال", "كال", "فال", "ال", "ل", "ب"};'),
    ("M12 when: «بكرة» shifts two days", "src/ai/ingobia/voice/When.java",
     'else if (s.contains(" بكره ") || s.contains(" بكرة ") || s.contains(" غدا ")) { dayShift = 1; daySaid = true; }',
     'else if (s.contains(" بكره ") || s.contains(" بكرة ") || s.contains(" غدا ")) { dayShift = 2; daySaid = true; }'),
    ("M13 when: «بعد بكرة» shifts one day", "src/ai/ingobia/voice/When.java",
     'dayShift = 2; daySaid = true; }',
     'dayShift = 1; daySaid = true; }'),
    ("M14 every: half an hour becomes hourly", "src/ai/ingobia/voice/Every.java",
     'return "N:30";',
     'return "N:60";'),
    ("M15 every: a quarter hour becomes half", "src/ai/ingobia/voice/Every.java",
     'return "N:15";',
     'return "N:30";'),
    ("M16 capability: a volume id runs as mute", "src/ai/ingobia/voice/Capability.java",
     'if (Utilities.VOLUME_UP.equals(v) || Utilities.VOLUME_DOWN.equals(v)) return VOLUME;',
     'if (Utilities.VOLUME_UP.equals(v) || Utilities.VOLUME_DOWN.equals(v)) return MUTE;'),
    ("M17 capability: the camera id unclassified", "src/ai/ingobia/voice/Capability.java",
     'if (Utilities.CAMERA.equals(v)) return CAMERA;',
     'if (Utilities.CAMERA.equals(v)) return NONE;'),
    ("M18 send gate: empty text sends anyway", "src/ai/ingobia/voice/SendGate.java",
     'if (text == null || text.trim().length() == 0) return OPEN_CHAT;',
     'if (text == null || text.trim().length() == 0) return CONFIRM;'),
    ("M19 send gate: the no-whatsapp guard removed", "src/ai/ingobia/voice/SendGate.java",
     'if (!whatsappInstalled) return NOTHING;',
     'if (false) return NOTHING;'),
    ("M20 name slot: harakat no longer dropped", "src/ai/ingobia/voice/NameSlot.java",
     'if (ch >= 0x064B && ch <= 0x0652) continue;',
     'if (false) continue;'),
    # rewritten 1 January: westernDigits is a branch the sentence never reaches, because the fold has already written
    # ٠ as 0 before Numbers sees the text. The zero is folded in ArabicText, and this is the line that does it.
    ("M21 numbers: the Arabic-Indic zero not folded", "src/ai/ingobia/voice/ArabicText.java",
     "case '٠': return '0';", "case '٠': return '٠';"),
    ("M22 numbers: the «و» prefix boundary", "src/ai/ingobia/voice/Numbers.java",
     "if (t.length() > 2 && t.charAt(0) == 'و' && word(t.substring(1)) > 0) t = t.substring(1);",
     "if (t.length() > 2 && t.charAt(0) == 'و' && word(t.substring(1)) >= 0) t = t.substring(1);"),
]


def sh(cmd, timeout=300, cwd=None):
    return subprocess.run(cmd, capture_output=True, text=True, timeout=timeout, cwd=cwd)


def compile_files(files, outdir, cp, work):
    lst = os.path.join(work, "compile-list.txt")
    with open(lst, "w", encoding="utf-8") as f:
        f.write("\n".join(files) + "\n")
    cmd = ["java", os.path.join(work, "Compiler.java"), lst, outdir]
    if cp:
        cmd.append(cp)
    return sh(cmd)


def tree_files(tree):
    """The same list test/run.sh builds: the pure files, the stubs, the mirror, every suite test."""
    run_sh = open(os.path.join(tree, "test/run.sh"), encoding="utf-8").read()
    m = re.search(r'^PURE="(.*)"$', run_sh, re.M)
    pure = m.group(1).split() if m else []
    files = [os.path.join(tree, p) for p in pure]
    for root, _, names in os.walk(os.path.join(tree, "test/stub")):
        for n in names:
            if n.endswith(".java"):
                files.append(os.path.join(root, n))
    files.append(os.path.join(tree, "test/ShippedPath.java"))
    for n in sorted(os.listdir(os.path.join(tree, "test"))):
        if not n.endswith(".java"):
            continue
        body = open(os.path.join(tree, "test", n), encoding="utf-8", errors="replace").read()
        if not body.startswith("// not a suite test: "):
            files.append(os.path.join(tree, "test", n))
    token = os.path.join(tree, "build/gen/ai/ingobia/voice/BuildToken.java")
    if not os.path.exists(token):
        os.makedirs(os.path.dirname(token), exist_ok=True)
        with open(token, "w", encoding="utf-8") as f:
            f.write('package ai.ingobia.voice;\npublic final class BuildToken {\n'
                    '    private BuildToken() { }\n    public static final String VALUE = "unset";\n}\n')
    files.append(token)
    return sorted(set(files))


def main(argv=None):
    ap = argparse.ArgumentParser(description="mutation gate for the understanding pipeline")
    ap.add_argument("--tree", default=".", help="the tree to mutate (default: the current directory)")
    ap.add_argument("--only", type=int, default=0, help="run only the first N mutations (smoke run)")
    ap.add_argument("--list", action="store_true", help="print the catalogue and stop")
    ap.add_argument("--catalogue", help="a .py file defining MUTATIONS to add to the built-in ones")
    ap.add_argument("--keep", action="store_true", help="keep the scratch directory")
    args = ap.parse_args(argv)

    mutations = list(MUTATIONS)
    if args.catalogue:
        ns = {}
        exec(open(args.catalogue, encoding="utf-8").read(), ns)
        mutations += list(ns["MUTATIONS"])
    if args.list:
        for i, (name, path, old, new) in enumerate(mutations, 1):
            print("%02d  %-55s %s" % (i, name, path))
        print("%d mutations in the catalogue" % len(mutations))
        return 0
    if args.only:
        mutations = mutations[:args.only]

    tree = os.path.abspath(args.tree)
    TREE.append(tree)
    # BEFORE ANYTHING ELSE: a run killed with SIGKILL leaves its mutation in the tree, and the only record of the
    # original is the journal on disk. Restore it first, then measure.
    recover(tree)
    for sig in (signal.SIGTERM, signal.SIGINT, signal.SIGHUP):
        try:
            signal.signal(sig, interrupted)
        except (OSError, ValueError):
            pass
    head = git(tree, "rev-parse", "HEAD")
    if not head:
        print("STOP: %s is not a git repository, so a number from it has no commit behind it" % tree)
        print("a number without a commit is not a number")
        return 2
    dirty = git(tree, "status", "--porcelain", "-uall", "--", "src", "tools", "test")
    if dirty:
        print("STOP: the tree has uncommitted changes under src, tools or test")
        print("a mutation left behind by an interrupted run looks exactly like this, so nothing measured here")
        print("would be the tree anybody reads:")
        for line in dirty.splitlines()[:10]:
            print("  " + line)
        print("commit them or put them back, then run the gate again")
        return 2
    print("MUTATION GATE @ %s (git rev-parse HEAD)" % head[:7])
    work = os.path.join("/tmp", "mutation-gate-%d" % int(time.time()))
    os.makedirs(work, exist_ok=True)
    with open(os.path.join(work, "Compiler.java"), "w", encoding="utf-8") as f:
        f.write(COMPILER)
    base = os.path.join(work, "base")
    fo = os.path.join(work, "fo")

    print("tree: %s" % tree)
    files = tree_files(tree)
    r = compile_files(files, base, "", work)
    if "COMPILE OK" not in r.stdout:
        print(r.stdout[-2000:])
        print("STOP: the tree does not compile, so no mutation means anything")
        return 2
    print("baseline: %d files compiled" % len(files))

    r = compile_files([os.path.join(tree, "tools/ForeignOut.java")], fo, base, work)
    if "COMPILE OK" not in r.stdout:
        print(r.stdout[-2000:])
        print("STOP: tools/ForeignOut does not compile against the tree")
        return 2

    env_lang = dict(os.environ, LANG="C.UTF-8", LC_ALL="C.UTF-8")
    base_out = {}
    for c in CORPORA:
        p = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", fo + ":" + base, "ForeignOut",
                            os.path.join(tree, "data/corpus/%s.tsv" % c)],
                           capture_output=True, text=True, timeout=600, env=env_lang)
        base_out[c] = p.stdout
        print("baseline %-14s %d rows" % (c, len(base_out[c].splitlines())))

    red = []
    for t in BATTERY:
        p = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Duser.timezone=Africa/Cairo",
                            "-cp", fo + ":" + base, t], capture_output=True, text=True, timeout=600,
                           cwd=tree, env=env_lang)
        if p.returncode != 0:
            red.append(t)
    if red:
        print("STOP: the battery is not green on the untouched tree: " + ",".join(red))
        print("a red battery kills every mutation, so the percentage would be a lie")
        return 2
    print("baseline: the %d-test battery is green\n" % len(BATTERY))

    results = []
    for i, (name, path, old, new) in enumerate(mutations, 1):
        full = os.path.join(tree, path)
        original = open(full, encoding="utf-8").read()
        if old not in original:
            results.append((i, name, "SKIPPED", "the text this mutation replaces is not in the file"))
            print("%02d  %-52s SKIPPED (text not found)" % (i, name))
            continue
        md = os.path.join(work, "m%02d" % i)
        try:
            touch(full, original.replace(old, new, 1))
            r = compile_files([full], md, base, work)
            if "COMPILE OK" not in r.stdout:
                verdict, detail = "SKIPPED", "the mutated file does not compile"
            else:
                cp = md + ":" + fo + ":" + base
                changed = []
                for c in CORPORA:
                    try:
                        p = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", cp, "ForeignOut",
                                            os.path.join(tree, "data/corpus/%s.tsv" % c)],
                                           capture_output=True, text=True, timeout=600, env=env_lang)
                    except subprocess.TimeoutExpired:
                        changed = ["timeout:" + c]
                        break
                    if p.stdout != base_out[c]:
                        changed.append(c)
                if changed and changed[0].startswith("timeout:"):
                    verdict, detail = "TIMEOUT", changed[0]
                elif changed:
                    verdict, detail = "KILLED", "corpora: " + ",".join(changed)
                else:
                    broken = []
                    for t in BATTERY:
                        try:
                            p = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Duser.timezone=Africa/Cairo",
                                                "-cp", cp, t], capture_output=True, text=True,
                                               timeout=600, cwd=tree, env=env_lang)
                        except subprocess.TimeoutExpired:
                            broken = ["timeout:" + t]
                            break
                        if p.returncode != 0:
                            broken.append(t)
                    if broken and broken[0].startswith("timeout:"):
                        verdict, detail = "TIMEOUT", broken[0]
                    elif broken:
                        verdict, detail = "KILLED", "tests: " + ",".join(broken[:3])
                    else:
                        verdict, detail = "SURVIVED", "no corpus row and no battery test moved"
        finally:
            restore_all()
        results.append((i, name, verdict, detail))
        print("%02d  %-52s %-9s %s" % (i, name, verdict, detail))

    killed = sum(1 for _, _, v, _ in results if v == "KILLED")
    survived = sum(1 for _, _, v, _ in results if v == "SURVIVED")
    timeout = sum(1 for _, _, v, _ in results if v == "TIMEOUT")
    skipped = sum(1 for _, _, v, _ in results if v == "SKIPPED")
    scored = killed + survived + timeout
    pct = (100.0 * killed / scored) if scored else 0.0
    print("\n%d mutations: %d killed, %d survived, %d timeout, %d skipped" % (len(results), killed, survived, timeout, skipped))
    print("kill percentage: %.1f%%  (killed / scored) @ %s" % (pct, head[:7]))
    print("survivors:")
    for i, name, v, detail in results:
        if v == "SURVIVED":
            print("  %02d %s" % (i, name))
    if not args.keep:
        shutil.rmtree(work, ignore_errors=True)
    else:
        print("scratch kept at %s" % work)
    return 0


if __name__ == "__main__":
    sys.exit(main())
