# Model report: what was trained, what it scored, what it costs

Produced on one CPU, no GPU, no paid service, no network at inference time.
Pipeline: gen.py (corpus) -> ingobia_model.py (features + trainer) -> final_run.py (train, merge, prune,
export) -> correct.py (learned self-correction).

## Corpus
1,143,132 training lines.
  1,100,000 synthesised Egyptian/Arabic sentences over 14 classes (13 command intents + "not a command"),
            slots for names/apps/times/notes/queries/numbers, openers, pronoun-glued verbs, fillers, long
            sentences, ASR-style noise (typos, merged words, split words, English verbs in Arabic).
  36,200    lines from the app's own 181 taught phrases, so the rules' knowledge is inside the model.
  6,932     real public Egyptian/Arabic lines (FineWeb2 Egyptian-Arabic, ODC-By; Egyptian Wikipedia sample)
            used as the "not a command" class.
Eval: dev 20,000 same family; four test sets of 5,570 scorable sentences each from a different template family
with a disjoint slot vocabulary, generated once, never trained on; plus the app's own 185 real sentences.

## Model
Hashed features: word unigrams, word bigrams, character 3-grams and 4-grams per token, 262,144 buckets, 48
features per sentence. Multinomial linear head, 14 classes, AdaGrad, 3 epochs, about 60 s on one core.
Inference: about 30 lookups and 420 int8 multiply-adds per sentence.

## Accuracy (raw argmax, like for like with the rules)
set                        rules     model
his 185 sentences          95.7%     96.2%
new family, clean          79.3%     90.8%
1 letter wrong             72.2%     87.9%
2 letters wrong            68.7%     86.2%
merged/split/English verb  66.0%     88.8%
dev (held out)              -        97.8%

## Self-correction (learned noisy channel, correct.py)
Deletion index over the 16,215-word corpus vocabulary, candidates scored by unigram + bigram.
  1 letter wrong:  intent 87.88% -> 88.97%  (32.7% of 5,253 corrupted tokens restored)
  2 letters wrong: intent 86.15% -> 87.05%  (21.3% of 5,633 corrupted tokens restored)
Honest reading: about one point of intent accuracy, a third to a fifth of misheard words repaired. A gain, not
a fix; the app's Repair plus noise-robust training already carry most of it.

## Pruning (erase inside the model)
12,362 KB dense float32 -> 6,660 -> 3,330 -> 1,363 -> 582 -> 325 -> 266 -> 226 -> 173 -> 139 -> 98 KB with no
measurable accuracy change at any point down to 98 KB. 99.2% of the weights are erasable for free.

## Merging (measured, and it cost us)
joint training                     90.77 / 87.88 / 86.15 / 88.78
naive average of two specialists   90.47 / 87.85 / 86.20 / 88.48   (-0.3)
row-wise composition               87.62 / 84.88 / 83.58 / 85.53   (-3.2)
Recommendation: keep the joint model, roll the merge back.

## What this model cannot do
It cannot read code, do arithmetic, hold a conversation or follow a long document. It has no generative
capacity. Arithmetic stays in the app's exact calculator; code and open questions stay with the
critical-moments API. Anything that genuinely needs a general model needs 400-800 MB, above the 200 MB ceiling.

## Not measured here, and only the phone can answer
Tokens per second, time to first word, battery drain and thermal throttling on an Oppo A1k class device (Android 9, API 28, 3 GB) — corrected 12 Dec; the figures measured against a Redmi 13 assumption do not transfer, and are optimistic for this phone.
Recorded design: one classify per utterance, nothing resident, fallback to the rules path when the thermal
state is severe or a classify exceeds its budget, logged so the fallback is visible.
