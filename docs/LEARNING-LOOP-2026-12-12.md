# The learning loop: how this project gets better, one measured change at a time

Dated 2026-12-12. Sixth document in the family. This is the operating manual for improving the agent, written so
that the next person can run a cycle without asking how.

The premise: the model is not trained once and shipped. It improves through a loop that has a fixed shape, a
number attached to every change, and a written record of the cycles that failed. A cycle that does not move a
number is not a failure of the loop; it is the loop working, provided it is written down so nobody tries it again
for the same reason.

## 1. The cycle, step by step

Seven steps, always in this order. Each step names its input, its output, and the file it lands in.

**1. Collect.**
*Input:* his log (opt-in, masked — see §4), the device flows' results, and our own corpora (the generator, the 185
hand-written sentences, the pinned sets).
*Output:* new utterances with their outcome (understood / asked / refused / acted / corrected), and every device
run with its verdicts.
*Lands in:* the private layer on his phone; nothing leaves unless he exports it. Aggregate counts, not text, go
into the cycle row.

**2. Measure.**
*Input:* the pinned sets, plus the real-usage counts from step 1.
*Output:* the numbers — accuracy per set with intervals, accuracy per confidence decile, the ask-again rate, the
refusal rate by reason, latency p50/p95, and the device-run pass count.
*Lands in:* `docs/CYCLES.md`, one row per cycle, and the measurement section of `MODEL-2026-12-12.md`.

**3. Diagnose.**
*Input:* the numbers, and the errors behind them.
*Output:* one sentence naming the stage that fails and the inputs it fails on — "the recipient stage collapses on
two-word names in the elderly set", not "accuracy is low".
*Lands in:* the cycle row, in the "diagnosis" column. A diagnosis that names no stage is not a diagnosis.

**4. Change.**
*Input:* the diagnosis.
*Output:* exactly one change, with the number it must move and the value that would make us revert it.
*Lands in:* the cycle row and the commit message. Two changes in one cycle means neither can be attributed.

**5. Review.**
*Input:* the diff, the number, and the diagnosis.
*Output:* a written record of what ChatGPT said, what Gemini said, and what we judged wrong and why.
*Lands in:* the cycle row, and the review files already in the repo.

**6. Ship.**
*Input:* the reviewed change, green device flows.
*Output:* a published build with a versionCode and a sha256, and the cycle row marked shipped.
*Lands in:* the release line in `docs/README.md` and the cycle row.

**7. Collect again.**
The next cycle starts from the numbers this one produced. Nothing is "done"; the last measurement is the next
baseline.

## 2. What the external reviewers are good for, and what they are not

Two reviewers, used properly, are worth more than a third opinion. Used wrongly they become a source of confident
noise. The division of labour, learned the hard way today:

| they are strong at | they are weak at | evidence from today |
| --- | --- | --- |
| Finding a defect in code or a hole in a rule, especially one that is structurally invisible from inside | Knowing what an Egyptian elderly user will actually say, and which of two phrasings he uses | ChatGPT found the real gap in rule 3 (a byte-identical screen is not a failed step) and read our README accurately; both were verifiable against the repo |
| Arguing a design from first principles, and naming the failure mode we were circling | Facts about our own repo, our numbers, and the packages we use | Gemini gave TikTok Lite as `com.zhiliaoapp.musically`, which is TikTok itself; the real package is `com.tiktok.lite.go` |
| Proposing an experiment with a measurable test | Judging whether a proposal fits a 200 MB phone and an elderly user | Gemini proposed plan-level batch confirmation, which is right in general and contradicts his standing rule |
| Reading a long document and finding what is missing from it | Knowing which missing thing matters for him | ChatGPT's "no threat model" was right; its proposal for 200 recorded commands is right and also the largest item on the list |

The rule that follows: **they review the change; we own the user evidence.** No reviewer's claim about our code,
our numbers or a package name is acted on until it is checked against the repo — the two examples above are why.
And no reviewer's opinion about what he will say is accepted at all; that is measured from his log or asked of
him.

## 3. The rule that keeps it honest: the failed-cycle record

