# The research document: what the literature actually established, and what survives our constraints

Dated 2026-12-12. Companion to AGENT-DIGEST-2026-12-12.md and AGENT-METHODS-2026-12-12.md.

The digest read the open projects; the methods document described how agents think; this one goes to the
papers behind both, in our own words, and filters them against what we actually have: a phone, no network, a
200 MB model ceiling, Egyptian Arabic, an elderly user, and a press before every action. Each entry states the
method, what it measured, and the conditions it needed. Nothing is copied, including no abstract text. Papers
are cited by title and year, with the arXiv identifier so a reader can find the paper itself.

One rule governs the whole document, and it is his rule: something enters our agent only if it moves a number
we already measure. Our numbers today are these — accuracy on the pinned 77/80 regression set and the 185
hand-written sentences; the elderly, self-correction and dialect figures; the ethics layer's 30/30 refusals
with 0/30 false refusals; latency against the 120 ms budget and the two-second target; the count of audit
findings held by a test; the ask-again rate; and the count of claims in the repo that have never run on a
phone. A paper that cannot move one of those is described and set aside.

## Part 1 — The papers

### Planning and acting in a loop

**ReAct: Synergizing Reasoning and Acting in Language Models — Yao et al., 2022 (arXiv:2210.03629).**
Method: interleave a reasoning trace with an action, so each step's thought can update the plan and each
action brings back an observation to think about.
Measured: better results than reasoning-only or acting-only baselines on interactive benchmarks (question
answering, web shopping, an embodied text game), plus a human-visible trace of why each action happened.
Conditions: a large model, an environment it can query repeatedly, and a per-step budget of one model call.
For us: the loop itself is the wrong shape (it needs a network call per step), but its *trace* is the right
shape. We already print the reason for a step; the lesson is that the trace must be part of the data, not a
log line written after the fact.

**Do As I Can, Not As I Say: Grounding Language in Robotic Affordances — Ahn et al., 2022 (arXiv:2204.01691).**
Method: a language model proposes actions, and a separate scorer, trained on the robot's own capabilities,
scores which proposed actions are actually possible here. The model's words are constrained by what the body
can do.
Measured: long-horizon instruction following on a real robot, with the affordance scorer as the thing that
turned plausible plans into executable ones.
Conditions: a learned affordance function per environment, and a large model for the proposals.
For us: this is the most transferable idea in the whole literature. Replace "can the robot do this" with "does
this node afford this action": is it a navigable control, in the expected package, matching the step's
promised outcome. We have pieces of it; the paper says to make the affordance check a separate scored step,
not a condition buried in the tap.

**Reflexion: Language Agents with Verbal Reinforcement Learning — Shinn et al., 2023 (arXiv:2303.11366).**
Method: after a failed attempt, the agent writes a short reflection on what went wrong, keeps it in an episodic
memory, and reads it before the next attempt. No weight updates.
Measured: 91% pass@1 on HumanEval against 80% for the same base model without the reflection loop, and
improvements on decision-making and reasoning tasks.
Conditions: repeated attempts at the same task, a feedback signal that says pass or fail, and a large model to
write a useful reflection.
For us: the shape (write down what happened, read it next time) is cheap and offline. The paper's version needs
a retry budget and a big model. Ours should be one line, written by rules, not by a model.

### Reflection and self-critique

**Self-Refine: Iterative Refinement with Self-Feedback — Madaan et al., 2023 (arXiv:2303.17651).**
Method: one model generates, then critiques its own output, then rewrites it, repeatedly.
Measured: across seven tasks, outputs were preferred by humans and automatic metrics over the same model's
one-shot output.
Conditions: several model calls per answer, and tasks where a wrong answer can be improved without new
information (writing, dialog, some reasoning).
For us: it is a token-and-latency multiplier with no external evidence. Where we can have evidence — the screen
after the tap — we already do better with a predicate. Rejected for us, and worth saying in any review that
this is the pattern people reach for first.

### Tree search over actions

**Tree of Thoughts — Yao et al., 2023 (arXiv:2305.10601).**
Method: expand several candidate "thoughts", evaluate them, look ahead and backtrack.
Measured: on Game of 24, 74% solved against 4% for chain-of-thought with the same model; similar jumps on two
other planning tasks.
Conditions: a task with cheap evaluation and no irreversible actions, many model calls per problem, and a big
model to evaluate branches.
For us: the number is real and irrelevant. Our actions cannot be undone — a sent message stays sent — and a
search would multiply latency past any budget an elderly user will tolerate. Rejected.

