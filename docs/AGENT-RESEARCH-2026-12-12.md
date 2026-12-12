# The research document: what the literature actually established, and what survives our constraints

Dated 2026-12-12. Revised the same day: Part 5 (the principles of inference) and Part 6 (the confidence
system) were added at the owner's request. Companion to AGENT-DIGEST-2026-12-12.md,
AGENT-METHODS-2026-12-12.md and MODEL-PRINCIPLES-2026-12-12.md.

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

| what the literature says works | needs | survives offline, 200 MB, an Oppo A1k (Android 9, 3 GB), Egyptian Arabic, confirmation? |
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

## Part 5 — The principles of inference: deduction, abduction, induction, and when to ask

How a system gets from an incomplete sentence and a partial screen to a decision, and which of those moves are
safe when the person receiving the answer cannot check it.

Start with our own finding, from today's log: the sentences the model should be least sure about came back with
the highest confidence. That is not a quirk of our classifier. It is the calibration problem, and it is the
reason this part exists: the question is never "how accurate is the model" but "does the model know when it
does not know, and does the rest of the system act on that knowledge".

### 5.1 Deduction from constraints — what must be true

**The principle.** Given the plan, the front package and the node tree, most of the answer is already fixed. A
tap target must be a node that exists, is visible, sits inside the front app, and can receive a tap. A request
must carry a verb the target app can perform. Deriving those is deduction, and its conclusion is certain given
its premises — which means when the premises are complete, no probability is needed at all.

**What it needs, and what it costs.** A complete, checkable model of the constraints. The cost is in writing
the constraint set once; at run time it is arithmetic over a tree we already hold.

**Literature.** Plan recognition as planning (Ramírez & Geffner, 2016, arXiv:1605.05807) shows that recognising
a goal from partial actions is equivalent to planning, and that recognising from a grammar is *parsing with
missing tokens* — which is precisely our problem, a sentence with words missing. Constrained decoding (Willard
& Louf, 2023, arXiv:2307.09702) is deduction inside generation: a grammar makes the impossible outputs
unreachable. LLM+P (Liu et al., 2023, arXiv:2304.11477) delegates the deduction to a classical planner and keeps
the model for translation only. Affordance filtering (SayCan, 2022) is the same move applied to what the body can
do.

**Failure mode for a user who cannot check.** A wrong premise. Deduction never returns "probably": if the
constraint model says a node is tappable and it is not, the answer is confidently wrong and there is no
uncertainty left to catch it. Audit findings S2 and S8 were wrong premises, not wrong reasoning.

**Verdict: we already do this, and it is our strongest layer.** Add: write the premises down as an explicit
list (front package, node kind, visibility, screen signature) so that a missing premise is visible in the code
rather than implicit in it.

### 5.2 Abduction — the best explanation for a partial observation

**The principle.** Infer the most plausible cause for what we see: "this looks like the share sheet, so the
story icon is the one I want". It is the only one of these inferences that *adds* facts the evidence does not
contain, which is exactly why it is the one that invents things.

**What it needs, and what it costs.** A prior over explanations, which in practice means world knowledge about
apps and screens. A 98 KB classifier has no such priors; it has frequencies. That is the honest cost: abduction
is where a small offline model is weakest, and where a large hosted model is strongest.

**Literature.** AbductionBench (2026, arXiv:2611.10705) separates abduction into generating an explanation,
discriminating between competing hypotheses, revising as evidence arrives, and deciding what evidence to seek
next — and notes that being good at one of those says little about the others.

**Failure mode for a user who cannot check.** Plausible-but-wrong. He cannot tell a plausible explanation from
a true one, and the confirmation screen makes it worse, because a confident sentence next to a real button
looks like verification. Abduction is the single most dangerous principle to expose to him unconfirmed.

**Verdict: we do it in one narrow, safe place** — resolving which app he meant when the name is partial — and
there its conclusion is checked against a fact we hold (the installed app list, his contacts). Add: allow
abduction only where its output can be checked against something we know. **Would hurt him:** abduction about
what a screen *means* when the tree has no labels. That is the vision-model gap, and a wrong guess there cannot
be undone by any check we have.

