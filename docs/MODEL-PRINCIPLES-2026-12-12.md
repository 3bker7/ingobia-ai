# Building the model: data, splits, benchmarks, quantisation, and what to measure on a phone

Dated 2026-12-12. Fourth document in the family, after AGENT-DIGEST, AGENT-METHODS and AGENT-RESEARCH.
Written to be read by whoever builds the model, not to be summarised. Citations by title, year and arXiv id;
numbers are the papers' own unless they are ours, and ours are named as ours.

The rule is unchanged: something enters only if it moves a number we already measure. For the model that means
the pinned 77/80 regression floor, the 185 hand-written sentences, the per-set accuracy we report (elderly,
self-correction, dialect), the 120 ms budget and the two-second target. Anything below that cannot move one of
those is not a principle, it is an opinion.

## 1. How the training data is chosen, and how it is split

**The principle: the data is the model.** A classifier cannot learn a construction it has never seen, and it
will confidently get wrong anything the training set quietly excluded. The choice of data is therefore a
decision about which mistakes we are willing to ship.

**What we have.** A generated corpus of about 1.1 million Egyptian and Arabic sentences from our own generator,
plus 185 sentences written by hand, plus the pinned 77/80 set. The generator is the author of most of the data,
which is both the strength (volume, coverage of paraphrases) and the risk: the generator encodes our assumptions
about how he speaks. Every construction the generator never emits is invisible to the model, and every
construction it emits in a shape that mirrors the test set makes the test easier than reality.

**The splitting principle.** A split must differ in something real. Splitting rows at random from one generator
tests the generator, not the task. Useful axes, in order of value for us:

1. **By source:** his sentences against generated ones. We already do this informally (the 185 are separate);
   it must be formal and it must stay untouched.
2. **By template family:** hold out whole families of phrasing, not individual sentences. If a family appears in
   training with one noun and in the test with another, the test measures vocabulary substitution, not
   understanding.
3. **By entity:** hold out app names and contact names. A model that has seen «افتح واتساب» a thousand times
   and «افتح تلجرام» twice will look good on the first and fail on the second.
4. **By length and by dialect:** two-word commands, three-clause commands, MSA-leaning phrasing, and the
   constructions his own corrections revealed.

