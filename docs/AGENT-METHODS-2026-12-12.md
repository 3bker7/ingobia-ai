# The methods document: how agents think, and what we take

Dated 2026-12-12. Companion to AGENT-DIGEST-2026-12-12.md. Read with ROUTES, AUDIT, OPEN-PROBLEMS, MODEL.

The digest said what the open projects do. This says how agents think in general, how the patterns are used,
which of them we already run, which we refuse and why, and the experiments that would have to pass before a
new one enters. No code, no file paths from other projects, no licence text. Written to be handed to an
outside reviewer.

## Part 1 — The patterns that exist, and how each one thinks

Cost is stated the way it matters to us: model calls per user request, screen reads, and what it does to
latency and tokens on a phone. "Call" means one round trip to a language model. On our device the local model
is a 98 KB classifier with a 120 ms budget, so a "call" here is cheap by their standards; on a hosted model it
is one to three seconds and real money.

### 1. Single pass

One input, one decision, done. No loop, no state.
**Good at:** the common case, and anything that must feel instant. Deterministic cost: one call, one screen
read.
**Breaks when:** the input is ambiguous, the screen is not what was expected, or the task needs a second step.
It cannot notice its own mistake, because it never looks again.
**Cost:** 1 call. This is the shape of our rules path today (0 calls when a rule matches).

### 2. Plan then act

Think once, produce a plan, execute the steps without re-deciding each one. Replanning is optional and is a
different pattern.
**Good at:** making the work inspectable before it happens, which is exactly what a human approval step needs;
cheap per step (the steps can be executed with no model calls at all); predictable cost.
**Breaks when:** the plan was built on a misread screen, so step two is already wrong; when the app changes
mid-plan; when the plan is longer than the request (a failure mode we named ourselves and fixed with a
stopping rule); when a step's success cannot be checked.
**Cost:** 1 planning call plus n cheap steps. If the plan is stored, 0 calls.

### 3. Act, observe, repeat

Do one thing, look at the result, decide the next thing. The classic loop.
**Good at:** surprise. It is the only pattern that handles an app nobody has mapped, because it never commits
beyond one step.
**Breaks when:** the app is slow (each look is a fresh read), the model misreads the screen and loops, the task
is long (the history grows and so does the prompt), or nothing bounds the number of steps. It also drifts: two
runs of the same task take different paths, which is bad for testing and bad for trust.
**Cost:** n calls and n screen reads; tokens grow with history.

### 4. Reflection and self-critique

Look at the result, or at the plan, a second time and judge it.
**Good at:** catching "did that actually land?" and "is that the right button?" — the two errors that hurt
most. It is the cheapest known way to raise reliability when the environment is noisy.
**Breaks when:** the same model judges its own work: it tends to agree with itself, and it can talk itself into
a worse action. It doubles the calls. And it produces an opinion, not evidence.
**Cost:** 2× calls per step.
**Our version of it:** we replaced the model's opinion with a structural predicate — the screen must show a
specific thing and must not show another. It costs one screen read, it cannot be talked around, and it fails
loudly. That is strictly better than self-critique for our case, and it is why the audit's landing check exists.

### 5. Tree search over actions

Branch on several possible actions, evaluate, and keep the best path.
**Good at:** puzzles and benchmarks where the environment can be reset cheaply, and where a value function
exists to compare branches.
**Breaks when:** the actions are irreversible. On a real phone, a sent message, a posted status or a placed
call cannot be undone by backtracking. It also multiplies latency by the branching factor and the depth.
**Cost:** branches × depth × calls. For us: unaffordable in latency and unsafe in principle. If we ever use
it, it belongs in an offline simulator building maps, never on his phone.

### 6. Memory of past runs

Keep what happened and use it next time. Four distinct shapes, and they are not the same thing:
* **Episodic notes** — one line per step, "what I did and what happened". Cheap, human-readable, helps a
  compound request keep its thread.
* **Frequency habits** — the same phrase mapped to the same action, with a count. What we have.
* **Skill or route library** — a named routine ("post a status") that can be replayed.
* **Transition graph** — which screen leads to which screen, so a known screen needs no model at all.
**Good at:** turning repeated work into retrieval. Highest value per token of any pattern here, and the only
one that makes an agent faster over time instead of just better.
**Breaks when:** memory goes stale after an app update; a wrong memory is learned once and then trusted
forever; it grows without a correction path; and it can carry private data into places it should not go.
**Cost:** 0 extra calls if retrieval is local.

### 7. Tool use