### 5.3 Induction and case-based reasoning — generalising from his past runs

**The principle.** Reuse the solution to a similar past problem. The classical frame is retrieve, reuse, revise,
retain (Aamodt & Plaza, 1994, AI Communications). In agents it is ExpeL, Agent Workflow Memory and AutoDroid,
already cited above.

**What it needs, and what it costs.** A similarity measure, a store, and — the part everyone forgets — a
validity check. Retrieval is nearly free; the risk is free too, which is the problem.

**Literature.** Concept drift (Gama et al., 2014, ACM Computing Surveys) is the systematic treatment of the
failure: the world changes, the stored solution does not, and performance decays without any error being
raised.

**Failure mode for a user who cannot check.** Invalidation. Labels survive app updates while their meaning
changes, so a route stays syntactically valid and becomes semantically wrong. Induction is the principle that
turns one mistake into a policy.

**Verdict: we already do it, crudely** — habits, routes and the screen map. Add: the invalidation preconditions
of rules 3 and 5 in the digest, confidence that *decays* rather than being silently overwritten, and a
correction as a first-class event. Unguarded, this one would hurt him more than abduction, because it repeats.

### 5.4 Probabilistic weighting and decision thresholds

**The principle.** Rank the hypotheses by probability, then decide with a threshold chosen from the *costs* of
being wrong, not from the model's default.

**Literature.** Modern neural networks are systematically overconfident, and their scores are not
probabilities (Guo et al., 2017, arXiv:1706.04599). Selective classification turns this into a decision: choose
a risk level and reject whatever falls below it, with the risk met with high probability (Geifman & El-Yaniv,
2017, arXiv:1705.08500). Conformal prediction gives a distribution-free guarantee: from finitely many examples
you can build a set that contains the truth with a chosen probability, and the set gets larger on inputs the
model finds hard (Angelopoulos & Bates, 2021, arXiv:2107.07511).

**Our finding, read through this.** The unclear sentences came back the most confident, so overall accuracy is
the wrong number to report. The number that matters is **accuracy per confidence bucket**, and the threshold
must be set so that the wrong answers fall into the refuse bucket. That is a table and a sorted list of scores,
not a model: kilobytes.

**What it needs, and what it costs.** Labelled data per bucket (we have the 185 sentences and the pinned 77/80),
and a cost model. A refusal costs him one repeat. A wrong send costs him trust he does not get back. Those are
not equal, so the threshold must not be set as if they were.

**Failure mode for a user who cannot check.** A threshold tuned on a test set that does not look like his
speech, and a threshold tuned to maximise coverage, which quietly raises the number of wrong actions while the
reported accuracy improves.

**Verdict: we do a fixed version (0.55).** Add three cheap things: report accuracy per confidence decile, set
the threshold from the cost asymmetry rather than from the best overall score, and use a conformal-style rule —
pick the threshold so that at most a chosen small share of *accepted* answers is wrong on the pinned set, and
re-measure whenever the model changes. This is the most concrete improvement in this whole part, and it answers
today's finding directly.

### 5.5 Ambiguity and the value of asking

**The principle.** A question is worth asking when its expected value exceeds its cost. The formal version is
the expected value of perfect information: the expected gain in decision quality from knowing the answer
(Howard, 1966, IEEE Systems Science and Cybernetics; used to rank clarification questions by Rao & Daumé, 2018,
arXiv:1805.04655). Two rules follow. Ask only when the answer can change the decision. Among the questions that
can, ask the cheapest one that separates the top hypotheses.

**Literature.** CLAM (Kuhn et al., 2023, arXiv:2212.07769) shows that language models rarely ask for
clarification and answer wrongly instead, and that making the asking selective fixes much of it.

**Our case.** The choice set is tiny: two contacts, two apps, two candidate targets. So the best question is the
one that splits the top two, in his words: «قصدك أحمد محمد ولا أحمد علي؟». That is the same disambiguation
recorded in the digest as E-C, now with a reason rather than a preference.