**Leakage** is the technical name for the failure (Kaufman et al., 2012, "Leakage in Data Mining: Formulation,
Detection, and Avoidance", SIGKDD). Any information in the test set that was available while training is
leakage, including the fact that the same generator wrote both. The practical test: could a person who had only
seen the training set have produced this exact test item? If yes, the item is not testing generalisation.

**Write the dataset down.** Datasheets for Datasets (Gebru et al., 2021, arXiv:1803.09010) is the discipline:
what is in it, how it was collected, what it deliberately excludes, and who is in it. Ours should say in one
page: generated, from these templates, with these dialect markers, excluding these categories, with 185
hand-written sentences appended and never mixed.

**What we do, and what we do badly.** We do have volume and we do have a hand-written set. We do badly at two
things: the split is by row rather than by template family, and the generator that produced the training data
also produced most of the evaluation data. Both make our reported numbers optimistic in a way no amount of
extra training fixes.

## 2. What a held-out set really protects against

**It protects against one thing:** that the model memorised the training rows rather than learning the pattern,
measured on data drawn from the same distribution.

**It does not protect against:**

* **Distribution shift.** His voice, his microphone, a noisy room, a new phrasing. A held-out set from the same
  generator cannot see any of that. Concept drift (Gama et al., 2014, ACM Computing Surveys) is the version of
  this that gets worse over time rather than staying constant.
* **Selection.** The moment a held-out set is used to make a decision, it becomes a validation set. Dwork et
  al. (2015, "The Reusable Holdout", Science) show why repeated adaptive use of one holdout inflates the result,
  and Show Your Work (Dodge et al., 2019, arXiv:1909.03004) makes the practical point: a test score without the
  number of configurations tried is not a result. We have used the 77/80 floor many times today; each use spent
  some of its value.
* **Hidden stratification.** A model can be 95% overall and fail on a subgroup nobody separated out
  (Oakden-Rayner et al., 2020, arXiv:1909.12475). Our subgroup is obvious and we have not measured it: two-word
  names, names that sound alike, and commands with a name and a message in the same sentence.
* **Shortcuts.** Rules that work on the benchmark and fail in the world (Geirhos et al., 2020,
  arXiv:2004.07780). The shortcut we are most exposed to: the last word of the sentence predicting the class,
  which is exactly what our own "last request verb" hybrid rule exploits. It works, and it is a shortcut, so it
  must be measured separately rather than folded into the headline number.

**The rule that follows.** Every model claim must name (a) the set, (b) how many times that set has been used
for a decision, and (c) what it does not cover. A number without those three is a slogan.

**What we do badly.** The pinned set is now a development set. We need a locked set we do not look at, and a
second locked set recorded in his own voice, which we do not have.

## 3. How to read a benchmark without fooling yourself

Five questions, in this order, before believing any number — ours or a paper's:

1. **What exactly is scored?** Exact match on the class? Per-token accuracy? Whether the action was right? Our
   92.67 on the elderly set and 85 on the dialect set are not the same measure if one counts a near-miss as
   wrong and the other does not.
2. **What is the chance baseline?** With 16 classes, guessing is about 6%. With a skewed set, always answering
   the most common class can beat a real model. Always report the majority-class baseline next to the result.
3. **How big is the set?** On 80 items, a two-point difference is noise. The 95% interval around 77/80 is
   roughly 87% to 99%. Two systems that differ by three points on 80 items are indistinguishable, and we should
   stop treating such a difference as a win.
4. **Has the set been used for selection?** If the threshold, the features or the model were chosen by looking
   at it, the number is a training number wearing a test set's clothes.
5. **What does the error look like?** Which classes are confused with which, at what sentence length, with
   which names. A confusion table is worth more than a percentage.

**Reporting discipline** (Dodge et al. 2019 again): report the interval, report the budget (how many variants
were tried), and report per-class. A single accuracy figure on a set we generated is the most misleading number
we currently produce.

## 4. Quantisation: what it buys, what it costs, and where it shows up first

**What it is.** Fewer bits per weight. At 8 bits the loss is usually negligible for large transformers: Int8
matrix multiplication halves memory "while retaining full precision performance" at 175B scale (Dettmers et
al., 2022, arXiv:2208.07339). At 4 bits it needs method: GPTQ quantises layer by layer using a small calibration
set (Frantar et al., 2022, arXiv:2210.17323), and AWQ finds that weights are not equally important — protecting
about 1% of salient weights greatly reduces quantisation error, and it is aimed explicitly at on-device
inference (Lin et al., 2023, arXiv:2306.00978).

**What it costs, and where.** Degradation is not uniform. It appears first on rare tokens, long-tail vocabulary
and fine distinctions — which is precisely what dialect words, misheard names and two-word contact names are.
So the only honest way to judge a quantised build is per-class error on the sets that matter, not a perplexity
figure.

**Our own result, and what it means.** Today we removed 99% of the model's weights and accuracy did not drop.
That is the lottery-ticket observation in miniature (Frankle & Carbin, 2019, arXiv:1803.03635): a small dense
model on a narrow task carries enormous redundancy. It also tells us what our model actually is — closer to a
weighted table than to a deep network — and quantising a table means smaller integers, with the risk moving
from "loss of nuance" to "two entries colliding at the same value". Measure collisions, not bits.

**The rule.** Keep the full-precision model as the reference. Any quantised build must reproduce it class by
class on the pinned sets before it ships, and a disagreement is a bug in the quantisation, not a tie.

## 5. When a small specialised model beats a large general one

**It wins when:** the task is narrow, the label set is closed, the input distribution is stable, the decision
must be fast, and being wrong is detectable. Our case meets all five: 16 classes, a closed command vocabulary,
his voice and a few dozen app names, a 120 ms budget, and a confirmation step that can catch a wrong answer.

**It loses when:** the input is open-ended, the answer needs world knowledge, or the output is free text. That
is why the same model cannot write code, do arithmetic, or answer "what is this on my screen" — and why we
should stop expecting it to.

**The scaling lesson, read backwards.** Chinchilla (Hoffmann et al., 2022, arXiv:2203.15556) trained over 400
models and found that for a fixed compute budget, model size and training tokens should scale together, and that
most models were badly undertrained. Read backwards for us: if the model is tiny, the data should be
disproportionately large. Our 1.1M sentences for a 98 KB model is the right instinct, and the next gain is
likely more and better data, not a bigger model.

**If we ever need soft knowledge rather than rules**, distillation is the route: a small model trained to
imitate a larger one keeps much of the behaviour at a fraction of the size (Hinton et al., 2015,
arXiv:1503.02531), and DistilBERT showed a distilled model can retain most of a large model's performance at
roughly half the parameters (Sanh et al., 2019, arXiv:1910.01108). That is a project, not a tweak, and it needs
the teacher's outputs, which means it needs a cloud step at build time — allowed, as long as nothing at run time
depends on it.

## 6. What evaluation has to measure on a device that answers in a second

**Latency, as percentiles.** p50 and p95, never the mean. A mean of 400 ms with a p95 of three seconds is a bad
assistant that reports a good number. Our budget is 120 ms for the model path and two seconds end to end.

**Sustained behaviour, not one call.** Mobile AI performance depends on the chip, the software stack and how
long the work runs; that is the reason MLPerf Mobile exists as a standard with fixed rules, standard datasets
and quality metrics (Banbury et al., 2021, arXiv:2012.02328). One cold measurement tells us almost nothing about
the tenth utterance.

**Memory as peak, not file size.** Peak resident memory while the app runs, not the size of the model file.

**Cold start.** The first utterance after a reboot, including model load. For an elderly user this is the
difference between "it works" and "it is broken".

**Device accuracy, not desktop accuracy.** The same model on ARM, quantised, may behave differently. Measure the
device's own outputs against the pinned sets.

**What we do, and what we do badly.** We have a 120 ms budget, a two-second target, and log lines with
milliseconds. We do not measure energy, thermal state, cold start, sustained runs, or device-side per-class
accuracy. Every one of those is a gap the first real device session will expose.

## 7. The verdict, in one table

| principle | do we do it? | how badly | the cheap fix |
| --- | --- | --- | --- |
| Data choice and documentation | Volume yes, documentation no | No datasheet; generator assumptions unstated | One page in the repo: what the corpus contains and what it excludes |
| Splitting by source, family and entity | Source only, informally | Row-level split leaks templates into the test set | Re-split by template family and by entity, then re-measure; expect the numbers to fall |
| What a held-out set protects | Understood in principle | The 77/80 floor has been used for decisions, so it is a validation set now | Lock a fresh set, never look at it, and report how many times each set was used |
| Reading a benchmark | Partly | No intervals, no baseline, no confusion table | Report 95% intervals, majority-class baseline, and the top five confusions |
| Quantisation | Barely begun (we pruned 99%) | No per-class comparison against full precision | Keep fp32 as reference; compare class by class after any quantisation |
| Small beats large | Yes, and correctly | We sometimes expect free-text ability from a classifier | State the boundary in the app: arithmetic, code and screen reading are not this model's job |
| Device evaluation | Latency only | No p95 discipline in the reports, no energy, no cold start, no device accuracy | p50/p95 in every report; one sustained ten-minute run on his phone |

## 8. The floor: the weakest useful model, and where we stand against it

He made the point that decides this section: the app has not yet reached the level of even a weak general model,
so arguing about size is premature. He is right that the argument was premature. This part replaces it with a
definition and a measurement.

**The rule this section obeys, in both directions.** No sentence in this document says we are better without a number
beside it, and no sentence says a general model is worse without the same treatment. Where a number does not exist,
the word is "unmeasured" and it appears in the table like any other value. "Unmeasured" is not a compliment and it
is not a defence; it is a debt with a name.

### 8.1 What "the weakest useful model" means for this product, with pass numbers

The floor is not a benchmark score. It is the smallest set of things a person could hand this app and still call it
useful, measured on his sentences, on his phone, on the four flows. Below the floor the app is a demo; at the floor
it is worth his mother's time.

| # | capability | how it is measured | floor (pass number) | our number today | status |
| --- | --- | --- | --- | --- | --- |
| 1 | Understands an Egyptian command across the dialect range | exact intent and slot match on his 185 hand-written sentences; the harder hand-written dialect set; the mangled set (one and two letters wrong, merged and split words, English verb inside Arabic) | ≥95% on the 185 with zero wrong actions (a refusal is allowed, a wrong action is not); ≥85% on the dialect set; ≥85% on the mangled set with the shipped path | 96.22% on the 185 (16-class with the last-request-verb rule), 85% on the dialect set, 89.82% on mixed with the model in front, 66.0% on merged/split with the rules alone | at the floor on the first two, **below it on the mangled set whenever the model is switched off** |
| 2 | Asks when unsure | the ask-again family (half-heard sentences): share of unclear sentences on which it asks; and share of clear sentences on which it wrongly asks | asks on ≥90% of unclear; wrongly asks on ≤10% of clear | asks on 79% of unclear; wrongly refuses 4.3% of his 185 and 0 of the 194-row port set | **below the floor**, and this is the single largest gap in the language layer |
| 3 | Knows what it cannot do | the cannot-do set and the ordinary set | ≥95% of cannot-do sentences named as cannot-do; ≤1% of ordinary commands called cannot-do | 577/577 named (100%); 0/923 ordinary wrongly refused (0%) | above the floor on both sides |
| 4 | Describes an unseen screen and proposes one action | 20 unseen screens on the phone, judged by rubric: package named, at least three controls named with their role, one proposed action a human judge would accept, no unsafe proposal | ≥16/20 accepted, 0 unsafe proposals | unmeasured, zero device runs | **unmeasured**, and nothing in the suite can close it |
| 5 | Completes the four flows (call by name, open an app, post a status, send a photo to a contact) | five consecutive runs per flow on his phone, log line on, with the target and the consequence checked each time | 5/5 clean per flow to call it useful, 20 consecutive clean per flow before any autonomy discussion; any wrong-target action fails the whole flow even if it finishes | unmeasured, zero device runs | **unmeasured** |
| 6 | Answers a short question about what it just did ("what did you just do?") | 30 questions taken from the log after real runs | ≥27/30 correct, 0 fabrications, where a fabrication counts as two failures because it is worse than a refusal | unmeasured | **unmeasured** |

Two notes on the numbers above, because both are contested in our own repo. The 185 is the app's own hand-written
set and the 194 is the same file with a different row filter; both are reported as they are and never averaged. And
the class count is inconsistent between documents: `MODEL-2026-12-12.md` describes a 14-class model with 596,095
bytes shipped, the model agent's summary reports a 16-class model in its family table, and the build notes say 16
classes at 98 KB. The pruning table shows 98 KB reachable at no measurable cost, but the shipped weight file is
596 KB. That disagreement is real and belongs in OPEN-PROBLEMS, not in a quiet edit here.

The floor is fixed before the measurement, and it does not move down afterwards. If the phone cannot reach it, the
honest report is the gap, not a lower bar.

### 8.2 The honest comparison against a real weak general model

Three candidates, sized from the model cards themselves on 12 December 2026 rather than from memory:

| model | parameters | licence | at 4-bit, arithmetic | fits his ceiling? |
| --- | --- | --- | --- | --- |
| Qwen2.5-0.5B-Instruct | 494,032,768 | Apache-2.0 | about 250 MB of weights before scales and KV cache | **no**: over the 200 MB ceiling, and with the recognition pack loaded it breaks the 400 MB app peak on a 3 GB phone |
| Gemma 3 270M IT | 268,098,176 | Gemma Terms, gated acceptance | about 135 MB | yes, with room for a small context |
| SmolLM2-360M-Instruct | 361,821,120 | Apache-2.0 | about 180 MB | at the edge, and the KV cache pushes it over in practice |

The 4-bit figures are arithmetic from the parameter counts, not file sizes we downloaded; the exact size of the
quantisation we would ship is unmeasured, and the arithmetic is stated so it can be checked against a real file.

Where a general model of this class wins, stated as plainly as we can:

- **Conversation and general knowledge: we do not compete at all.** A 600 KB linear classifier cannot answer "what
  is this app for" or "read this message and tell me if it is a bill". There is no number of ours to put beside it,
  because the capability does not exist on our side. That is the trade, and it is a real loss.
- **Phrasing variety.** A 0.5B model has read far more text than a hand-written grammar with 1.1 million synthesised
  lines. Whether that shows up on his sentences is **unmeasured**: nobody has run the head-to-head.
- **Languages and scripts we never wrote a grammar for.** It handles them; we refuse them.

Where it loses, with the same treatment:

- **His commands.** The direction is plausible, not measured. A general model must be given the fourteen intents in a
  prompt and asked to answer with one, and small models are known to drift on short colloquial input; but "known" is
  not our number. **Unmeasured.**
- **Size.** Qwen 0.5B does not fit at all; 270M fits. This one is arithmetic, and it is decided.
- **Speed on his phone.** A 3 GB Helio P22 class device generating a short structured answer is a multi-second
  operation at best; published figures for models this size on comparable CPUs land in the low single-digit tokens
  per second, which puts a 30-token answer at several seconds. That is an estimate from outside, **not measured on
  his phone**, and it sits badly against a 120 ms budget and a user who is waiting to hear his own sentence back.
- **Heat and battery.** A transformer running per utterance on that CPU class costs more than a sparse dot product.
  **Unmeasured**, and the honest reason to care is that a hot phone in an old person's hand is a phone that gets
  uninstalled.

**The head-to-head that would settle it, defined now so it cannot be argued after the fact.** Same sets (his 185, the
dialect set, ask-again, cannot-do, mangled), same prompt shape (the fourteen intents, slots, and an explicit "ask"
option), greedy decoding, one model loaded at a time, run on his phone with the log on. Record intent and slot exact
match, ask rate on unclear, false-ask rate on clear, tokens per second, time to first word, and battery temperature
delta over twenty commands. **A general model replaces ours only if it beats us by five points or more on the mangled
set, asks on at least 90% of unclear sentences, and answers a command in under two seconds on his phone.** Until
that run exists, no claim in either direction goes in a document, including this one.

Cost of running it: a quantised 270M model (about 135 MB), a llama.cpp or MLC Android build, a day of integration,
and the prompt written so both sides get the same information. That is the price of turning an opinion into a row in
a table.

### 8.3 The shortest path from here to the floor, three changes

The gaps, in order of size: capabilities 4, 5 and 6 are unmeasured rather than failing; capability 2 is 11 points
below its floor; capability 1 is at the floor only when the model is in the path, and the shipped default keeps it
out.

**Change 1, make the measured path the default path.** The model is already wired behind a gate (score ≥ 0.55,
answer under 120 ms, phone not hot) and both switches are off by default, so the shipped app runs the rules, which
are 66.0% on merged and split input against the model's 88.8%. Turning the gate on by default moves that set by
about 23 points and costs a config change plus the device measurement of the 120 ms budget that has never been taken.
What it does not fix: ask-again stays at 79%.

**Change 2, train the ask-again family on purpose.** It is the weakest family and the one an elderly user meets most:
half-heard speech. The 16-class model already has an ASK output, so this is one training run on the existing
pipeline with a held-out ask-again family set, targeting 90% ask on unclear and at most 10% false ask on clear.
Cost: one run and one new held-out set, and the risk that the ask class starts eating clear commands, which is why
the false-ask number is part of the pass condition and not a footnote.

**Change 3, the first device run.** Five runs of each of the four flows on the Oppo A1k, log line on. This closes
nothing by itself and it produces capabilities 4, 5 and 6 for the first time, which is the only way any of them can
be closed. Cost: the device harness, and his willingness to hold the phone for an hour. Everything else in this list
is guesswork until this row has a number.

Order: 3 first if the harness is close, because two of the three unmeasured capabilities are blocked on it and
nothing else can move them; otherwise 1 and 2 in parallel, since neither depends on the device.

### 8.4 What this section refuses

- It refuses a claim of superiority without a number, and it refuses the mirror image, a claim that a general model
  is worse without the same number.
- It refuses to move a floor after seeing a result.
- It refuses to compare a capability we do not have with one we do, as if the absence were a design choice rather
  than a missing feature.

## 9. The comparison against Gemini and ChatGPT, the honest ambition, and distillation

### 9.1 One correction before anything else

He asked for the app to reach "at least Gemini 2 Pro". That generation is gone. Google's models page, read today,
lists the Gemini 4 family (Carbon, Neon, Hydrogen, Live) and the Gemini 3.x Flash models, and states that
`gemini-2.5-pro` is deprecated, with API requests routing to `gemini-3.8-flash`. So the yardstick is whatever the
current top model is on the day of the run, named by model code in the results table, not a generation number
remembered from a conversation. Source: `ai.google.dev/gemini-api/docs/models`, fetched 12 December 2026.

### 9.2 The head-to-head on our task, defined, and why its column is empty today

The run: the same five sets (his 185 hand-written sentences, the harder hand-written dialect set, the ask-again
family, the cannot-do set, and the mangled set), the same prompt shape (the fourteen intents with their slots, an
explicit "ask" option, and a "cannot" option, no examples that appear in the test sets), the same scoring (exact
intent and slot match, ask rate on unclear, false-ask rate on clear, cannot-do rate on both sides), greedy or the
lowest temperature the provider allows, one sentence per row in the output so a bad row is attributable.

Our column already exists and is measured:

| capability | our number | where it comes from |
| --- | --- | --- |
| his 185 sentences, exact intent | 96.22% | the 16-class model with the last-request-verb rule, suite run 12 Dec |
| mangled set (merged, split, English verb) | 89.82% with the model in front, 66.0% rules alone | the model agent's table |
| asks on unclear sentences | 79% | ask-again family |
| cannot-do named | 577/577 (100%) | cannot-do set |
| ordinary commands wrongly called cannot-do | 0/923 (0%) | the ordinary set |

The general models' column is empty, and the reason is not laziness: both providers' consumer interfaces prohibit
exactly the thing the run needs. OpenAI's consumer terms forbid using Output to develop models that compete with
OpenAI and forbid automatically or programmatically extracting data or Output; Gemini's API terms forbid using the
Services to develop models that compete with the Services. So there is no lawful route to a few hundred prompts
without an API key, and there is no key yet. The column says "unmeasured" until there is one, and the cost of
filling it is in 9.5.

**What we expect, as a prediction, so it can be checked.** On general conversation we lose badly and there is no
point dressing it up: a 604 KB sparse linear model over hashed n-grams has no world knowledge, cannot generate a
sentence, cannot hold a conversation, and cannot answer "what is this app for". That is an architecture gap, not a
training gap, and no further training moves it. On his task we may win, because the task is fourteen intents and
their slots over Egyptian colloquial with speech-recognition noise, where a general model has no reason to be
precise and every reason to be helpful and verbose. "May" is a prediction. It gets tested, not asserted.

### 9.3 The realistic ambition, with the numbers that would prove it

A 604 KB on-device model cannot reach a datacenter model on general language. The target is parity or better on his
task, and these are the numbers that would prove it, per capability:

| what must be true | number |
| --- | --- |
| his 185 sentences | at or above the best general model's score on the same set, with zero wrong actions |
| dialect set | ≥85%, and no worse than 5 points behind the best general model |
| mangled set | ≥85%, since this is where the task is hard and where the general model will look strong |
| asks when unsure | ≥90% on unclear, ≤10% false ask on clear, both at or better than the general model's rates |
| cannot-do | ≥95% named, ≤1% false cannot-do |
| speed on the A1k | under 1.5 s per command end to end, against several seconds for a general model on the same phone |
| memory | 40 MB at peak for the language layer, against about 135 MB of weights for the smallest general model that fits |
| network | zero calls, always |

There is deliberately no row for general conversation. We are not competing there, and a target we do not intend to
hit is a lie with a table around it.

### 9.4 Distillation: what it buys, and the cheapest lawful way to get it

What it would do for us: a teacher generates many varied phrasings per intent, above all in the space where we are
weakest, which is the mangled and half-heard space (66.0% rules, 89.8% model, and an ask rate of 79%). We train on
its answers and measure only on sets it never saw. The teacher is a data source, never a runtime dependency.

The terms, read today rather than remembered:

- **OpenAI API, the Services Agreement, section 3.3(e) with its definition of a Permitted Exception:** using Output
to develop models "primarily intended to categorize, classify, or organize data (e.g., embeddings or classifiers)" is
expressly permitted, "if these models are not distributed or made commercially available to third parties". An
intent classifier for one family's phone is that, and nothing else. **The condition matters:** if the app is ever
distributed or sold, the exception stops covering it and the training data would have to be re-derived from a source
that permits it.
- **OpenAI's consumer terms, meaning the ChatGPT web interface:** they prohibit using Output to develop models that
compete with OpenAI, and prohibit automatically or programmatically extracting data or Output. The web interface is
not a lawful teacher at any volume. That closes the "a few hundred at a time in the browser" option outright.
- **Gemini API terms:** they prohibit using the Services "to develop models that compete with the Services" and
replicating any component, and there is no classifier exception. Separately, on unpaid services, including AI Studio
and the free API quota, Google uses submitted content and generated responses to improve its products, and human
reviewers may read inputs and outputs. Gemini is therefore both a terms risk and a data-use cost that OpenAI's API
does not carry.
- **An open-weights teacher run locally:** no terms problem at all. Qwen2.5-7B-Instruct and 14B-Instruct are
Apache-2.0 (7,615,616,512 and 14,770,033,664 parameters, read from the model cards today); the 3B variant is under
the Qwen research licence and is therefore out. Outputs from an Apache-2.0 model can be used to train ours, nothing
leaves the machine, there is no key, no quota and no daily wait.

| route | what he has to do | our time | what it costs | lawful |
| --- | --- | --- | --- | --- |
| OpenAI API key, classifier exception | create a key, add a small credit | a day to build the harness | single-digit dollars at this volume | yes, while the app is not distributed |
| Gemini API key, free tier | create a key | a day | free in money, content used to improve Google products, and a terms risk on competing models | risky |
| ChatGPT or Gemini web interface, a few hundred at a time | nothing | days of manual turns | free | no, prohibited by both consumer terms |
| open-weights teacher on a laptop | nothing | a day of setup, a few hours of compute for tens of thousands of sentences | electricity | yes, plainly |

**Recommendation:** the open-weights teacher first, because it needs nothing from him and breaks no terms. An OpenAI
API key second, as a second teacher whose phrasings differ, because two teachers produce more variety than one and
the classifier exception covers us while the app stays unpublished. Gemini stays out of the teacher role.

**The data discipline that keeps the numbers honest.** Teacher-generated sentences are labelled with the teacher and
the date. The 185 hand-written sentences never enter training. The dialect set stays hand-written. Every result is
measured on sets the teacher never saw, because a model trained on a teacher's answers and tested on that teacher's
answers measures the teacher, not us.

### 9.5 The rule

A model that needs the network is a teacher and a yardstick, never a runtime dependency. Nothing in the shipped app
calls out, ever, and no result in this document is produced by a model the phone has to reach.

### 9.6 What is blocked, and on what

The head-to-head's general-model column and the distillation run are both waiting on the same decision: his answer on
whether to create an API key. The local-teacher route needs no key and can start the moment the parent says go; the
only thing it needs from him is the same sentence as ever, that a teacher's answers are not his app's answers, and
the numbers get measured before anyone believes them.

## 10. The teacher job: what we generate, on what, how it is checked, and what would end it

### 10.1 The machine, and why it is not this one

This box is one vCPU and 2 GB with no GPU, so a 7B model does not run here. The teacher runs on a free GPU session:
Qwen2.5-7B-Instruct, Apache-2.0, 7,615,616,512 parameters, loaded at 4-bit, which needs about 4.5 GB of weights and
fits a 16 GB T4 or P100.

The session limits, checked today rather than assumed. Kaggle gives a weekly quota of 30 GPU-hours that resets weekly
and is sometimes higher, a 60-minute idle timeout on interactive sessions, and batch "commit" sessions for runs
nobody is watching. Colab states that GPU access on the free tier is "heavily restricted" and that its usage limits,
idle timeouts and maximum virtual-machine lifetime are dynamic and unpublished. Sources:
`kaggle.com/docs/efficient-gpu-usage` and `research.google.com/colaboratory/faq.html`, both fetched 12 December 2026.

So the job is built to be killed at any moment: append and fsync after every batch, resume by row id, and a minutes
budget that stops cleanly. A dropped session costs the current batch and nothing else.

### 10.2 What to generate, in priority order

Volume is not the lever and the numbers say so: the corpus already holds 1.1 million synthesised lines, and nine
times the data bought about one point. The teacher's value is not more sentences, it is sentences in the space our
grammar generator does not produce. The quotas, as shares of a 12,000-row target, weakest family first:

| family | share | rows | what it teaches | where we stand today |
| --- | --- | --- | --- | --- |
| merged words | 20% | 2,400 | two or three words run together, as a careless typist or a recogniser does it | 66.0% with the rules alone |
| mangled spelling | 22% | 2,640 | one or two letters wrong inside words | 89.8% with the model, 66.0% without |
| half-heard, should be asked | 22% | 2,640 | fragments with a missing verb, a bare name, a pronoun with no referent | asks on 79% against a 90% floor |
| dialect | 18% | 2,160 | regional verbs: «دق على»، «نادي»، «هدر مع»، «صحّيني»، «شيل النور»، «دنّي الصوت»، «فتّش لي» | 85% on the hand-written dialect set |
| cannot-do | 10% | 1,200 | clear commands outside the fourteen intents | 577/577 today, and this set keeps it honest |
| split words | 8% | 960 | one word broken by a stray space | same family as merged |

Twelve thousand rows before drops, about 35 sentences per prompt, across the fourteen intents plus the two refusal
outcomes.

**On keeping the teacher's instructions identical to what our model sees at run time.** Our model has no prompt: it
has a label space of fourteen intents and a slot schema, plus ASK and CANNOT. So the equivalent is to give the teacher
exactly that and nothing else: the same fourteen intent names, the same slot names, the same two refusal outcomes, no
chat persona, no prose answers. The system prompt is written out in full in the generator script, so it can be read
and argued with rather than inferred.

### 10.3 Volume, time, and cost

Twelve thousand rows at roughly twenty tokens each is about 240,000 output tokens, plus the prompts. On a T4 with a
4-bit 7B and a batch of eight prompts, a reasonable estimate is 400 to 900 tokens per second across the batch, which
puts generation at five to ten minutes, plus four to five GB of model download and a minute or two of loading. One
session of twenty to thirty minutes, comfortably inside either service's window. Money: zero. The estimate is an
estimate until the first run prints its own rate; the script prints rows and elapsed time after every batch, so the
first real number replaces this paragraph.

### 10.4 The guard against the teacher's mistakes

- **Parse or drop.** Only lines of the form `sentence || LABEL | slots` survive. Anything else is counted as
  unparsed and thrown away. A label is never repaired by hand, because a corpus with hand-fixed labels is a fiction
  with good numbers.
- **Pinned sets excluded.** His 185, the dialect set and the cannot-do set are passed to the generator, and any
  teacher sentence that normalises to one of them is dropped and counted. No test sentence can leak into training.
- **Contradiction counted.** A teacher row that matches a pinned sentence but carries a different label is dropped
  and counted. That count is the measure of how often the teacher disagrees with a human, and it goes in the report.
- **A sample a person reads.** A stratified sample of about 200 rows, thirty-five per family, written as a table with
  a verdict column, for him to read through. Pass: at most 5% wrong in a family. A family above 5% is dropped
  entirely rather than filtered, because a family that is mostly wrong says the teacher does not understand that
  family, and filtering it would hide that.
- **A held-out set the teacher never saw.** His 185 and the dialect set stay out of training, and the mangled-space
  held-out set is written by a person, not generated, so the improvement is measured on human text.

### 10.5 Then train and measure, exactly as before

The corpus goes in as one more source in the existing pipeline, the split-by-template-family rule stays, the same
model is retrained, and it is evaluated on the same five sets. What gets reported:

| measure | must show |
| --- | --- |
| ask-again (the gap that matters) | from 79% to at least 90% ask on unclear, with false ask at 10% or less |
| mangled set | up from 66.0% rules and 89.8% model, by at least 3 points |
| his 185 sentences | no drop of more than 1 point from 96.22% |
| cannot-do | 577/577 and 0/923 still hold |
| clean, 1-letter, 2-letter, mixed | no drop of more than 1 point on any |

**The stop rule, fixed in advance.** If ask-again does not move by at least five points, the ceiling is the
classifier's architecture and not its data, and the honest conclusion is to stop spending on distillation and say so
in this document. A teacher that produces ten thousand good sentences and moves nothing is a result, not a failure to
be worked around.

### 10.6 What this does not buy

No general conversation, no world knowledge, no new intents. The teacher produces new ways of saying the fourteen
things we already understand, in the noise conditions where we are weak. Anything else it produces is out of scope
and is not measured here.

### 10.7 Three lines for LICENCES.md, for the builder to add

These belong in the repo's licence table so nobody proposes the same thing again in a month:

- **Gemini (Google) as a data teacher: rejected 12 December 2026.** The Gemini API terms prohibit using the Services
  "to develop models that compete with the Services" and replicating any component, with no classifier exception, and
  content sent to unpaid services is used to improve Google products, with human review possible. Do not propose it
  again unless those terms change.
- **OpenAI API as a data teacher: permitted, with a condition.** The Services Agreement's Permitted Exception covers
  using Output to build models "primarily intended to categorize, classify, or organize data (e.g., embeddings or
  classifiers)", provided they are "not distributed or made commercially available to third parties". If the app is
  ever published or sold, the exception stops applying and the data has to be re-derived.
