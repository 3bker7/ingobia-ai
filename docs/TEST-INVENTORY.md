# What the test suite actually is — inventory, and what it does not have

Written 31 December 2026 by the release gate, against the published tree **70452c2c (487 / 8.155)**.
Every number here was produced by reading the tree, not estimated. The suite runs 413 programs; 402 of
them are distinct classes (test/run.sh names eleven of them twice).

This file exists so the next inventory starts from a written rule set instead of from the beginning.
The rule set is at the bottom; run `python3 tools/mutation_gate.py --tree .` for the mutation number.

## The counts

| Category | Tests | How a test lands here |
|---|---|---|
| unit | 187 | one class, called directly, no shipped path |
| state | 94 | a multi-step flow or a session carried across calls |
| integration | 56 | drives `ShippedPath`, the whole pipeline end to end inside the JVM |
| security | 27 | the test's name and body are about a guard, a refusal or a permission (`*Gate*`, `*Guard*`, `Ethics*`, `Untrusted`, `Perms`, `Money*`, `Consent`, `Lock*`, `DangerWords`) |
| property | 19 | sweeps a generated space (`new Random(`, a seed) |
| boundary | 11 | a named edge: `12:00`, `00:00`, day 31, day 29, zero |
| contract | 3 | reads `version.json` and asserts its keys: `PatchSizeTest`, `PrevArchiveTest`, `ReleaseTest` |
| concurrency | 3 | starts a thread: `LimitsTest`, `NoSleepTest`, `SectionPathTest` |
| performance | 2 | asserts a time or memory budget: `EngineHeapTest`, `WatchdogTest` |
| **E2E** | **0** | — |
| **fuzz** | **0** | — |
| **mutation** | **0** | — |

## The three zeros, said plainly

- **E2E: zero.** No test runs on a phone or an emulator. Every "end to end" test here stops at
  `ShippedPath`, which is a hand-written mirror of `ListeningService` running on a desktop JVM. The
  phone's own classes — `ListeningService`, the microphone, the audio streams, the settings screens —
  are never executed by this suite. A green suite is evidence about the mirror, not about the phone.
- **fuzz: zero.** No test throws generated or malformed input at a parser looking for a crash. The
  corpora are fixed sentence lists; they are not fuzzing.
- **concurrency on writes: zero.** Three tests start threads (`LimitsTest`, `NoSleepTest`,
  `SectionPathTest`) and all three use them for sleeps and main-thread timing. No test writes the same
  file or the same store from two threads, and no test asserts what happens when two writes overlap.
  There is no `synchronized` and no lock anywhere under `test/`.
- **mutation: zero.** There is no mutation testing in the project and no tool for it. The percentage in
  `tools/mutation_gate.py` is produced by that script, hand-written mutations, not by a framework.

## Contract: what it does and does not pin

The only serialized shape any test pins is `version.json`: `versionCode`, `previous[0]`, the patch block
names, the archive names, the sha of the published file. There is no other API response shape in the
app, so there is nothing else to pin — but it is worth saying out loud that the app's own stored
formats (reminders, routes, the learned dictionary) are exercised by behaviour, not by a contract test
on their bytes.

## The mutation baseline