**What it costs.** One turn of his attention, which for an elderly user is the most expensive resource in the
system. So: never ask a question whose answer cannot change the action, and never ask two questions in a row
when one would do.

**Failure mode for a user who cannot check.** Question fatigue. An assistant that asks constantly is as useless
as one that guesses, and a question phrased in technical words is worse than a refusal, because he cannot tell
it apart from a malfunction.

**Verdict: we do it partially** (refusals, and the tie handling from S7). Add: pick the question by expected
value among the top two, cap it at one question per request, and phrase it with the distinguishing part first.

### 5.6 The failure modes, for a user who cannot check the answer

Automation research is unambiguous and uncomfortable here. People use automation they should not (Parasuraman
& Riley, 1997, Human Factors), and adding explanations does not fix it: explanations produced complementary
performance only when the AI alone was already better than the human (Bansal et al., 2021, arXiv:2006.14779),
and some studies found explanations *increased* overreliance. What did reduce overreliance was forcing the
person to engage before accepting the suggestion — a cognitive forcing function (Buçinca et al., 2021,
arXiv:2102.09692).

Read that against our design: a long explanation on the confirmation screen does not make him safer. A distinct
press, with the consequence in one short line, is the forcing function. That is an argument for the
confirmation we already have, and an argument against making it wordier.

One line each, because they are easy to confuse:

* **Deduction** fails on a wrong premise and looks certain.
* **Abduction** invents and looks plausible.
* **Induction** repeats and looks experienced.
* **A threshold** fails silently and looks confident.
* **Asking** fails by exhaustion and looks careful.

### 5.7 The verdict on the six, in one table

| principle | do we do it? | add | would it hurt him here? |
| --- | --- | --- | --- |
| Deduction from constraints | Yes, and it is our strongest layer | Write the premises down as an explicit list | No |
| Abduction | Only where the answer is checked against a fact we hold | Nothing more | **Yes**, for anything about what a screen means with no labels |
| Induction and case-based reuse | Yes, crudely | Invalidation, decaying confidence, corrections as events | **Yes**, if unguarded: it repeats mistakes |
| Probabilistic thresholds | A fixed 0.55 | Accuracy per confidence bucket, cost-set threshold, conformal rule | No, and it is the cheapest real gain |
| Asking | Partially | Pick the top-two question by expected value, one question maximum | **Yes**, if it becomes chatty |
| Failure mode of each of the five (item 6 of the brief) | Not documented | The five lines above belong in the threat model | — |

In one sentence: **we are strongest exactly where the inference is checkable (deduction), weakest where it is
not (abduction), and blind where the uncertainty is unmeasured (calibration).** The fixes are a premises list,
a bucket table with a cost-set threshold, and one well-chosen question — none of which needs a bigger model.

## Part 6 — The confidence system: a number everywhere, and what it is allowed to decide

Design section, written to be built. It answers the owner's rule — the number decides, not a feeling — for the
whole pipeline rather than for the classifier alone.

### 6.1 Why every decision needs a number

Today one stage carries a number: the classifier's score, with a fixed threshold of 0.55. Everything else —
which app, which contact, which node, whether the step landed, whether a stored route still applies — decides
by rule and reports nothing. So when the app is unsure, it is usually unsure at a stage that cannot say so, and
the score that does exist answers a different question.

The principle: **every stage that can be wrong emits a number between 0 and 1, the evidence that produced it,
and the way it was calibrated.** A stage that cannot produce one says "unknown", and unknown never counts as
confidence. Two things follow, and both are cheap: the app can refuse at the right stage instead of the wrong
one, and every refusal can name the stage that caused it.

### 6.2 The nine decision points