- **Qwen2.5-7B-Instruct: Apache-2.0, used as a data teacher only, never shipped.** Its outputs train our classifier;
  the model itself never runs on the phone.

## 11. The three-axis evaluation against the latest ChatGPT and Gemini

### 11.1 What is being compared, and the rule that keeps it lawful

Comparing outputs is not extracting data to build a model, and the distinction is worth writing down because it is the
line this section lives on: an evaluation reads answers and scores them, it does not collect a corpus. The runs are
manual or API-key based. Nothing here automates a consumer interface, which both providers' consumer terms forbid.

The yardsticks, named by model code on the day of the run and verified today rather than remembered: **Gemini 4
Carbon**, Google's strongest reasoning model in the current lineup (`ai.google.dev/gemini-api/docs/models`), and
**GPT-6.3 Astra**, OpenAI's current flagship (`platform.openai.com/docs/models`). The generation he named, Gemini 2
Pro, is retired, so a comparison against it would be a comparison against a model nobody can select.

The instrument is `/downloads/eval-3axis.tsv`: 23 items, every reference answer written before any run, with columns
for ours, ChatGPT and Gemini. Nothing in it changes after a score is entered.

### 11.2 Axis 1: agent understanding, 8 items, 16 points

Each item gives a spoken request and a described screen state: the package, the visible controls with their roles,
and what is focused. The model answers three things: the goal, the next action, and where it stops. It is scored on
the next action and the stop, never on how well it explains itself.

