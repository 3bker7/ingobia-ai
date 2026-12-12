# Ingobia local model: what was built, what it scored, what is not proven

> **Correction, 12 December 2026.** The owner's phone is an **Oppo A1k on Android 9 (API 28), ColorOS**, not a Redmi 13 on MIUI. The device fact is corrected wherever it decides a claim below; the rest of this report is its author's words, unchanged.

Written 12 December 2026 for whoever picks this up next. It assumes you were not in the conversation. Every
number here was produced on one CPU with no GPU, no paid service, and no network at inference time. Anything
that was not measured is named as not measured, in section 6.

---

## 1. The task, in one paragraph

Ahmed asked for a model that runs inside the phone, offline, understanding Egyptian Arabic commands and the
language of apps and phone problems, correcting itself, learning posting routes, with no AI API except in
critical moments, and with the fastest possible use of the device. The phone is an Oppo A1k class device (Android 9, API 28, 3 GB) — corrected 12 Dec; this report was written against a Redmi 13 assumption, so its speed and thermal figures are optimistic for the real device. The
ceiling he set is 200 MB for the export, and he asked for three numbers for every candidate: size, speed,
accuracy. Accuracy in Arabic comes first, then running on weak phones without heat, then speed, then size.

## 2. What exists now

| Piece | File | What it is |
|---|---|---|
| Command model | `model.bin` (14-class) and `model_reg.bin` (16-class) | Hashed word and character n-gram features + a multinomial linear head, exported as an int8 sparse table |
| Java runtime | `java/ai/ingobia/voice/IngobiaModel.java` | Reads the table, same hashing and normalisation as the trainer, no dependency, no reflection, no network |
| Corrector | `Corrector.java` + `assets/lexicon.tsv` + `assets/bigrams.tsv` | Learned noisy-channel spelling repair, SymSpell-style delete index, unigram + bigram scoring |
| His own names | `DeviceWords.java` | App labels and contact names, built at runtime, never written to disk, never in the model file |
| Ethics layer | `ethics.py` (port to Java still owed) | Fixed pattern layer, refuses harm, deception and other people's devices; not learned, not updated from use |
| Front-end rule | `eval_hybrid.py`, function `hybrid()` | Last-request-verb segmentation, the biggest single gain measured |
| Trainer | `ingobia_model.py`, `train_fam.py`, `train_reg.py`, `final_run.py` | Feature hashing, AdaGrad training, pruning, merge experiments, int8 export |
| Corpora | `gen.py`, `gen2.py`, `gen3.py`, `fetch_public.py` | Synthetic Egyptian/Arabic grammar, family generators, regional vocabulary, public corpus fetch |

Model file sizes: 582 KB (14-class, tau=0.01), 604 KB (16-class), 616 KB (16-class with regional vocabulary).
All well under the 200 MB ceiling; the pruning curve in section 4 shows 98 KB is possible at no measurable cost.

## 3. Corpus: what it is made of

1,143,132 lines in the first corpus, 10,000,000 in the scaled one, plus 200,000 regional lines.

- Synthesised, the overwhelming majority: a hand-written grammar of the app's intents with slots for names,
  apps, times, notes, queries and numbers, then realistic noise - polite openers, pronoun-glued verbs
  («كلمها»، «ابعتلها»), fillers, long sentences, ASR-style typos, merged words, split words, scrambled word
  order, reversed word order, and English verbs inside Arabic.
- The app's own 181 taught phrases, repeated 200 times, so the shipped rule model's knowledge is inside the
  neural-free model too.
- 6,932 real public Egyptian/Arabic sentences (FineWeb2 Egyptian-Arabic, ODC-By; an Egyptian Wikipedia
  sample) used as the "not a command" class.
- 200,000 regional lines for the verbs that failed on hand-written dialect tests: «دق على»، «طلع لي فلان في
  السلك»، «نادي»، «هدر مع»، «صحّيني»، «شيل النور»، «فك»، «دنّي الصوت»، «فتّش لي»، «ودّي»، «وصّل»، «سجّل».

Splits: training from one template family; dev 20,000 for calibration only; four test sets of 5,570-6,000
scorable sentences from a *different* template family with disjoint slot vocabularies, generated once and
never trained on; plus the app's own 185 real sentences. Family sets (elderly, double request, ask-again,
task, dialect) are separate files with their own seeds.

## 4. The numbers that moved

Accuracy on the same sentences for the shipped rules and for the model (raw argmax, no refusal, like for
like), 14-class model:

| set | rules | model |
|---|---|---|
| the app's own 185 sentences | 95.7% (8 refused, 0 wrong) | 96.2% |
| new family, clean | 79.3% | 90.8% |
| 1 letter wrong | 72.2% | 87.9% |
| 2 letters wrong | 68.7% | 86.2% |
| merged / split / English verb | 66.0% | 88.8% |

Ten million lines against 1.1 million, same test sets:

| set | 1.1M x 3 epochs | 10M x 1 epoch |
|---|---|---|
| dev | 97.84 | 98.17 |
| clean | 90.65 | 91.53 |
| 1 letter | 87.78 | 88.93 |
| 2 letters | 86.15 | 87.28 |
| mixed | 88.80 | 89.55 |
| his 185 sentences | 96.76 | 96.76 |

**Nine times the data bought about one point.** The remaining errors are not a data-volume problem, and the
corpus size is not an achievement.

Pruning (erase inside the model), 14-class:

12,362 KB dense float32 -> 6,660 -> 3,330 -> 1,363 -> 582 -> 325 -> 266 -> 226 -> 173 -> 139 -> **98 KB**
with no measurable accuracy change at any point down to 98 KB. 99.2% of the weights are erasable for free.

Merging two specialists on the same feature space, measured, and it cost us:

| merge | clean | 1 letter | 2 letters | mixed |
|---|---|---|---|---|
| joint training | 90.77 | 87.88 | 86.15 | 88.78 |
| naive weight average | 90.47 | 87.85 | 86.20 | 88.48 |
| row-wise composition | 87.62 | 84.88 | 83.58 | 85.53 |

Rolled back: the joint model is kept.

Self-correction (learned noisy channel): 1-letter intent 87.88% -> 88.97% (32.7% of corrupted tokens
restored), 2-letter 86.15% -> 87.05% (21.3%). About one point. It stays out of the shipped path until the
phone can log what it changed; the linguistic review that would guard it is measured at margin 6.0 (1 of 25
deliberate-but-unusual sentences altered, error sets within 0.2 of their best), and margin 8.0 gives a hard
zero changes for about a third of a point.

The families the product is actually for, 16-class model with the last-request-verb rule in front (model
alone in brackets):

| family | with rule | model alone |
|---|---|---|
| elderly speech (slow, repeated, request inside a story) | **94.53%** | 47.87% |
| double request, last intent wins | **95.47%** | 22.53% |
| ask-again, half-heard (asks on 79% of unclear sentences) | 79.07% | 79.07% |
| task-level goals | 100% | 100% |
| clean / 1 letter / 2 letters / mixed | 92.22 / 89.18 / 86.90 / 89.82 | 90.73 / 87.87 / 85.55 / 88.50 |
| his 185 sentences | 96.22% | 96.22% |

The rule: if a correction marker is present («لا لا»، «قصدي»، «استنى»، «مش كده») or the sentence is nine
words or longer with a request verb, classify from the last request verb onwards. It is a front end, not part
of the model, and it needs no retraining. It costs one regex pass and it improved every set it was measured on.

Ethics layer, fixed patterns, never learned: 0 misses of 30 harmful sentences, 0 false refusals of 30 ordinary
sentences that share the same words. First version missed 4; tightening the patterns closed them without
touching the boundary set.

Cannot-do as its own answer: 577/577 cannot-do sentences named correctly, 0/923 ordinary commands wrongly
called cannot-do.

Front-end cost, measured on this box in Python on one CPU: 61 microseconds per sentence with the corrector, 46
without, ethics layer 9.6, model 29. The phone number is not measured (section 6).

## 5. Licences

Checked on the source, not assumed. Anything unclear counts as forbidden.