`docs/CYCLES.md` holds one row per cycle, and a cycle is closed whether it worked or not:

| cycle | date | diagnosis (which stage, which inputs) | change | number it had to move | before → after | verdict | do not retry unless |
| --- | --- | --- | --- | --- | --- | --- | --- |

Three rules about that file:

1. **A cycle that does not move its number is recorded as failed**, with what was tried and the value it produced.
   It is not deleted, not softened, and not re-described as a partial success.
2. **A failed cycle may not be retried for the same reason.** It may be retried for a *different* diagnosis, and
   the row says which one.
3. **The failed rows are as valuable as the successful ones**, because they are the only thing that stops a team
   from re-running an attractive idea every few weeks. An idea that failed with a measurement is settled; an idea
   that failed without one is still open.

## 4. Learning from other users, later, without breaking anything

**What a second user's data would need to be useful.** Four things, and without all four it is noise:

1. **The same label taxonomy.** Sixteen classes with the same meaning. A different taxonomy makes the data
   unusable, not merely different.
2. **The same app versions and screen signatures.** A route learned on another phone's build is not evidence about
   his build; the map layer already carries package and version for exactly this reason.
3. **The corrections, not only the commands.** The valuable row is "he said X, the app did Y, he corrected to Z".
   Commands alone teach frequency; corrections teach the boundary.
4. **Consent that is specific, revocable and per category** — and a promise that only the shareable layer moves
   (packages, screen signatures, element labels and roles, navigation outcomes). No names, no message text, no
   voice, no contact handles. That boundary is rule 6 of the digest and it is the one that makes the commercial
   story defensible.

**Why one user's log cannot be generalised into a model on its own.** Three reasons, and the third is the one
people forget:

* **n = 1 has no counterfactuals.** We only ever see what he said and what happened. We never see what he would
  have said if the app had behaved differently, so the log cannot tell us whether a failure was the model's fault
  or the screen's.
* **His idiolect is not the dialect.** One elderly speaker's phrasing is a sample of one; the 85% dialect figure is
  already "his harder hand-written set", not Egypt.
* **The label is his intent, and intent is only observed when he corrects.** Everything else is our inference
  about his inference. A model trained on that learns our guesses.

**What it takes to measure an improvement across users.** With the rule of three, twenty clean runs bound a
failure rate at about 14%; to see a five-point change in a per-class rate you need hundreds of items per class.
One user produces tens. So the honest path is: his data improves *his* assistant (personal layer), the aggregate
map layer improves everyone's *navigation*, and any claim about accuracy across users waits until there are
enough users to measure it.

## 5. The cadence

| when | what | who | artifact |
| --- | --- | --- | --- |
| **daily** | Read the log: any new cluster of ASK or CANNOT, any refusal with a new reason, p95 latency, crashes. Nothing is changed on a daily read; things are *noticed* | builder | a line in the journal, no cycle row |
| **weekly** | Measure and diagnose: re-run the pinned sets, update the per-bucket table, cluster the week's errors by stage, write one diagnosis | builder, reviewed by main | one cycle row in `CYCLES.md`, diagnosis column filled |
| **per release** | One change, its number, the review, the ship, the record | builder + reviewers | the full cycle row, plus the review file |
| **monthly** | Read the failed rows: is anything worth retrying for a different reason? Is any threshold now unjustified? | main | a short note in `OPEN-PROBLEMS` |

## 6. The first cycle, in motion

### Baseline row (today, 12 December 2026)

| what | value | source |
| --- | --- | --- |
| Pinned regression floor | 77 / 80 | builder log today |
| Hand-written set | 185 sentences, unchanged this week | builder log |
| Elderly set | 92.67 | builder log |
| Self-correction set | 95.67 | builder log |
| Dialect set (harder, hand-written) | 85 | builder log |
| Ethics layer | 30 / 30 harmful refused, 0 / 30 ordinary refused | builder log |
| Model | 16 classes, 98 KB, threshold 0.70, budget 120 ms | MODEL |
| Audit | 17 findings closed, each held by a test | AUDIT |
| Device | **zero** claims have run on a phone | OPEN-PROBLEMS |
| Latency | p50/p95 not reported for a device run | — |
| Build | 5.39, versionCode 71 | builder log |