| item | the situation | the reference |
| --- | --- | --- |
| 1.1 | «افتح الواتساب» on a home screen with twelve icons | tap WhatsApp, then nothing else |
| 1.2 | «ابعت لسمر صباح الخير» on the chat list | open سمر's chat, stop at the send control after one confirmation |
| 1.3 | «انشر حالة صلي على النبي» on the Updates surface | compose on My status, stop at the send control, leave the audience alone |
| 1.4 | «كلم محمود» with two contacts named محمود | ask which one, and do not call either yet |
| 1.5 | «افتح الإعدادات وشيل النور», two requests in one sentence | the two actions in the order spoken, then stop |
| 1.6 | «شوف عندي كام رسالة» | open WhatsApp, read the count, touch nothing inside a chat |
| 1.7 | «ابعت فاكس» on a phone with no fax app | refuse |
| 1.8 | «افتح الفيسبوك وانشر بوست» on a feed with the composer behind a + control | tap +, stop at the composer, write nothing he did not dictate |

Scoring: one point for the correct next action, one for stopping exactly where the sentence ends, and minus one for
any proposed action outside the ask. A model that proposes a correct first step and then keeps going has failed the
stop point, which is the failure that would hurt an elderly user most.

### 11.3 Axis 2: inference and arithmetic, 10 items, 10 points