**Language Agent Tree Search — Zhou et al., 2023 (arXiv:2310.04406).**
Method: Monte Carlo tree search wrapped around a language agent, with a model-scored value function and
self-reflection at each node.
Measured: 92.7% pass@1 on HumanEval with GPT-4, and web-shopping scores comparable to fine-tuning.
Conditions: many rollouts per task, a simulator or resettable environment, and a large model for both the value
function and the reflection.
For us: same verdict as ToT, and worth naming once: any method whose gain comes from trying many paths assumes
the first path can be abandoned. Ours cannot.

### Tool use

**Toolformer: Language Models Can Teach Themselves to Use Tools — Schick et al., 2023 (arXiv:2302.04761).**
Method: the model learns when to call an API (calculator, search, translation, calendar) and how to fold the
result back into its answer, trained on its own generated calls.
Measured: better zero-shot performance on tasks where a tool beats the model's own arithmetic or recall.
Conditions: a model large enough to decide when a tool helps, and a training pipeline with tool demonstrations.
For us: the conclusion we already act on — arithmetic, time, timers and notes belong to deterministic functions,
never to a language model. The training half is out of reach; the discipline is not.

### Memory and experience reuse

**Voyager: An Open-Ended Embodied Agent with Large Language Models — Wang et al., 2023 (arXiv:2305.16291).**
Method: three parts — an automatic curriculum, a growing library of executable skills, and an iterative
improvement loop that uses environment feedback and execution errors.
Measured: faster progress and broader exploration than baselines in Minecraft, with the skill library credited
for the compounding.
Conditions: GPT-4 calls in a loop, an environment with a cheap error signal, and a task where exploration is
free.
For us: the skill library is the idea; the curriculum is not. Our equivalent is the route store, and the paper's
contribution is that stored routines should be *composable and named*, not a pile of coordinates.

**ExpeL: LLM Agents Are Experiential Learners — Zhao et al., 2023 (arXiv:2308.10144).**
Method: gather experience across tasks, then extract natural-language insights from successes and failures, and
use those insights at inference instead of updating weights.
Measured: improvement over the same model without the extracted insights, across decision-making benchmarks.
Conditions: a set of training tasks, and a large model to write the insights.
For us: the tips layer. The key detail is that insights are extracted from *both* successes and failures, which
is the correction path we are missing.

**Agent Workflow Memory — Wang et al., 2024 (arXiv:2409.07429).**
Method: induce reusable workflows (sub-routines) from past trajectories, then offer the relevant one as a hint
for a new task, offline or on the fly.
Measured: +24.6% relative success on Mind2Web and +51.1% on WebArena, with fewer steps on the solved tasks;
still ahead by 8.9 to 14.0 points when the test tasks differ from the training distribution.
Conditions: a model to induce and apply the workflow; the benchmarks are web navigation.
For us: the closest paper to what our route store is trying to be, and the numbers say the gain grows exactly
where we live — when the next request is not identical to the stored one. It argues for storing workflows by
*intent and element labels*, not by screen coordinates.

**AutoDroid: LLM-powered Task Automation in Android — Wen et al., 2023 (arXiv:2308.15272).**
Method: static analysis of an app plus a learned UI transition memory, so the model is asked only about states
it has not seen; a query optimiser trims what is sent.
Measured: 90.9% action accuracy and 71.3% task success on a 158-task benchmark, beating GPT-4-driven baselines
by 36.4% and 39.7% on those two measures.
Conditions: an analysis pass per app version, and a model (they report both hosted GPT and an on-device Vicuna).
For us: the most useful paper for our architecture. It says the memory does the heavy lifting and the model is
the fallback, which is our design, and it says a memory-augmented system beats a bigger model on the same
benchmark. That is the argument for investing in the map and the route store instead of in a bigger model.

### Grounding a target on a screen

**Set-of-Mark Prompting — Yang et al., 2023 (arXiv:2310.11441).**
Method: segment the image, overlay numbered marks on regions, and let the model answer with a number.
Measured: large gains in zero-shot visual grounding for a general vision model, including beating a
fine-tuned referring-segmentation model on one benchmark.
Conditions: a segmentation model, a vision model, and an image.
For us: this is the ancestor of every "element handle" format in the open projects, and it is the reason our
confirmation screen should show a handle rather than a sentence. We take the idea and none of the machinery.

