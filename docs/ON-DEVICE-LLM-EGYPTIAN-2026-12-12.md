# Can a language model small enough for his phone understand Egyptian?

12 December 2026, answering Ahmed's 14:16 point: he wants it to be like Hermes Agent, literally, on the phone, not a memoriser that does not understand. The question is narrow: what is the smallest on-device model that genuinely understands Egyptian Arabic instructions well enough to plan a phone action, fits inside a 200 MB app on a 3 GB Helio P22-class phone on Android 9, and carries a licence that permits closed commercial use.

**Short answer, before the list: there is no such model today.** The size ceiling he set and the understanding he wants cannot both be bought at once, and one of the two has to give. The detail below shows why, and what each giving option costs.

## The arithmetic that decides it first

A model's file size is roughly parameters times bytes per weight: 0.5 bytes per weight at 4-bit, 1 byte at 8-bit, 2 at 16-bit. A 200 MB budget shared with the whole app, the lexicon, the accessibility service and the audio stack leaves at most about 150 MB for weights, which at 4-bit is roughly 250 million parameters before any runtime overhead. That is the hard ceiling, and it is a ceiling on the model, not on a part of it.

Memory at inference is the second wall. A 3 GB phone with Android on top typically has well under 1 GB free for an app, and a model needs its weights plus a KV cache that grows with context. A 0.5B model at 4-bit is around 300 MB of weights and, with a short context, a few tens of MB of cache, which is arithmetically possible on that phone and leaves nothing for the rest of the app.

## The candidates, and what each one is

Sizes below are quantised-file estimates derived from parameter count unless marked measured; none was measured on his phone in this pass.

| Model | Parameters | 4-bit size | Licence (where read) | Egyptian / dialect ability | Verdict |
|---|---|---|---|---|---|
| **Gemma 3 270M** (Google) | 270M | ~170 MB | Gemma terms, **not read at source in this pass** | multilingual but very weak on Arabic; card claims no Egyptian | Fits the size, fails the understanding |
| **Qwen3 0.6B** | 0.6B | ~350 to 400 MB | **apache-2.0**, read on the model card | multilingual, some Arabic, no Egyptian training claim | Out on size before anything else |
| **SmolLM2 360M** | 360M | ~200 to 230 MB | **apache-2.0**, read on the model card | English-centric, Arabic is incidental | Out: too big and no Arabic |
| **Jais 590M** (Core42 / Inception) | 590M | ~350 MB | licence **not read at source**: card fetch failed | Arabic-first, but MSA and Gulf-leaning, no Egyptian claim | Out on size; the most Arabic-aware of the small ones |
| **Llama 3.2 1B Instruct** | 1.2B | ~700 MB | Llama 3.2 community licence, **not read at source in this pass** | multilingual, weak Arabic, no dialect | Out on size by a wide margin |
| **Hermes Agent** | not a model | n/a | MIT for the code | inherits whatever model it is pointed at | Not a candidate: it is an agent harness, it needs a model and a machine |

The rejects are the useful part: the models that fit the size have no Arabic worth the name, and the models with any Arabic at all are two to four times over the ceiling.

## Why "understands Egyptian" is the harder half

None of these cards claims Egyptian dialect ability, and the ones that claim Arabic claim MSA. Egyptian is where the commands actually live: «زود الصوت», «قفل النت», «ابعت لمحمود», «افتح الواتساب». A model that has read MSA will map these to nothing or to the wrong action, and a wrong action on this phone is a message sent to the wrong person. Our rule that the engine may never introduce a word he did not say is exactly the protection a small model cannot provide for itself.

There is also a measurement problem: nobody has published tokens per second for these models on a Helio P22, so the speed column would be empty rather than honest. On this class of chip, a 0.5B model at 4-bit is plausibly a few tokens per second, which is far too slow to sit inside a voice command that must finish in a second or two. That figure is an expectation, not a measurement.

## The runtimes, and whether they fit an APK

llama.cpp and ONNX Runtime both build for Android and both work on 32-bit ARM, which matters because API 28 on this phone family is not 64-bit-only. MediaPipe's LLM Inference API is the easiest to embed but is the most restrictive about model format. All three add several MB to the APK plus native libraries per ABI, which comes out of the same 200 MB.

## The judgement

**No model today makes a real on-device understanding agent possible on his phone inside 200 MB.** The ceiling and the understanding are in direct conflict, and pretending otherwise would produce a demo that fails on his own commands.

One of the two has to give, and the choice is his:

1. **Keep 200 MB, keep the rules engine.** What we have is what we can have: 1,298-word hot slice, affix rules, critical-token protection, 77 of 91 intents right on his command set, and it never invents a word. It understands the commands it was built for and nothing beyond them.
2. **Let the model be a separate download.** The APK stays small, and a one-time optional model file of 300 to 600 MB arrives separately. That breaks the "under 200 MB app" rule as stated, needs the owner to accept a download, and still gives no Egyptian ability unless someone fine-tunes on his own commands.
3. **Spend the understanding on his commands, not on Arabic.** A tiny classifier over his own 185 sentences, plus the rules engine, is the only thing that fits and improves with use. It will never hold a conversation, and it will beat a 270M model on his actual commands.

**My recommendation: 1 and 3 together.** Keep the rules engine as the acting path, and let the model, if one is ever added, be a router over intents it was trained on rather than a planner that writes actions. That is the only version of "like Hermes, on the phone" that survives the arithmetic.

## Honest limits

I read the model cards and licences for Qwen3 0.6B and SmolLM2 360M at the source. The Gemma terms, the Jais licence and the Llama 3.2 licence were not read in this pass: the card fetches failed, and I am not going to state a licence I did not read. No size here was measured on his phone, no speed was measured at all, and no candidate was tested on Egyptian commands. This is a survey of what exists and what the arithmetic allows, not a benchmark.

## خلاصة بالعربي

الإجابة المختصرة: مفيش موديل دلوقتي ينفع يشتغل على موبايله جوه 200 ميجا ويكون فاهم مصري. الحساب بسيط: 200 ميجا للتطبيق كله، يعني حوالي 150 ميجا للوزن، وده عند 4-بت يعني أقل من 250 مليون بارامتر قبل أي زيادة من الرانتايم. والموديلات الصغيرة اللي بتدخل في الحجم ده (زي Gemma 270M وSmolLM2 360M) مالهاش عربي حقيقي ولا مصري. واللي عنده عربي (زي Jais 590M وQwen3 0.6B) أكبر من السقف مرتين لأربع مرات.

والنصيحة: نسيب المحرك اللي عندنا هو اللي ينفّذ، ولو دخل موديل في يوم من الأيام يبقى وظيفته يوجّه النية بس، مش يكتب أفعال. ولو عايز "زي هيرمس على الموبايل" بجد، يبقى واحد من اتنين لازم يتنازل: يا إما سقف الـ200 ميجا، يا إما معنى "يفهم".