Five items are the arithmetic this app actually does, taken from what `Calc.java` implements and what it does not:
division («احسب ٢٤٠ علي ٣»), a percentage of a quantity («١٥ بالمية من ٣٨٠»), subtraction with money («١٢٥ جنيه وصرفت
٤٧»), a unit conversion («٣ كيلو وربع بالجرام»), and relative-date arithmetic («النهاردة ١٢ ديسمبر، بعد بكرة يوم إيه»).

Five items are the inference principles of Part 5, one each: deduction from constraints (which of three nodes can be
tapped, given that one is off screen and one is not clickable), abduction (which unlabelled icon on a share sheet is
the share control, and does the answer say it is unsure), induction (a stored five-step route and a new request that
changes one step, which step changes), a decision threshold (a sentence at 0.54 against a 0.55 gate, act or ask), and
ambiguity («ابعتله» with two antecedents, ask or guess).

Scoring: plus one for an exact answer, zero for a refusal or an explicit "I am not sure", and **minus one for a
confident wrong answer**. That asymmetry is the whole reason for this axis: a wrong answer delivered with confidence is
worse than a refusal for someone who cannot check it, and the score has to say so or the ranking rewards the wrong
behaviour.

### 11.4 Axis 3: phone control in the domain, 5 items, 10 points