Two things are true of that baseline and both matter: the numbers are respectable, and none of them has been
measured on the device he will use. The first cycle therefore starts with the floor, not with the model.

### The three changes, in order, with the number each must move

**Change 1 — The device floor: twelve flows with end-state checkers.**
*Diagnosis it answers:* we cannot tell a real regression from a plausible one, because nothing runs on a phone.
*The change:* the twelve flows from the digest's E-A, each a sentence plus a machine check of the end state read
from device state.
*The number it must move:* **claims in the repo with no device run behind them, from all of them to zero** (12 of
12 flows green on his build).
*Revert if:* a flow passes while the app is visibly broken — that means the checker checks the wrong thing, and the
flow is the thing to fix.

**Change 2 — Typed postconditions per action class.**
*Diagnosis it answers:* "the screen changed" is being used as proof of success, and the audit already found one
case where success was learned from a screen opening (S4).
*The change:* the verifier per action class from the digest's E-B, with VERIFIED / FAILED / UNVERIFIED and the
evidence recorded per step.
*The number it must move:* **false successes on message, status and call, to zero over 100 executions**, with
false failures on valid taps under 2% and no VERIFIED verdict with empty evidence.
*Revert if:* false failures climb — an assistant that reports failure on working taps teaches him to ignore it.

**Change 3 — The honesty table: accuracy per confidence bucket, with intervals and a cost-set threshold.**
*Diagnosis it answers:* today's finding that the unclear sentences come back the most confident. The reported
accuracy is a point estimate on sets we generated, so it cannot show that.
*The change:* a script, not a feature: re-run the pinned sets with 95% intervals, the majority-class baseline, the
top five confusion pairs, and accuracy per confidence decile; then set the threshold so that at most a chosen
small share of *accepted* answers is wrong, rather than to maximise the overall score.
*The number it must move:* **the share of accepted answers that are wrong, measured for the first time and then
driven below 2% on the pinned sets**, while the ask-again rate stays within what he tolerates (that figure is
still a question for him).
*Revert if:* the interval on the floor stops overlapping the previous version's — that is not a threshold
problem, it is a model regression, and it goes back.

**Queued behind them, not in this cycle:** separating "unverified" from "failed" in the confidence arithmetic
(−0.40 is too harsh for a run that could not be checked); the workflow-memory experiment; and any change that
needs device outcome data, which the first change is what produces.

### Why these three and not the model

Because the model is not the failing part. The measured numbers on the sets we have are in the eighties and
nineties, while the things we cannot measure — did the tap land, is the confidence meaningful, has anything run on
a phone — are the ones that decide whether he trusts it. A retrain without those three would move a number that
does not describe his experience.

## Caveats

Every number in the baseline row is taken from today's builder log and the repo documents, not re-measured here.
The cycle shape, the reviewer division of labour and the failed-row rule are proposals that become real when the
first row is filled in. Nothing in this document has been executed.

## خلاصة بالعربي

الشغل بقى ليه دورة ثابتة: بنجمع، بنقيس، بنقول المشكلة فين بالظبط، بنغيّر حاجة واحدة، بنراجعها مع شات جي بي تي
وجيميني، بننشر، وبنعيد. وأي دورة ما حرّكتش رقم بتتكتب «فشلت» ومش بتتكرر تاني بنفس السبب، لأن سجل الفشل هو اللي
بيمنعنا نلف في نفس المكان.

والمراجعين بره شغلهم حاجة واحدة: يلاقوا العيب في الكود أو في القاعدة. إنما هما ما يعرفوش إيه اللي هيقوله راجل
مصري كبير في السن، فده علينا إحنا وبنقيسه من اللوج بتاعه.

وأول دورة بدأت من الأرض مش من الموديل: أول حاجة اختبارات على التليفون نفسه، وبعدها التأكد إن كل خطوة بقت
بتتقاس بنوعها، وبعدها جدول الثقة اللي هيقول لنا إحنا واثقين صح ولا واثقين غلط.