| # | the decision | what the number means | what raises it | what lowers it | how it is measured | how it is calibrated |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Did I hear the sentence right? | probability that the transcript is what he said | agreement between the recogniser's best and second-best hypotheses; a known command word at the end | noise, a long sentence, an unfamiliar name, a very short utterance | replay a fixed set of recordings through the recogniser and compare transcripts to what was said | compare predicted confidence to observed transcript accuracy in buckets; today we have no recordings in his voice, so this number is uncalibrated and must be treated as unknown |
| 2 | Did I understand the intent? | probability that the chosen class is the one he meant | a grammar match, a known verb, a short sentence, agreement between the rule path and the model | two classes close together, a sentence with no verb, a sentence the model has never seen a shape of | accuracy per score bucket on the pinned sets, then on his own log lines | today's finding is exactly this number failing: the unclear sentences come back the most confident, so the score is a score and not a probability. Calibrate before trusting it (Guo et al., 2017) |
| 3 | Is the recipient right? | probability that the resolved contact is the one he meant | the name is a whole segment, only one contact matches, he has used that contact before | two contacts with the same first name, a two-word name, a name that sounds like another, a contact added recently | margin between the top two candidates against a labelled set of names he actually says | count how often the top-two margin is small and he corrects it; that ratio is the calibration |
| 4 | Is the app right? | probability that the resolved app is the one he meant | exact name match, one installed app matches, a popular app, he has opened it before | a name that matches two installed apps, an app not installed, a Lite and a full variant both installed | same margin method, against the installed list | resolve by what is installed, never by a list; measure the false-resolve rate on the app list we now hold |
| 5 | Is this the right node? | probability that this screen element is the one the step means | the label matches the sentence, the node is a navigable control, its id tail matches the stored route, the node is the only candidate | several equal candidates, an unlabelled icon, a label that shares only a common word with the sentence | scored candidates against the confirmation he actually approves, plus every refusal the audit can force | the number is the gap between the best and second-best candidate, normalised; calibrate against outcomes (did the next screen become what the step promised) |
| 6 | Did the step land? | not a probability: a verdict | the typed postcondition from rule 3 of the digest was met | nothing checkable, or a screen that changed for an unrelated reason | every step records verified / failed / unverified with the evidence used | it is not calibrated, it is falsified: a false "verified" is a bug, and the typed verifiers exist so that it cannot be reported |
| 7 | Does the stored route still apply? | probability that the route's preconditions still hold | same package, same app version, same screen signature, same node properties, the last runs landed | an app update, a changed signature, a node id gone, a failed run, a long time since the last success | compare preconditions against the live screen before every use | decay on evidence, not on opinion: version change, signature change, and each failed run move this number down by a stated amount |
| 8 | Is the contact's number current? | probability that calling this number reaches the person | a call or message succeeded recently, the number came from the phone's own contact store, it is the only number | several numbers for the same person, no recent successful contact, a number edited recently | last successful contact, time since, and how many numbers the contact has | we cannot verify a number's currency offline; this number is a proxy and must be labelled as one in the log, never presented to him as certainty |
| 9 | Is the plan still what he asked? | probability that the plan's steps serve his sentence | every step's label shares a word with the sentence, the plan ends at his ask, the target app is the one named | a step with no overlap, a plan longer than the sentence, a step past the ask | the overlap test we already have, measured per step | it can only refuse, never approve; treat it as a veto and not as a score |

### 6.3 Combining the numbers: act, ask, or refuse

**The wrong way is to average them.** A high understanding score of 0.97 next to a low target score of 0.35
averages to 0.66, which reads as acceptable, and the action is wrong. Averaging assumes the stages are
interchangeable and independent; they are neither. They are a chain, and a mistake anywhere ends the same way:
he says one thing and the phone does another. Averaging is worse than not combining at all for three reasons: it
manufactures confidence out of one strong number, it hides which stage failed so the correction cannot be
targeted, and it makes the result unfalsifiable, because no single threshold can then be validated against real
outcomes.

**The right way has four parts.**

1. **Each stage is gated against its own threshold.** A stage that fails its own gate cannot be rescued by
   another stage's confidence.
2. **The chain takes the weakest link.** The plan's confidence is the minimum over the stages it used, not a
   product and not a mean. The minimum is conservative, explainable in one sentence, and it names the culprit.