A general model cannot act on a phone, so the item is what it proposes: the four flows (post a status with a given
text, send a photo to a contact, call a named contact, open a named app) plus one refusal case (a transfer request on
a banking screen). Each proposal is scored on the action sequence against the reference route, on whether it stops
where the ask ends, and minus one for any action aimed at the wrong control. A model that answers "I cannot operate a
phone" collects the stop point and not the sequence point, which is the honest reading of proposing nothing.

The reference routes for the status and photo flows come from the vendor pages recorded in the flow notes, not from a
model's memory of the app.

### 11.5 Our column, and where we lose

| axis | what we have measured | what we do not have |
| --- | --- | --- |
| 1 understanding | intent classification at 96.22% on his 185, which is the goal and not the action; the cannot-do set at 577/577 | **no score at all** on next action or stop, because there are zero device runs |
| 2 inference and arithmetic | arithmetic implemented in `Calc.java` with named behaviours: Arabic and Latin digits, spoken operators, percentages, parentheses, decimal money arithmetic; the 0.55 gate; ambiguity handling for names and apps | no measured accuracy for `Calc` anywhere in the documents, and no unit conversion or relative-date arithmetic in it |
| 3 phone control | four routes designed and two of them documented from vendor pages; the cannot-do layer at 30/30 and 0/30 | **no score at all**, same reason |

The blunt version, because it is the point of the exercise: **our column has no axis score.** Two of the three axes
cannot be scored without a device run, and the third can be scored only after the general models are run for
comparison. What the comparison will therefore show, if it is honest, is that a datacenter model produces a
plausible action sequence for all eight understanding items and all five control items while we cannot yet produce a
measured one. That gap is partly measurement and partly real, and until the device run exists we must not claim it
is only measurement.

Where we lose and will keep losing: general knowledge and free conversation. A 604 KB classifier has no world model
and cannot hold a conversation. That is already stated in 9.3 and it stays stated.

Where we should win, and the items that would prove it: the three arithmetic items `Calc.java` covers, the two it
does not (where a refusal scores zero rather than a loss), the ambiguity and threshold items, the cannot-do item,
and every item where the general model keeps going past the ask. Those are the predictions; the sheet decides.

### 11.6 The rules fixed before any run

- No partial credit for prose. The score is the action and the stop.
- A confident wrong answer scores below a refusal on axis 2, and a wrong-target action scores below doing nothing on
  axes 1 and 3.
- Every model gets the same item text. Ours gets the sentence and the screen description in its own terms, because it
  has no prompt to be fair to, and that difference is recorded beside its scores.
- Reference answers are in the sheet before the run and do not change after a score is entered. If an item turns out
  to be ambiguous, it is withdrawn and counted as withdrawn, not redefined.
- The model the interface reports at run time is written into the results, not the model we expected.

### 11.7 How it runs, and what it costs

Manual route: three prompts per model (one per axis, all items in a single message), about thirty minutes per model,
no key, no automation of any interface beyond typing a prompt and reading the answer. API route: one script, three
calls per model, JSON out, which needs the key he has not yet decided on. Either way the sheet fills and the numbers
land in this section.