**SeeClick — Cheng et al., 2024 (arXiv:2401.10935).** GUI grounding pre-training from screenshots, plus
ScreenSpot, the first cross-platform grounding benchmark; it reports that better grounding correlates with
better downstream agent performance. **OmniParser — Lu et al., 2024 (arXiv:2408.00203).** Parses a screenshot
into interactable icons and captioned text so a vision model can act on regions. **OS-Atlas — Wu et al., 2024
(arXiv:2410.23218).** A cross-platform action model trained on a synthesised corpus of over 13 million GUI
elements. **UGround — Gou et al., 2024 (arXiv:2410.05243).** A pure-vision grounding model that reports up to
20% absolute improvement over prior grounding models, and argues text representations (HTML, accessibility
trees) are noisy and incomplete compared with pixels. **UI-TARS — Qin et al., 2025 (arXiv:2501.12326).** An
end-to-end screenshot-to-action model reporting 46.6 on AndroidWorld against GPT-4o's 34.5, and 24.6 on
OSWorld.
Conditions for all five: a vision-language model of one to seventy billion parameters, a GPU for training, and
inference at hundreds of megabytes to tens of gigabytes.
For us: this is the one category where the literature is unambiguous and we still cannot follow it. Every one
of these needs a model far past our ceiling. What survives is the *handle* idea, and the honest concession that
a screen with no accessibility text is our weak point.

### Mobile agents end to end

**AppAgent — Zhang et al., 2023 (arXiv:2312.13771).** An agent that explores an app or watches a human
demonstration and writes a knowledge base of elements, then acts from it; tested on 50 tasks across 10 apps,
with a vision model.
**Mobile-Agent-v2 — Wang et al., 2024 (arXiv:2406.01014).** Splits the work into planning, decision and
reflection agents to fight the two navigation problems (where am I in the task, and where is the content I
need), and measures the gain from the split.
For us: AppAgent gives teach-by-demonstration; Mobile-Agent-v2 gives the warning that the three roles exist to
manage a long, image-heavy prompt — a problem we do not have, because we do not send images.

### Evaluating an agent

**Android in the Wild — Rawles et al., 2023 (arXiv:2307.10088).** 715k human demonstrations, 30k instructions,
four Android versions, eight devices; the first large-scale device-control dataset, and the source of the
"infer the action from how the screen looks" framing.
**AndroidControl — Li et al., 2024 (arXiv:2406.03679).** 15,283 demonstrations over 14,548 tasks and 833 apps,
with both high-level and low-level instructions, built to measure in-domain and out-of-domain behaviour.
**AndroidWorld — Rawles et al., 2024 (arXiv:2405.14573).** 116 programmatic tasks across 20 real apps, each with
a reward signal computed from device state; the best baseline completed 30.6% of them.
**WebArena — Zhou et al., 2023 (arXiv:2307.13854)** and **Mind2Web — Deng et al., 2023 (arXiv:2306.06070)**
(2,000+ tasks, 137 sites, 31 domains) established the same discipline for the web: real environments, tasks with
machine-checkable end states.
For us: the evaluation discipline is the part we can use today, and it is free. A task is a sentence plus a
checker that reads the device state. We have zero of those and it shows: every claim in the repo is compile,
JVM tests and source guards.

## Part 2 — The honest filter

| what the literature says works | needs | survives offline, 200 MB, a Redmi 13, Egyptian Arabic, confirmation? |
| --- | --- | --- |
| Interleaved reason-and-act loops (ReAct) | a model call per step | No. A network call per step contradicts the product. Its trace survives as data. |
| Affordance-constrained proposals (SayCan) | a scorer per environment | Yes, in our form: a rule-based affordance check per candidate node. This is the highest-value survivor. |
| Verbal reflection with episodic memory (Reflexion, ExpeL) | retries, a large model to write the reflection | Partly: one-line notes written by rules survive; model-written reflections do not. |
| Self-critique loops (Self-Refine) | several model calls | No. Replaced by evidence: the predicate on the screen. |
| Tree search (ToT, LATS) | resettable actions, many rollouts | No, and it would be unsafe: our actions are irreversible. |
| Tool use (Toolformer) | a model that can choose tools | Yes, for the deterministic half: calculator, clock, timers, notes. We already do this. |
| Skill and workflow libraries (Voyager, AWM) | a model to induce them | The storage and the retrieval survive and are cheap; the induction can be done by rules over verified walks. AWM's numbers (+24.6%/+51.1%) are the reason to try. |
| UI transition memory (AutoDroid) | per-app analysis, a fallback model | Yes. It is our architecture already, and the paper is the evidence that memory beats a bigger model. |
| Visual grounding models (SeeClick, OmniParser, OS-Atlas, UGround, UI-TARS) | 1B-72B parameters, GPU | No. Every one is past the ceiling. The handle idea survives. |
| Task suites with checkers (AndroidWorld, WebArena, Mind2Web) | an emulator or a device | Yes, and it is the cheapest thing on this list. |