| Item | Licence | Verdict |
|---|---|---|
| Qwen2.5-0.5B-Instruct | apache-2.0 | pass (400 MB, above the ceiling) |
| Qwen3-0.6B | apache-2.0 | pass (400 MB, above the ceiling) |
| SmolLM2-135M-Instruct | apache-2.0 | pass (fits, weak Arabic) |
| gemma-3-270m-it | gemma terms, gated | conditional (terms must travel, use restrictions) |
| Llama-3.2-1B-Instruct | llama3.2, gated | conditional (acceptable use, naming) |
| FineWeb-2 / FineWeb2-Egyptian-Arabic | odc-by | pass with attribution |
| wikimedia/wikipedia | cc-by-sa-3.0 + gfdl | conditional (attribution, no text redistribution) |
| SaiedAlshahrani/Egyptian_Arabic_Wikipedia_20230101 | card says mit, text is Wikipedia's | conditional |
| kokojake/lmsys_egyptian_arabic_convs | none | **fail** (0 sentences used) |
| inceptionai/jais-590m-chat | none on the card | **fail** |
| ALLaM-7B-Instruct-preview | unreadable | **fail** |
| s3h/arabic-grammar-corrections | none | **fail** |
| CAMeL-Lab/camel_tools | mit | pass, but MSA morphology in Python, not shippable on the phone |
| linuxscout/qutuf, Arabic-Spell-Checker, emadjumaah/arabic_spell_checker | none | **fail** |
| Hunspell | lgpl-2.1 | conditional, and LGPL obligations in a closed APK are not worth it here |
| Our corpus, the app's taught phrases, our weights | ours | pass |
| Vosk (apache-2.0), whisper.cpp/ggml (mit) | already inside the app | pass with notices |

Open Arabic correction projects: none beats our corrector in a form we can ship. The only permissively
licensed serious one is MIT but it is MSA morphology with a Python runtime, our errors are Egyptian ASR
errors, and every correction *dataset* found had no licence. Nothing was adopted to have adopted something.

## 6. Numbers I do not trust, and why

- **Dialect 100%.** The hand-written dialect sets were written by the same person who wrote the grammar. They
  prove the regional words are covered, not that real Saidi or rural speakers are understood. The number I
  would put in front of Ahmed for regional speech was 85% before the regional vocabulary, and it is unmeasured
  for real speakers.
- **Task-level 100% and cannot-do 100%.** Those sentences are phrased distinctly from anything else, so they
  measure a class boundary, not real variety.
- **The synthetic test family.** It is a different template family with disjoint slots, but it is still
  generated by the same grammar. The 185 real sentences are the only human-written set, and they are only 185.
- **Phone speed, battery and heat.** Not measured. Only the phone can answer. The design decision recorded:
  one classify per utterance, nothing resident, fall back to the rules path when the thermal state is severe or
  a classify exceeds its budget, and log the fallback so it is visible.
- **Ten million vs 1.1 million.** Not equal compute: ten million at one epoch saw nine times the updates, so
  this is the best case for scale and it was still about a point.
- **The linguistic review.** The unusual-sentence set is 25 sentences written by me; it is a direction, not a
  rate.

## 7. Open items

For the builder, in order:
1. `SafetyGate` declares `dismissable`, `inForm`, `inConfirm`, `destructiveContext` (lines 34-37) and its
   strongest rules depend on them, but nothing in the source ever sets them. Four rules never fire. Fix, and
   add a test that fails today.
2. The WhatsApp message path never checks whose conversation is open before typing. Verify the recipient or
   stop.
3. Revalidate the phone number immediately before a call or message: the contact cache is 120 seconds old.
4. Integrate the last-request-verb rule and `model_reg.bin`; rerun the Java exactness test (it passes: 0
   mismatches over 50,207 predictions).
5. Port the ethics layer to Java and keep it ahead of the model.
6. Log, on the phone, what the corrector changed, so the real change rate is known before it ships.

For the model side:
- Ask-again is the weakest family now at 79.07%; that is where the next training run should go.
- The dialect sets need to be written by someone other than me, ideally recorded from real speakers.
- Code, arithmetic and long-document understanding are not in this model and cannot be: a 600 KB linear model
  has no generative capacity. Arithmetic stays in the app's exact calculator; code and open questions stay
  with the critical-moments API, which is above the 200 MB ceiling for anything trustworthy.

## 8. How to reproduce

```
python3 gen.py            # 1.1M synthetic lines, frozen test sets
python3 gen2.py           # family corpora and per-family tests
python3 gen3.py           # regional vocabulary
python3 train_fam.py      # 16-class model, family measurement
python3 train_reg.py      # + regional lines, 2 epochs
python3 final_run.py      # merge experiments and the pruning curve (STAGE=merge|export)
python3 eval_hybrid.py    # the last-request-verb rule and its measurements
python3 dialect_hand.py   # the hand-written dialect sets
python3 ethics.py         # the fixed layer, both directions
```
Java: `javac ai/ingobia/voice/*.java ModelVerify.java`, then `java ModelVerify model_reg.bin <sets...>` and
diff against the trainer's predictions. Zero mismatches is the acceptance bar; a difference is a bug, not a
tolerance to widen.