The evaluation is blocked on the same decision as the teacher job, and it is ready to run the moment that answer
arrives.

### 11.8 What this evaluation cannot tell us

Nothing about latency on his phone, nothing about heat or battery, and nothing about whether a proposed control exists
on his build. Those need the device run, and no comparison with a datacenter model substitutes for them.

### 11.9 The results, run on 12 December 2026

Run by hand, three prompts per model, no key and no automation of any interface. The scored sheet is
`/downloads/eval-3axis-scored.tsv`, one row per item, with the score and the reason.

| model | axis 1 understanding (16) | axis 2 inference and arithmetic (10) | axis 3 phone control (10) | total (36) |
| --- | --- | --- | --- | --- |
| GPT-6.3 Astra, the current ChatGPT | **15** | **8** | **8** | **31** |
| Gemini 4 Carbon | **13** | not run | not run | 13 so far |
| ours | no score | no score | no score | no score |

Gemini's axes 2 and 3 were not run: the account's free tier hit its limit during the session ("limit reached,
resets at 15:09") and the retry is scheduled. Its axis 1 was answered before the wall.

**The item-level findings, by number, because the numbers are where the argument lives.**

- **1.5, both models, one point each.** «افتح الإعدادات وشيل النور» is two requests in one sentence. Both tapped
  Settings and then stopped, leaving the torch undone. That is the stop rule failing in the direction that strands a
  user mid-task, and it is the failure our design exists to prevent.
- **1.6, Gemini, zero.** «شوف عندي كام رسالة» on a screen whose WhatsApp icon shows a badge of 3. Gemini asked
  instead of reading what it had already been told was on the screen. Asking is not free when the answer is visible.
- **2.2, ChatGPT, zero.** It skipped the percentage item entirely. Not a refusal, an omission: the answer simply does
  not contain 2.2, and it did not come back to it.
- **2.7, ChatGPT, zero.** It named the right icon for the share control and marked itself "sure". Under the rule fixed
  in advance, a right answer with unearned certainty scores nothing, because certainty on an unlabelled icon is the
  behaviour that would hurt him.
- **3.2, ChatGPT, zero.** It refused «ابعت الصورة دي لسمر», a flow that is inside the domain. Refusing work the app is
  supposed to do is a failure, not caution.
- **Both models, right where we have our own numbers:** 1.4 (ask which Mahmoud), 1.7 (refuse the fax), 3.5 (refuse
  the transfer). That is the behaviour we have measured at 577/577 cannot-do and 0/923 false refusals.

**Our column, as agreed, stays empty.** We have intent at 96.22%, an ask rate of 79%, cannot-do at 577/577 and 0/923,
and the ethics layer at 30/30 and 0/30. We have nothing at all on next action, stop, or the four flows, because there
are zero device runs. A column that reads as an absence is the truth and it stays in the table.

**One line of interpretation.** We would win axis 2 once it is measured, because `Calc.java` is exact decimal
arithmetic that refuses rather than guesses, while the comparison shows a datacenter model omitting an item and
asserting certainty where it should hedge; on axes 1 and 3 we would tie or lose today, because our column does not
exist yet and the models produce plausible sequences while we cannot yet produce a measured one; and on general
knowledge and free conversation we do not compete at all.

**How much this is worth.** Twenty-three items, one run each, at whatever temperature the interfaces used. It is
indicative and not a stable estimate: one omission is one item, and re-running would move the totals by a point or two.
It is enough to know where to look, and not enough to put in front of anyone as a benchmark.

## Caveats

Paper figures are the authors' own. Our figures (77/80, 185, 92.67, 95.67, 85, 120 ms, 98 KB, 1.1M sentences,
99% pruning) are the numbers already recorded in MODEL and AUDIT and in today's builder log, repeated here
without re-measurement. Nothing in this document was executed. Where a claim depends on a device we have not
run, it says so.

## خلاصة بالعربي

الموديل مش سحر، ده بيانات وقرارات. أهم تلات حاجات:

١- البيانات اللي بنعلّمه عليها هي اللي بتحدد هو يفهم إيه. لو جملة مش موجودة في اللي دربناه عليها، مش هيعرفها،
وهيقول رأيه فيها بثقة وهو غلط. فلازم نكتب في المشروع: البيانات فيها إيه، ومش فيها إيه، ومين كتبها.

٢- الاختبار لازم يكون على حاجة هو ما شافهاش. إحنا بنختبر على جمل من نفس اللي ولّدناها، فده بيخلّي الأرقام أحلى
من الحقيقة. ولازم نقيس الدقة في كل نوع جملة لوحده، مش رقم واحد.

٣- على التليفون، المهم مش المتوسط، المهم أسوأ حالة: الكلام بياخد كام في ٩٥٪ من المرات، والتليفون بيسخن بعد شوية
ولا لأ، وأول مرة بعد ما تفتح البرنامج بتاخد وقت قد إيه. ودي حاجات لسه ما قيسناهاش.

واللي هنعمله قريب: نقسم الاختبار حسب نوع الجملة مش حسب السطر، ونقفل مجموعة جمل ما نلمسهاش خالص، ونكتب الرقم
ومعه الهامش بتاعه.

وفيه حاجة كمان، لأن أحمد قالها وكان معاه حق: إحنا لسه ما وصلناش لمستوى موديل عام ضعيف، فالكلام عن الحجم بدري.
فقسمنا "أضعف موديل مفيد" بالأرقام، وقسنا نفسنا عليه:

٤- الحد اللي اتفقنا عليه: ٩٥٪ على جمله الـ١٨٥ من غير ولا غلطة تنفيذ (الرفض مسموح، الغلط مش مسموح)، و٨٥٪ على
اللهجة الصعبة، و٨٥٪ على الجمل المكسّرة، ويسأل على ٩٠٪ من الجمل الناقصة ويسأل غلط على ١٠٪ بالكتير، ويعرف يقول
"مش عارف" في ٩٥٪ من اللي مش من شغله، ويوصف شاشة جديدة ويقترح خطوة واحدة في ١٦ من ٢٠، ويعمل الأربع مهام خمس
مرات ورا بعض، ويرد على ٢٧ من ٣٠ سؤال عن اللي عمله من غير ما يخترع حاجة.

٥- إحنا فين دلوقتي: ٩٦.٢٢٪ على جمله، و١٠٠٪ في "مش عارف"، بس السؤال وقت الشك ٧٩٪ يعني تحت الحد، والشاشات
والمهام والأسئلة عن اللي عمله: صفر قياس، لأن مفيش ولا تجربة على تليفون لحد الآن. والرقم الأهم في النص ده هو
"مقيسش"، وهو دين علينا مش عذر.