The model calls a function instead of walking a screen: calculator, alarm, note, calendar, "send message".
**Good at:** exactness. Arithmetic, dates and timers should never be done by a language model, and a local
function is faster and more reliable than a route through an app.
**Breaks when:** the model must choose among many tools (small models are weak at this), when a tool fails and
there is no error contract, and when the tool surface is bigger than the model can hold.
**Cost:** 1 call plus the tool's own latency; deterministic when the tool is local.

### 8. Guardrail layers

Filters and gates around the agent: an input check before understanding, an action gate before acting, a
confirmation before anything that leaves the phone, limits per session, and a spoken reason when something is
refused.
**Good at:** catching harm before it happens, at almost no cost, and it is the only pattern that protects the
user from the agent rather than helping the agent.
**Breaks when:** the rules are written as keyword lists (paraphrases slip through); when a model is used as the
filter (it costs a call and can be argued around); when over-blocking makes the assistant useless; and when
the guardrail is bypassable by one code path that forgot to call it — which is exactly what our audit found.
**Cost:** ~0 for rules, 1 call for a model-based filter.

### 9. Multi-agent roles

Split the work across several prompts: a planner, an operator, a reflector, sometimes a critic.
**Good at:** keeping each prompt small and single-purpose; useful when one model must do everything in one
context.
**Breaks when:** calls multiply, latency stacks, errors compound from role to role, and nobody can say which
role made the mistake. It is a way to buy reliability with money.
**Cost:** 3× calls for the classic three-role split.
**For us:** the same separation is available as ordinary code — a planner function, an executor function, a
checker function — with no extra model calls and a stack trace when something goes wrong.

### 10. The hybrid cascade

Rules first, model only when the rules are unsure, and a refusal if neither is confident.
**Good at:** speed on the common path, coverage on the tail, and a cost that is near zero most of the time.
**Breaks when:** the two paths disagree (the rule says one thing, the model another) and there is no single
scorer to settle it; when the fallback path is silently worse; and when the model path is assumed to be the
good one.
**Cost:** 0 calls on the common path. This is our architecture, and the audit's S10 (one scorer for the log and
the decision) exists because the cascade needs exactly that discipline.

## Part 2 — The honest mapping onto ours

### What we already do

| pattern | where it lives in our design |
| --- | --- |
| Single pass | The rules path: a matched command executes with no model call |
| Plan then act | A route plan with a fixed step shape, one confirmation for the whole plan, and a stopping rule at the end of his sentence |
| Act, observe, repeat | The walk: every tap is followed by a check that the screen became what the step promised |
| Reflection (structural) | The predicate per step, plus the package check before every tap — evidence instead of an opinion |
| Memory (three of the four shapes) | Frequency habits, the route store, and the screen-transition map |
| Tool use | Calculator, clock, notes, calendar writes, the ring, contacts |
| Guardrail layers | The ethics layer first in the pipeline, the action gate, the confirmation screen, deny lists, spoken refusal reasons |
| Hybrid cascade | Rules, then the trained model when unsure, then a refusal |

### What we deliberately do not do, and the constraint that forbids it

| pattern | why not, in one line |
| --- | --- |
| Act-observe-repeat with a model in the loop | Every step would need a network call, and the phone must work with no network at all |
| Reflection by a second model opinion | Doubles latency and produces an opinion where we can have evidence |
| Tree search over actions | A sent message cannot be undone; branching would also multiply latency past the two-second budget |
| Multi-agent roles | Three model calls to do what three functions do with none |
| Vision-first perception | The smallest grounding model that could fit is a quarter of a billion parameters, and even that is unmeasured under our ceiling |
| Autonomy after "three successful sessions" | He said every action goes behind his press. This is a product rule, not a performance setting, and we already closed it in the audit |
| Long free-form chains of thought in the prompt | They cost tokens and time on a phone-sized model and they do not make a rule-following classifier more accurate |

### Which gap each pattern would close, if adopted

| pattern | gap it would close | our verdict |
| --- | --- | --- |
| Episodic notes (memory) | A compound request split across two sentences loses the thread | Adopt, small |
| Per-app tips layer (memory) | Learning a new app costs many interactions; a flat frequency table cannot say "in this app, this is how you post" | Adopt, small |
| Correction as a first-class event (memory) | A wrong learned word stays learned forever | Adopt, small |
| Teach-by-demonstration (memory + plan) | He can show us an app once instead of us exploring it | Adopt, medium |
| Structured hand-over (guardrail + plan) | A login or a challenge is a dead end today | Adopt, small |
| Plan validity check before execution (plan then act) | A plan built on a misread screen fails at step two | Already in; extend to the whole plan |
| OCR before vision (perception ladder) | Unlabelled buttons on canvas screens | Test, small |
| On-device vision grounding | The same gap, more completely | Hold; unmeasured and over budget |
| Tree search, multi-agent, self-critique | Nothing that matters to him | Reject |