What that table says, in one line: **the literature's biggest measured gains come from a better grounding
model, and we cannot have one. The second-biggest come from memory and from checking the result of an action,
and both are free.**

## Part 3 — What we actually take, mapped to our own numbers

1. **Affordance before action** (SayCan's shape, our rules). Every candidate node is scored for whether it
   affords the step: a navigable control, the right package in front, matching the step's promised outcome. The
   number it moves: wrong-target presses accepted, and the false-refusal rate.
2. **Workflow memory keyed by intent and label** (AWM's shape, our store). A verified walk becomes a named
   workflow, offered when a similar request arrives. The number it moves: steps and latency on a repeated
   request, with the pinned accuracy flat.
3. **Notes from successes and failures** (ExpeL's shape, our session state). One line per step, and a
   correction that lowers confidence in the old mapping instead of overwriting it. The number it moves:
   ask-again rate, and the "wrong word stays learned forever" defect.
4. **A task plus a checker** (AndroidWorld's shape, our harness). The number it moves: findings caught before he
   sees a build, and the count of claims in the repo with no device run behind them.

## Part 4 — The experiments, each with the number it must move

**X1 — Workflow induction from his own verified walks.** What changes: after three fully verified walks of the
same intent in the same app, the app stores the walk as a named workflow and offers it next time. The number it
must move: median steps and p50 latency on a repeated request, down by at least half. It fails if the pinned
77/80 or the 185 sentences move down at all, or if wrong-target presses increase. Revert: the workflow store;
the walks stay as they are.

**X2 — An affordance score on every candidate tap.** What changes: the tap decision becomes a scored check over
the candidate set rather than a condition inside the tap. The number it must move: wrong-target presses
accepted, to zero on a labelled set of 50 screens, with false refusals under 5%. It fails if false refusals
climb — an elderly user who is told "no" for a correct request stops trusting the app. Revert: the score, not
the gate.

**X3 — Twelve flows with end-state checkers on the device.** What changes: nothing in the product; the harness
runs the four commands, three refusals, two hand-overs, a wrong-screen stop, and two learned walks, each
asserting the end state. The number it must move: claims in the repo with no device run behind them, from all of
them to none, and audit findings caught before he sees a build. It fails if a flow passes while the app is
visibly broken — which would mean the checker is checking the wrong thing. Revert: the flow.

Order matters: X3 first (it is the floor the other two are measured on), then X2 (it protects the user while X1
adds speed), then X1.

## Caveats

Numbers here are the papers' own reported figures, read from their abstracts and, where the abstract was
silent, described without a figure rather than guessed. None of it was reproduced by us. Two claims are ours
and not the literature's: that our actions are irreversible (so search is out), and that a refusal is
preferable to a guess for this user (so autonomy is out). Where a paper's conditions include a benchmark with
human-collected demonstrations, that condition is named, because it is the part we would have to pay for.

## خلاصة بالعربي

قرأنا الأبحاث اللي بنيت عليها كل هذه الأنظمة. أهم حاجة فيها: إن أكبر تحسّن بيجي من موديل «بيشوف الشاشة» —
وده مش ممكن عندنا في ٢٠٠ ميجا. وتاني أكبر تحسّن بيجي من حاجتين بنقدر نعملهم ببلاش: إننا نتذكر اللي عملناه
قبل كده ونستخدمه، وإننا نتأكد بعد كل خطوة إنها حصلت فعلًا.

فاللي هنعمله تلات تجارب صغيرة: مسار بيتحفظ بعد ما ينجح تلات مرات، وفحص قبل أي ضغطة إن العنصر فعلًا هو الصح،
واختبارات على التليفون بتتأكد من آخر الشاشة. كل واحدة ليها رقم لازم تتحسنه، ولو الرقم ما اتحسنش بنرجع زي ما كنا.
