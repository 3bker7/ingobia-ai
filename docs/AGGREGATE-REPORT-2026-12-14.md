# The model question, put together: one report instead of five documents

14 December 2026. This is the aggregate Ahmed asked for on 12 December at 11:46: one document that answers "can
this app understand Egyptian on his phone", pulling together `docs/ON-DEVICE-LLM-EGYPTIAN-2026-12-12.md`,
`docs/TRAINING-KNOWLEDGE-2026-12-12.md`, `docs/PC-LINKED-MODE-2026-12-12.md`,
`docs/HERMES-OPENCLAW-2026-12-12.md` and `docs/CHATGPT-SCENARIO-MAP-2026-12-12.md`. Each of those is the working
paper; this is the answer and the reasoning, with the limits named.

## The short answer

**No model that fits his phone understands Egyptian today, and the two things he asked for are in direct
conflict.** 200 MB for the whole app leaves about 150 MB for weights, which at 4-bit is under 250 million
parameters before any runtime overhead. The models that fit that ceiling have no Arabic worth the name; the ones
with Arabic at all are two to four times over it. One of the two has to give, and the choice is his.

So the app keeps acting through the rules engine it already has, and the model question is narrowed to routing
rather than planning. Everything below explains why, and what each alternative would cost.

## 1. Why the arithmetic decides it before any benchmark

A model's file is roughly parameters times bytes per weight: 0.5 at 4-bit, 1 at 8-bit, 2 at 16-bit. On his class
of phone, a 3 GB device running Android 9 has well under 1 GB free for an app, and inference needs the weights
plus a KV cache that grows with context. A 0.5B model at 4-bit is around 300 MB of weights: arithmetically
possible, and it leaves nothing for the rest of the app.

None of the candidate cards claims Egyptian dialect ability, and the ones that claim Arabic claim MSA. His
commands are Egyptian: «زود الصوت», «قفل النت», «ابعت لمحمود». A model trained on MSA maps those to nothing or to
the wrong action, and a wrong action here is a message sent to the wrong person.

| Model | Parameters | 4-bit size | Licence | Verdict |
|---|---|---|---|---|
| Gemma 3 270M | 270M | ~170 MB | Gemma terms, not read at source | fits the size, fails the understanding |
| Qwen3 0.6B | 0.6B | ~350-400 MB | apache-2.0, read on the card | out on size |
| SmolLM2 360M | 360M | ~200-230 MB | apache-2.0, read on the card | too big, no Arabic |
| Jais 590M | 590M | ~350 MB | not read at source | out on size, the most Arabic-aware |
| Llama 3.2 1B | 1.2B | ~700 MB | Llama community, not read at source | out on size by a wide margin |

Speed is deliberately absent: nobody has published tokens per second for these on a Helio P22, and an expected
figure written in a table becomes a fact in a week.

## 2. What we may lawfully train on, and the one red line

The distinction that matters: a licence that permits **use** does not always permit **training**, and one that
permits training does not always permit **commercial** use. Lawful and readable: AOSP `values-ar` (Apache 2.0),
Unicode CLDR `ar_EG`, Tatoeba `arz`, FineWeb-2 `arz` (ODC-By), HPLT (CC0), Mozilla Common Voice `ar` (CC0), and his
own recordings. Wikipedia `arzwiki` is CC BY-SA, where training is permitted and whether the weights are an
"adaptation" is untested anywhere: that is the true state, not "fine".

The red line is the one his own rule already set, and it is in the providers' terms rather than in folklore:
OpenAI's terms forbid using output "to develop models that compete with OpenAI", and Anthropic's commercial terms
forbid training competing models. Both were read at the source page on 12 December. Nothing from ChatGPT goes
into training here, and that is now a licence fact and not only his preference. Gemini's terms were not read in
that pass and are not claimed either way.

## 3. What a model we trained ourselves could actually know

His command domain, the app names and their variants in his language, and the error patterns of his own speech,
which is the one thing no public corpus has. Not general knowledge, not conversation. Pretraining from scratch on
a CPU is not a plan: 100M parameters needs on the order of 10^20 operations, which is years of laptop CPU.
Fine-tuning a small open-weight model on a few thousand of his sentences is practical, and retraining a rules
table or a classifier is minutes.

## 4. The PC on the same network

Real, free, no account: Ollama or LM Studio on the PC, an OpenAI-compatible endpoint, a plain HTTP call from the
phone. A 7B at 4-bit is realistic on an ordinary laptop; larger needs a machine he probably does not have. It
never touches the internet, and the model sees only what the app sends it.

The failure that will actually happen is not the PC being off, it is AP isolation: many home routers, including
the ones Egyptian ISPs hand out, keep wireless clients from seeing each other, and nothing in the app can tell
that apart from a sleeping PC. So the promise has to be the small one: **the app works fully without the PC, and
the PC makes hard sentences better when it is awake.** Anything stronger breaks the first evening the laptop is
shut.

## 5. Hermes and OpenClaw

Hermes Agent is an agent harness under MIT, not a model: it needs a model and a machine. The lesson worth taking
is its skills that are created after a successful task and improve with use, which is a design idea and carries
no data obligation. That lesson is already the shape of this app's route learning: a route is written only after
the phone confirmed every step.

## 6. What this decided, in the plan

- Row 44: the corrector is built here, licence by licence, at about zero bytes because the data already ships.
- Row 42 and 43: research and reverse-engineering are done as documents; the implementation on the phone is a
  separate row and needs his device.
- Row 41: a free training account, if one is ever arranged, is still his decision and still unspent.
- Row 35: the corrector's ceiling against Google in its own domain is a later row, and it is measured, not claimed.

## Honest limits of this report

Sizes are derived from parameter counts unless marked measured, and nothing here was measured on his phone. Three
licences (Gemma, Jais, Llama) were not read at the source and are marked as such rather than stated. The speed
column does not exist because the measurement does not. The candidates were not run on his commands. This is a
survey of what exists and what the arithmetic allows.

## خلاصة بالعربي

**مفيش موديل يدخل في ٢٠٠ ميجا ويفهم مصري، والاتنين مش ممكنين مع بعض.** السقف بيسيب حوالي ١٥٠ ميجا للوزن، واللي بيدخل فيه مالهوش عربي حقيقي، واللي عنده عربي أكبر من السقف مرتين لأربع. فالتطبيق بيفضل ينفّذ بالمحرك اللي عنده، والموديل — لو دخل يوم — وظيفته يوجّه النية مش يكتب أفعال.

الحاجات اللي نقدر نتعلم منها قانونًا: نصوص أندرويد المفتوحة، وتتابعا، وفيكيبيديا بشرط المشاركة، وتسجيلاته هو. والخط الأحمر اللي هو قاله أصلًا بقى حقيقة في الشروط: مخرجات ChatGPT وClaude ممنوع يتدرب عليها موديل ينافسهم.

والكمبيوتر على نفس الشبكة حل حقيقي ومجاني، بس أشهر عطل مش إن الكمبيوتر مقفول — إن الراوتر بيمنع الأجهزة تشوف بعضها. فالوعد الصادق: التطبيق شغال لوحده بالكامل، والكمبيوتر بيحسّن الجمل الصعبة لما يكون صاحي.