## Part 3 — Experiments worth running, and the test that proves each one

Nothing enters on the strength of sounding modern. Each row states what changes, the measure, the pass
condition, and what we revert to if it fails.

**E1 — Every stored route carries a checkable step.** Measure: share of stored routes whose every step has an
id or a "must disappear" condition, and the number of walks that report success while the screen was
byte-identical. Pass: 100% of routes checkable, zero silent successes. Revert: none needed; this is a floor.

**E2 — Per-app tips against the flat frequency table.** Change: a per-app tip layer above the habits. Measure:
accuracy on the pinned regression set (77/80) and the 185 hand-written sentences, plus the rate at which the
app asks him to repeat a sentence for a given app. Pass: no loss on the pinned set, and the repeat-rate drops.
Revert: keep the table, drop the tips.

**E3 — A correction stays corrected.** Change: a correction writes a first-class event and lowers confidence in
the old mapping instead of overwriting it. Measure: after one correction, 50 fresh utterances must not use the
wrong mapping; and a correction must never remove an ethics refusal. Pass: both hold, with a test that fails if
the ethics layer becomes reachable by a correction. Revert: the correction path, not the ethics layer.

**E4 — One line per step for compound requests.** Change: a short note after each step, kept in session state.
Measure: 20 two-part requests ("open WhatsApp, then message Samer") completed without asking twice, with no
increase in wrong-recipient rate. Pass: completion up, recipient errors flat or down. Revert: drop the notes.

**E5 — A hand-over outcome that resumes.** Change: an unreadable or unexpected screen produces "you do this
part, I will wait", and the walk resumes when the screen comes back. Measure: 10 simulated stops, all produce a
hand-over rather than a failure, and all resume. Pass: 10/10. Revert: the message only.

**E6 — OCR on screens the tree cannot describe.** Change: read visible text from the image when the tree has no
labels. Measure: on 10 real unlabelled screens, how many pressable targets get a usable label, and how many
wrong-target presses the confirmation refuses. Pass: labels recovered for a majority, zero presses that fail
the target check. Revert: the OCR path.

**E7 — The time and heat budget, measured on his phone.** Measure: p50 and p95 of the model path against the
120 ms budget and the two-second target, plus the phone's own thermal state line. Pass: p95 within budget, no
thermal fallback during a normal session. Revert: the threshold, not the model.

**E8 — What the cloud would have bought, measured without letting it act.** Change: none in the product. Run
the same 30 requests through a hosted model offline, compare its plan to ours, and record the cases where it
succeeds and we refuse. Pass: the comparison produces a list of concrete cases, which then become either an
exploration target or a teach-by-demonstration case. Revert: nothing, because nothing acts.

## Part 4 — What sounds modern and is wrong for this user

Said plainly, because these will come back in every review:

* **Autonomy.** "Let it act after three successes" is the standard advice and it is wrong here. He asked for a
  press before every action. An assistant that acts alone once has spent trust it cannot earn back.
* **Self-critique loops.** They look like rigor and they double the wait on a phone.
* **Multi-agent.** It reads like engineering maturity and it is three network calls for one function call.
* **Tree search.** Impressive on benchmarks, and unusable when the action cannot be undone.
* **Vision-first.** The right answer for a computer with a GPU and a network; the wrong answer at 200 MB.
* **Long reasoning traces in the prompt.** They cost tokens and seconds and do not make a small classifier
  more accurate.
* **Bigger memory.** More memory without a correction path and a boundary between shareable and private makes
  the product worse, not smarter.

## Caveats

Pattern names here are descriptive, not citations. Costs are stated as ratios between patterns, not as
measurements on his phone; the only measured numbers are the ones already in MODEL and AUDIT. Nothing in this
document was executed.

## خلاصة بالعربي

الوكلاء بيشتغلوا بطرق معروفة: قرار واحد، أو خطة وبعدين تنفيذ، أو خطوة ونشوف اللي حصل، أو مراجعة، أو بحث في
احتمالات، أو ذاكرة من اللي حصل قبل كده، أو أدوات جاهزة، أو طبقات حماية.

إحنا بنعمل أغلبها بالفعل: الخطة، والتأكد بعد كل خطوة، والذاكرة، والأدوات، والحماية. واللي مش بنعمله بنرفضه
لسبب واحد واضح: كل حاجة محتاجة نت أو موديل كبير، وإحنا لازم نشتغل من غير نت وعلى تليفون عادي، وكل حركة
محتاجة موافقته.

فاللي جاي مش أفكار جديدة من بره، ده أربع تجارب صغيرة كل واحدة ليها اختبار بيقول نجحت ولا فشلت، ولو فشلت
بنرجع زي ما كنا.
