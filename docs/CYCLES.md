# Cycles: every change, the number it had to move, and what it actually did

One row per change that is meant to move a number. The number is written before the work and the measured
result after it, in the same row. A row with no measured result is a change that is not finished.

## Baseline, 2026-12-12, before the first cycle

Measured on this machine, in Java, with the shipped weights (`assets/model.bin`, 630,961 bytes, model_reg,
sixteen classes) and the suite as it stands.

| number | value | how it was measured |
| --- | --- | --- |
| The model's threshold for acting | **0.70** | Set from the cost asymmetry in commit 0bc5695, not from the best overall score. The 0.55 in LEARNING-LOOP's first draft was wrong and is corrected there. |
| The model's time budget | 120 ms | `Understanding.BUDGET_MS`, the point past which the rules answer instead. |
| Accuracy, the app's own 194 sentences | 187/194 = 96.4% | `ModelPortTest`, the port against the sets it was never trained on. |
| Wrong answers among the ones the app acts on (p ≥ 0.70) | 0 of 143 = 0% | The per-bucket table in `Understanding.THRESHOLD`'s comment. |
| Wrong answers in the band 0.60-0.70 | 2 of 12 | Same table. This is where the confident wrong answers live. |
| Dialect sets, five hand-written sets | 80/80 | `DialectTest`, pinned as the regression floor. |
| Ethics, harmful sentences refused | 30/30 | `EthicsBoundaryTest`. |
| Ethics, ordinary sentences wrongly refused | 0/30 | `EthicsBoundaryTest`. |
| The whole suite | SUITE: PASS | `./test/run.sh`, one line at the end, non-zero exit on any failure. |
| A device | **none yet** | The GitHub Actions emulator could not boot without KVM; the TCG attempt is the one in flight. |

## Cycles

| # | change | the number it had to move | before | after | when |
| --- | --- | --- | --- | --- | --- |
| 1 | The device floor: an emulator that boots, installs the live APK and shows it in front | a device that exists at all | none | — | in flight |
| 2 | Typed postconditions instead of "the screen changed" | false successes on message, status and call | the app had no check at all: a step counted as done if it did not crash | 23 typed checks in `PostconditionTest`, `SUITE: PASS`; every one of them returns verified, failed or unverified, and only verified is learnable | 2026-12-12 |
| 3 | The knowledge base with evidence binding, the audit proving itself in the build, a decision line per build | facts the app treats as true with nothing behind them | the audit existed but nobody had watched it fail, and an entry needed no evidence to be used | `kb_audit --selftest` 8/8 known-bad shapes stopped, `KnowledgeBaseTest` 13/13, every build writes `build-<n>` into `kb/decisions.jsonl`, `hard=0` | 2026-12-12 |

## Cycle 2, in full

**The problem it had to move.** Every action was judged by the same test: the screen changed, or it did not.
That test is wrong in both directions. A call starts and the screen does not change, so a good action looks
failed. A message is typed into the box and the keyboard closes, so a message that was never sent looks
finished. The second error is the expensive one: it is learned as a success and repeated.

**What replaced it.** `src/ai/ingobia/voice/Postcondition.java`, one check per kind of action, each with the
evidence that kind actually leaves behind:

| kind | verified when | failure it catches |
| --- | --- | --- |
| navigation | the promised destination is on the screen | a tap that landed on the wrong control |
| toggle | the switch is in the state he asked for | a switch that was already on, or never moved |
| message | in the thread AND the box empty | a typed message that was never sent |
| call | the phone reports a call (offhook) | a dialler that opened and nothing else |
| launch | the package in front is the one asked for | a chooser, or the wrong app |

**The rule it enforces.** `learnable(verdict)` is true only for verified. Unverified is a third state, not a
soft failure: the notification says «مش متأكد إنه تم — شوف الشاشة» rather than claiming success, and the
decision line records `unverified`. Nothing in the app may treat unverified as done.

**What moved.** Before: no typed check existed anywhere in the app; a step's success was the absence of an
exception. After: 23 checks across the five kinds plus the learning rule and the three notification sentences,
all green in `PostconditionTest`, whole suite `SUITE: PASS`.

**What this does not prove.** These are the checks and the wording, tested in Java. No device has run them
against a real screen yet, so the *inputs* to each check (is the destination actually detectable, does the box
read as empty) are unverified on the phone. That is the next device's job, and it is stated as unverified
rather than counted as done.

## Cycle 3, in full

**The problem it had to move.** Two holes, both about truth. The build ran an audit over the knowledge base,
but nobody had ever watched that audit fail, so a regression that turned a hard failure into a silent pass
would have shipped quietly. And at runtime nothing stopped the app from acting on an entry that carried no
evidence at all.

**What changed.**

1. `tools/kb_audit.py --selftest` runs in `build.sh` before the real audit and stops the build if the gate
   stops biting. Eight fixtures, one per way an entry can be wrong: no evidence, no source, nothing said about
   what was seen, the model as the only evidence, evidence dated in the future, a decision that acts with
   nothing behind it, a decision naming an entry that does not exist, and one good case that must pass. Eight
   of eight behave as expected.
2. `src/ai/ingobia/voice/KnowledgeBase.java` binds evidence to the entry that uses it. A record must name
   source, date, app version, the exact on-screen signature, and what was seen, all five, and the source must
   be one of vendor, recording, run, model. A model-only entry is never usable: the model may propose, it may
   not be the thing that makes a fact true. `value()` returns null for anything unbound, and callers must read
   null as "I do not know", never as a default.
3. `build.sh` writes a decision line per build into `kb/decisions.jsonl` (`build-73`, version 5.41, which gates
   ran), and the audit validates that line like any other decision.

**What moved.** Before: an unbound fact could be used, and the gate was untested. After: 13 runtime checks and
8 gate fixtures green, `entries=0 decisions=1 hard=0 warn=0 retired=0`, whole suite `SUITE: PASS`.

**What this does not prove.** The base is empty, so the binding is proven against fixtures and not against a
real learned fact. The first real entry has to come from a device run, which is why the device comes first.
