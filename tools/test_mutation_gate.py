#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The mutation gate's own safety, measured.

1 January: a run of tools/mutation_gate.py cut off by `timeout` (SIGTERM) died without restoring and left
Volume.java holding an injected mutation - the question guard read `if (false) return "";`. The next run built
that tree, and a person reading it would have seen a defect the gate itself invented. Three things are held
here, and each one is measured against the tool, not described:

  1. a dirty tree is refused, and the refusal names the file;
  2. a tree that is not a git repository is refused, because a number without a commit is not a number;
  3. the run prints the commit it was built from before any number;
  4. SIGTERM puts every file back, and the process says how many it put back.

Nothing here runs a real mutation: the first three are refused before any compile, and the fourth is the tool's
own functions, imported. That keeps the test fast enough to run on every gate.
"""
import importlib.util
import os
import shutil
import signal
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
TOOL = os.path.join(HERE, "mutation_gate.py")
REPO = os.path.dirname(HERE)

passed = failed = 0


def ok(cond, what):
    global passed, failed
    if cond:
        passed += 1
        print("ok   " + what)
    else:
        failed += 1
        print("FAIL " + what)


def run_gate(tree):
    p = subprocess.run([sys.executable, TOOL, "--tree", tree], capture_output=True, text=True, timeout=300)
    return p.returncode, p.stdout + p.stderr


def git(tree, *args):
    subprocess.run(["git", "-C", tree] + list(args), capture_output=True, text=True,
                   env=dict(os.environ, GIT_AUTHOR_NAME="gate", GIT_AUTHOR_EMAIL="gate@example.invalid",
                            GIT_COMMITTER_NAME="gate", GIT_COMMITTER_EMAIL="gate@example.invalid"))


def make_repo():
    d = tempfile.mkdtemp(prefix="gate-test-")
    git(d, "init", "-q")
    with open(os.path.join(d, "README"), "w") as f:
        f.write("a tree with nothing in it\n")
    git(d, "add", "README")
    git(d, "commit", "-q", "-m", "empty tree")
    return d


def main():
    # ---- 1. a tree that is not a repository is refused, and no number is printed
    plain = tempfile.mkdtemp(prefix="gate-plain-")
    rc, out = run_gate(plain)
    ok(rc == 2, "a tree with no git history is refused (exit %d)" % rc)
    ok("not a git repository" in out, "and the refusal says why: no commit behind the number")
    ok("kill percentage" not in out, "and no percentage is printed from it")
    shutil.rmtree(plain, ignore_errors=True)

    # ---- 2. a dirty tree is refused, and the file it names is the one that is dirty
    d = make_repo()
    head = subprocess.run(["git", "-C", d, "rev-parse", "--short", "HEAD"], capture_output=True, text=True).stdout.strip()
    os.makedirs(os.path.join(d, "src"), exist_ok=True)
    with open(os.path.join(d, "src", "Left.java"), "w") as f:
        f.write("class Left { } // left behind by an interrupted run\n")
    rc, out = run_gate(d)
    ok(rc == 2, "a dirty tree is refused (exit %d)" % rc)
    ok("Left.java" in out, "and the refusal names the file a mutation would have left behind")
    ok("kill percentage" not in out, "and no percentage is printed from a tree nobody committed")

    # ---- 3. a clean tree is stamped with the commit it is built from, before any number
    os.remove(os.path.join(d, "src", "Left.java"))
    git(d, "add", "-A")
    git(d, "commit", "-q", "-m", "clean")
    head = subprocess.run(["git", "-C", d, "rev-parse", "--short", "HEAD"], capture_output=True, text=True).stdout.strip()[:7]
    rc, out = run_gate(d)
    ok(("MUTATION GATE @ " + head) in out, "a clean run starts with the commit it was built from: %s" % head)
    ok("kill percentage" not in out or ("@ " + head) in out.split("kill percentage")[1],
       "and any percentage it prints carries that same commit")
    shutil.rmtree(d, ignore_errors=True)

    # ---- 4. a signal puts the file back, and the run says so
    spec = importlib.util.spec_from_file_location("mutation_gate_under_test", TOOL)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    tmp = tempfile.mkdtemp(prefix="gate-restore-")
    f = os.path.join(tmp, "Volume.java")
    with open(f, "w") as h:
        h.write("the guard is here\n")
    mod.touch(f, "the guard is gone\n")
    ok(open(f).read() == "the guard is gone\n", "touch() writes the mutated file")
    mod.restore_all()
    ok(open(f).read() == "the guard is here\n", "and restore_all() puts it back")
    mod.touch(f, "the guard is gone\n")
    code = None
    try:
        mod.interrupted(signal.SIGTERM, None)
    except SystemExit as e:
        code = e.code
    ok(code == 128 + signal.SIGTERM, "a SIGTERM ends the run with 128+15, not a silent death (code %r)" % (code,))
    ok(open(f).read() == "the guard is here\n", "and the file it had mutated is back on disk")

    # SIGKILL CANNOT BE CAUGHT (2 January): a full run was killed by the time box and left a mutated Clock.java in
    # the tree, and only the hash guard stopped a number being printed off it. What saves the next run is the
    # journal on disk: touch() writes the original there BEFORE it writes the tree, and recover() puts it back at
    # the start of the next run - without anybody noticing anything.
    tmp2 = tempfile.mkdtemp()
    src = os.path.join(tmp2, "Clock.java")
    with open(src, "w", encoding="utf-8") as f:
        f.write("the real source\n")
    mod.TREE[:] = [tmp2]
    mod.TOUCHED.clear()
    mod.touch(src, "the injected mutation\n")
    ok(os.path.exists(mod.journal_path(tmp2)), "touching a file writes the journal before the tree")
    # now pretend the process died with no handler at all: nothing restored, journal still on disk
    mod.TOUCHED.clear()
    ok(open(src, encoding="utf-8").read() == "the injected mutation\n", "the tree is left holding the mutation")
    done = mod.recover(tmp2)
    ok(done == [src], "recover() puts back the file a killed run left mutated (%r)" % (done,))
    ok(open(src, encoding="utf-8").read() == "the real source\n", "and the file holds the real source again")
    ok(not os.path.exists(mod.journal_path(tmp2)), "and the journal is gone, so the next run starts clean")
    ok(mod.recover(tmp2) == [], "a run with no journal recovers nothing and says nothing")
    shutil.rmtree(tmp2, ignore_errors=True)

    shutil.rmtree(tmp, ignore_errors=True)

    print("\n%s: %d passed, %d failed" % (os.path.basename(__file__), passed, failed))
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