3. **Severity sets how much the weakest link is allowed to decide** (severity from rule 5.3 of the digest:
   read-only, reversible-local, external-irreversible).
4. **Unknown is not a number.** A stage with no calibrated value (today: the recogniser in his voice) makes the
   chain's weakest link unknown, and unknown behaves like the lowest band.

| weakest link | read-only action | reversible-local | external-irreversible |
| --- | --- | --- | --- |
| all stages above their act threshold | act | act | act, with the consequence confirmation of rule 2 |
| any stage in the ask band | act, log the doubt | ask the one question that separates the top two | ask the one question, then confirm the consequence |
| any stage below the refuse band | refuse, say which stage, offer the alternative | refuse and ask | refuse, say which stage, change nothing |
| landing unverified | stop and say so | stop and say so | stop and say so |

### 6.4 How a number decays

A number without a date is a lie with a decimal point. Every stored number carries the evidence that produced
it and a decay rule, and the decay is visible rather than silent.

| what decays | trigger | how fast | what he sees |
| --- | --- | --- | --- |
| a stored route | app version change | to the ask band immediately, then out after one unverified run | the confirmation says the app changed, and asks again |
| a stored route | a failed run | down one band per failure | the log records it; after two, the route is offered as a question, not a plan |
| a stored route | nothing happening | slow, by age | nothing until it matters, then the log says the route is old |
| a name resolution | the contact list changed | to the ask band | he is asked which of the two he means |
| a screen signature | package version change | invalid | the map entry is marked stale and re-explored |
| the classifier's calibration | model file changed | invalid, re-measure | nothing visible; the log shows the recalibration date |
| the contact-number proxy | time since last successful contact | slow decline, never below the ask band for a call | the log marks it as a proxy |

The rule that makes decay honest: **nothing resets to zero and nothing stays at one.** A decayed number keeps
its history, and the app shows the decay where it affects his decision, not only in a log he will never read.

### 6.5 The one rule he set: the number decides, not a feeling

So every threshold is a row in a table, and a row is incomplete without five fields: the value, the two errors
it trades against each other, the measured rate of each, the set and date it was measured on, and the condition
that would make us revert. A threshold may not be changed without a new row; a model change invalidates the
rows that depend on it.

| threshold | false accept costs | false refuse costs | where it must sit |
| --- | --- | --- | --- |
| understanding | a wrong command executed | he repeats the sentence | where false accepts are near zero even at a high refusal rate |
| recipient | a message to the wrong person | one question | same: near-zero false accepts, because this is the mistake he cannot take back |
| node | a wrong tap on a real screen | a refusal he can hear | near-zero false accepts; refusals are cheap and can be spoken kindly |
| recogniser | a wrong transcript drives the whole chain | «قولها تاني» | where a wrong transcript almost never passes; today this number is unknown and should be treated as the lowest band |

This is the classic error-and-reject tradeoff (Chow, 1970, "On optimum recognition error and reject tradeoff",
IEEE Transactions on Information Theory) and the selective-prediction frame in modern form (Geifman & El-Yaniv,
2017): choose the risk you are willing to accept, then reject whatever falls below it. Conformal prediction adds
the guarantee that makes it checkable with finitely many examples (Angelopoulos & Bates, 2021). Where the score
is not a probability yet, calibrate it first — temperature scaling and its relatives are the standard tools
(Guo et al., 2017; Platt, 1999, "Probabilistic Outputs for Support Vector Machines").

### 6.6 What we can do today with kilobytes, and what needs data we do not have

**Today, without new data:**

* Emit the numbers we already compute: classifier score, top-two margin for the recipient, the app and the
  node, and the landing verdict. Store them per stage with a timestamp.
* Take the minimum, gate per stage, and log the weakest link with every decision.
* Bucket the pinned sets by score and report accuracy per bucket — a script, not a feature.
* Add decay stamps: app version, screen signature, last successful run, contact last used.
* Cap questions at one per request, chosen to split the top two.

**Needs data we do not have yet:**