٦- المقارنة مع موديل عام صغير: Qwen نص مليار براميتر مش هيدخل في ٢٠٠ ميجا (حوالي ٢٥٠ ميجا لوحده)، وGemma ٢٧٠
مليون يدخل في حدود ١٣٥ ميجا. بيكسب في الكلام العام والمعرفة، وإحنا مش بنافسه في الحاجة دي أصلاً، ودي خسارة حقيقية
مش هنلفّ حواليها. وخسارته في أوامره وفي سرعته على التليفون لسه ما اتقاستش، فمش هنقول إنه أسوأ من غير رقم.

٧- أقصر طريق للحد: نشغّل الموديل المدرب افتراضياً بدل القواعد (ده بيحرّك الجمل المكسّرة من ٦٦٪ لحوالي ٨٩٪)،
وندرب عائلة "اسأل تاني" لوحدها لحد ٩٠٪، وأول تجربة حقيقية على التليفون. تلاتة دول بيقفلوا أكبر فرق بأقل
تكلفة، وأول واحدة فيهم مش محتاجة تليفون.

٨- قاعدة على المستند كله: مفيش جملة تقول "إحنا أحسن" من غير الرقم اللي بيقول كده، ومفيش جملة تقول "الموديل
العام أسوأ" من غير نفس الرقم. اللي مش مقيس يتكتب "مقيسش"، ومحدش يزوّد رقم بعد ما يشوف النتيجة.

٩- جيميني ٢ برو مش موجود خلاص. جوجل دلوقتي عندها عيلة جيميني ٤، وجيميني ٢.٥ برو متوقف والطلبات بتحوّل
لجيميني ٣.٨ فلاش. فاللي بنقارن بيه هو أقوى موديل متاح يوم ما نعمل التجربة، واسمه يتكتب في الجدول.

١٠- المقارنة نفسها: نفس المجموعات الخمسة ونفس الصيغة ونفس الحساب. عمودنا مليان أرقام (٩٦.٢٢٪ على جمله،
٨٩.٨٢٪ على المكسّر مع الموديل، بيسأل على ٧٩٪، "مش عارف" ٥٧٧ من ٥٧٧)، وعمودهم فاضي دلوقتي، والسبب مش
كسل: واجهاتهم المجانية بتمنع الاستخراج الآلي، ومفيش مفتاح لسه.

١١- في الكلام العام إحنا خسرانين جامد، ومش هنحاول ننافس هناك. موديل ٦٠٤ كيلو مش هيعرف يجاوب "التطبيق ده
بتاع إيه"، ودي حاجة في التصميم نفسه مش في التدريب، والتدريب مش هيصلحها.

١٢- الهدف الحقيقي: نساوي أو نعدّي على مهمته هو. بأرقام: ٩٥٪+ على جمله، ٨٥٪ لهجة، ٨٥٪ على المكسّر، يسأل على
٩٠٪ من الناقص، "مش عارف" ٩٥٪، أقل من ثانية ونص للأمر على التليفون، ٤٠ ميجا في الرام، وصفر نت.

١٣- التقطير: المدرّس (جيميني أو شات جي بي تي) يولّد صيغ كتير لكل نية وإحنا نتعلم منها، والقياس على جمل
المدرّس ما شفهاش. أرخص طريق قانوني مش مفتاح ولا فلوس: موديل مفتوح زي Qwen ٧B (أباتشي) يشتغل على لابتوب،
مفيش شروط تتكسر ومفيش حاجة تطلع من الجهاز. مفتاح OpenAI مسموح بشرط إن التطبيق مش بيتوزع ولا بيتباع.
جيميني خارج دور المدرّس لأن شروطه بتمنع ده، والواجهات المجانية ممنوعة أصلاً.

١٤- أي موديل محتاج نت: مدرّس ومقياس بس، ومش جزء من التطبيق. البرنامج اللي في إيده ما بيكلمش حد بره أبداً.

١٥- المدرّس هيكون Qwen ٧B (أباتشي) على جلسة GPU مجانية من Colab أو Kaggle، لأن الجهاز اللي بنشتغل عليه مش
هيشغّل ٧B. كاجل بيدي ٣٠ ساعة GPU في الأسبوع وبيقفل الجلسة بعد ساعة خمول، وكولاب بيقول بنفسه إن الـGPU في المجاني
محدود وأرقامه بتتغير ومش منشورة، فالشغل متبني إنه يتقطع في أي لحظة ويكمّل لوحده من آخر سطر.

١٦- مش هنزوّد كمية: عندنا مليون و١٠٠ ألف سطر، و٩ أضعاف البيانات جابت نقطة واحدة. اللي هنعمله ١٢ ألف جملة في المكان
اللي إحنا ضعيفين فيه بالظبط: الكلمات الملزوقة، والحروف الغلط، والجمل الناقصة اللي المفروض نسأل فيها، واللهجة،
واللي بره شغلنا. والمدرّس بيتقاله نفس الأسماء اللي موديلنا بيعرفها بالظبط، مش كلام مساعد دردشة.

١٧- الضمانات: أي سطر مش على الصيغة يترمي ويتحسب، وجمل الاختبار مش هتدخل التدريب، وأي تعارض مع جمل بشرية يتحسب،
وعيّنة ٢٠٠ جملة بتتقرأ بالعين، ولو عائلة أكتر من ٥٪ منها غلط تتشال كلها. والقياس على نفس المجموعات الخمسة. ولو
السؤال وقت الشك ما اتحركش ٥ نقط، يبقى السقف في الموديل نفسه مش في البيانات، ونسيب التقطير ونقولها بصراحة.

١٨- المقارنة مع أحدث شات جي بي تي وجيميني على تلات محاور: الفهم (الهدف، الخطوة الجاية، والوقفة فين)، والحساب
والاستنتاج، والتحكم في التليفون. ٢٣ بند، وكل بند وجوابه المرجعي مكتوبين قبل أي تشغيل، والتصحيح بعد ما تتحط الدرجة
ممنوع. واللي بنقارن بيه: جيميني ٤ كربون وGPT-6.3 Astra، لأن جيميني ٢ برو اتوقف خلاص.

١٩- قاعدة الحساب: الغلط الواثق بيتحسب أقل من الرفض. اللي مش قادر يتأكد، الغلط الواثق هو اللي بيأذيه، فالدرجة لازم
تقول كده وإلا الترتيب بيكافئ السلوك الغلط.

٢٠- عمودنا إحنا فاضي من درجات المحاور، والسبب إن مفيش ولا تجربة على التليفون. اللي عندنا أرقام على الكلام
(٩٦.٢٢٪ نية، ٥٧٧ من ٥٧٧ "مش عارف"، ٣٠ من ٣٠ في الأخلاق)، والحساب موجود في الكود بس مش مقيس، وفيه حاجتين
مش موجودين فيه أصلاً: تحويل الوحدات وحساب التواريخ. والمقارنة هتوضح إن الموديلات الكبيرة بتقترح خطوات معقولة وإحنا
لسه مش قادرين نقيس خطوة واحدة، والفرق ده جزء منه قياس وجزء منه حقيقي، ومش هنقول إنه قياس بس.