`python3 tools/mutation_gate.py --tree .` — **24 mutations, 100% killed (24 of 24)**, 0 timeout, **0
skipped**, on tree **dbc0b46** (2 January), with a 31-test battery; the same 24 were also 24 of 24 at c9e010d
(29-test battery), at 292c48a (26) and at 11e9c8f (21) earlier the same day. The battery grew from 17 tests
that morning to 31 that night, every new one written for a defect the catalogue had no entry for. A full run
now takes about 35 minutes of compute, which is the honest cost of measuring 24 mutations against 31 tests
and three corpora each. The run before it, on a6f7e72 the same night, was 22 of 22; and
before that, on 267929e, 95.5% (21 of 22) with M10 surviving. Two entries joined on 2 January with the
zero-length fix: **M23** (the count refuses a zero again) and **M24** (a stated zero treated as no length),
both killed by `ZeroLengthTest`. The catalogue now runs a 21-test battery: three tests joined it that night
(`ReasonFormTest`, `ZeroLengthTest`, `HourQuestionDigitsTest`, `PassedTodayBothPathsTest`), each because it
was written for a defect the catalogue had no entry for. A test outside the battery is a test the gate
cannot see — M10 survived two full runs for exactly that reason. The same gate read 61.9% (13 of 21) at b3738f0 the same day: most
of the movement is the measure, not the code. Ten entries were measuring nothing (M04 turned `<=` into
`<`, M09 an unreachable branch, M21 a line another line covered, M03 a text no longer in the file) or were
killed by tests the battery never ran (M14, M15, M16, M20, M22, and M08's own assertions). M03 has since
been rewritten against the code as it is, so there is no skipped entry left. The tool now refuses a dirty
tree and stamps its number with the commit, because a run cut off by SIGTERM once left an injected
mutation in `Volume.java`.

**2 January 2027, the full run: 100% (22 of 22), 0 survived, 0 skipped, 0 timeout, on tree a6f7e72.** The
last survivor is gone, and what removed it was a test the gate had not been running, not a change to the
app. The paragraph below is how it got there, kept because the reason the number sat still for two runs is
the useful part.

**2 January 2027, the number moved and then moved again.** A full run on tree 267929e printed 21 of 22
killed (95.5%) with M10 surviving, and M10 was the last survivor. The reason it survived was not the code:
the test that holds it, `ReasonFormTest`, had been written the same night and wired into `run.sh`, but not
into the gate's `BATTERY` — and a test the gate does not run is a test the gate cannot see. With it in the
battery, M10 is **KILLED by `ReasonFormTest`** on tree 1e8c6a9 (1 of 1, 100% on that entry). The full
twenty-two have not been re-run since; the next full run is what puts 22 of 22 on the record, and no number
goes in this file without one.

- **M10 — the reason-hour trailing letter, now measured.** `bare()` strips a trailing ه/ة, so «النومه» and
  «النوم» are one word and the sentence is ten at night; the mutation removes the strip and the same
  sentence asks «الساعة ٨ الصبح؟» or leaves the reminder with no time at all. `ReasonFormTest` pins the
  behaviour in both families, and pins the other half too: «النمله» is not «نوم», because the table is
  asked word by word and never by substring. What the test does not settle, and does not claim: in Egyptian
  Arabic «نومة» is usually a nap, so ten at night is the bedtime reading of a word that can mean a nap.
  That is a question for the real world, and it stays written down as one.

The four defects the exercise found in the app itself, all fixed with a test that fails on the code before
them: a fatha turned «نَبِّهني ٧ الصبح» into a reminder (M20's neighbourhood), a timer under a minute said
«٠ دقايق», «مؤقت صفر ثانية» was a one-second timer while «مؤقت ٠ ثانية» was refused, and the alarm's
«متأخر» arm had never fired once because it compared a word with its hamza against a sentence the fold had
already stripped (M02).

## The rule set (so the next inventory uses the same rules)

Each test is classified by the first rule that matches its source, in this order:

1. `version.json` / `JSONObject` / `optInt(` / `optString(` → contract
2. `Thread` / `ExecutorService` / `CountDownLatch` → concurrency
3. `ShippedPath` → integration
4. `nanoTime`/`currentTimeMillis` together with `budget`/`deadline`/`watchdog`/`Heap` → performance
5. `new Random(` / `seed` → property
6. the test's name matches `Gate|Guard|Safe|Safety|Ethics|Untrust|Perm|SecScan|Consent|Lock|Danger|Refus|Money|Spend|Privacy|Protect` → security
7. `12:00`, `00:00`, day 31, day 29, «آخر الشهر», «صفر» → boundary
8. `session|state|step` (any case) → state
9. otherwise → unit

The security bucket is the one rule that reads the name rather than the body, because "does this test
assert a refusal" is not a thing a regular expression settles. Everything else is read from the code.

## Before every measurement: wipe `out-test`

`out-test` is a build output and it wins on the classpath, so a class left there from an earlier run is
measured instead of the code in front of you. Two ways it happens, both seen on 2 January 2027:

- `TEST_ONLY=1 bash test/run.sh` compiles the sources but does **not** recompile a test whose class is
  already present. A test edited minutes earlier ran as its old self and reported a failure that did not
  exist in the tree.
- A gate that reads the tree while `out-test` is older than `HEAD` measures the previous commit and
  prints a number with no hash behind it.

So: `rm -rf out-test` before any measurement, then `bash build.sh` (it stamps `build/classes` with the
commit it was built from) and only then the gate or the suite. `tools/external_gate.sh` refuses to print
a number when `out-test` is not `HEAD`'s code, and `test/run.sh` refuses when a class is older than its
source. Both refusals are load-bearing: do not remove the wipe to make a run faster.

## The mutation gate writes to real source files

`tools/mutation_gate.py` edits `src/` in place, compiles the injected version, and puts the file back. A
signal (SIGTERM, SIGINT, SIGHUP) restores everything before the process ends. A SIGKILL cannot be caught,
and on 2 January 2027 the time box killed a full run that way and left a mutated `Clock.java` in the tree.
The next measurement was only saved by the hash guard, which refused to print a number.

So the gate now writes a journal, `ingobia-mutation-journal.json` at the tree root, before it touches any
file, and `recover()` puts every journaled file back at the start of the next run, before anything is read.
Do not delete the journal, do not gitignore it away as noise, and do not remove the dirty-tree refusal as
redundant: the refusal is what catches a tree that a killed run lied into. `tools/test_mutation_gate.py`
measures the recovery, including the case where the process died with no handler at all.