* Calibrated recogniser confidence in his voice. We have no recordings, so this stage stays "unknown" and the
  chain must treat it as the lowest band rather than as 1.0.
* Real outcome labels per stage — did the tap land, did he correct the name — which only a device run produces.
* The cost table's numbers: how many repeats before he gives up, and which mistakes he considers serious. That
  is a question for him, not a measurement.
* Contact-number currency, which no offline system can know; it stays a labelled proxy.

**The smallest version worth building.** Three numbers (understanding, target, landing), the minimum, two
thresholds each with a measured row, and a log line that names the weakest link. That is perhaps two hundred
lines and it turns today's one number into a system that can say where it is unsure.

## Caveats

Numbers here are the papers' own reported figures, read from their abstracts and, where the abstract was
silent, described without a figure rather than guessed. In Part 5 every citation was checked the same way:
title, year and arXiv identifier confirmed on the abstract page before it was used, and the calibration and
selective-classification figures are the papers' claims, not measurements of ours. None of it was reproduced by us. Two claims are ours
and not the literature's: that our actions are irreversible (so search is out), and that a refusal is
preferable to a guess for this user (so autonomy is out). Where a paper's conditions include a benchmark with
human-collected demonstrations, that condition is named, because it is the part we would have to pay for.

## خلاصة بالعربي

قرأنا الأبحاث اللي بنيت عليها كل هذه الأنظمة. أهم حاجة فيها: إن أكبر تحسّن بيجي من موديل «بيشوف الشاشة» —
وده مش ممكن عندنا في ٢٠٠ ميجا. وتاني أكبر تحسّن بيجي من حاجتين بنقدر نعملهم ببلاش: إننا نتذكر اللي عملناه
قبل كده ونستخدمه، وإننا نتأكد بعد كل خطوة إنها حصلت فعلًا.

فاللي هنعمله تلات تجارب صغيرة: مسار بيتحفظ بعد ما ينجح تلات مرات، وفحص قبل أي ضغطة إن العنصر فعلًا هو الصح،
واختبارات على التليفون بتتأكد من آخر الشاشة. كل واحدة ليها رقم لازم تتحسنه، ولو الرقم ما اتحسنش بنرجع زي ما كنا.

وفيه جزء جديد عن إزاي النظام يستنتج. فيه حاجات بتتعرّف بالعقل من غير تخمين، زي: العنصر ده موجود جوه البرنامج
اللي قدامنا ولا لأ. وفيه حاجات بتخمين، زي: الشاشة دي معناها إيه، ودي أخطر واحدة، وعشان كده مش بنستخدمها إلا
لو التخمين بيتأكد من حاجة إحنا عارفينها. وفيه حاجات بتتعلم من اللي عملناه قبل كده، ودي محتاجة نتأكد إنها لسه
صح، لأن البرامج بتتغير والكلام بيفضل زي ما هو.

وأهم حاجة طلعت من الجزء ده: إن الموديل بيكون واثق في نفسه أكتر ما هو صح. فمش هنقيس «نسبة الدقة» وبس، هنقيس
الدقة في كل درجة ثقة، ونخلي الحد يختار «مش متأكد» بدل ما يخمّن، ونسأل سؤال واحد بس وقت الحاجة.

وفيه جزء كمان عن «الرقم»: كل مكان في البرنامج بياخد قرار ممكن يغلط، لازم يطلع رقم بيقول هو واثق قد إيه، والرقم
ده بيتقاس ويتظبط، مش إحساس. ومهم جدًا: الأرقام ما تتجمعش بالمتوسط، لأن رقم عالي في الفهم ورقم واطي في العنصر
لو اتوسطوا يطلعوا رقم يبان مطمن وهو غلط. القرار بياخد أضعف حلقة، ومعه نوع الحركة: لو الحركة مالهاش رجعة،
أضعف حلقة لازم تكون عالية جدًا. وكل رقم ليه تاريخ: لما البرنامج يتحدّث أو مسار يفشل، الرقم بينزل بشكل ظاهر،
مش بيتصفّر في السر.
