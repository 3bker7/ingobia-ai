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
