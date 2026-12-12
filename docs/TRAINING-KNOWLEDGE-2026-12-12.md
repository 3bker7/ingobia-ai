# What knowledge we can lawfully absorb into a model we train ourselves

12 December 2026, answering Ahmed's 14:18 correction: we train our own model, so the question is not which model to adopt but what existing knowledge we may lawfully absorb, and what we may not.

## 1. Data we can lawfully train on

The distinction that matters, and the one that is usually missed: a licence that permits **use** does not always permit **training**, and a licence that permits training does not always permit **commercial** use. Every entry below is scored on both.

**Read at source today: none of them.** The list comes from the corpus pass earlier today, where the licences were cited from the web by the model that found them. Until someone opens the licence file itself, treat every line here as a lead, not as clearance. That is the same standard I applied to the corrector survey and it applies harder here, because training on a corpus we are not cleared for taints the model itself.

| Corpus | Licence (claimed, not read at source) | Size | Covers training? | Covers commercial? |
|---|---|---|---|---|
| AOSP `values-ar` strings | Apache 2.0 | thousands of UI strings | yes, Apache grants any use | yes, with notice |
| Unicode CLDR `ar_EG` | Unicode License v3 | small, structured | yes | yes, with notice |
| Wikipedia `arzwiki` (Egyptian) and `arwiki` | CC BY-SA 4.0 and GFDL | millions of words | yes, training is a permitted use; attribution and share-alike attach to adaptations | yes, but share-alike on the corpus and its adaptations |
| Tatoeba `arz` and `ara` | CC BY 2.0 FR, some CC0 | about 1,600 Egyptian sentences | yes | yes, with attribution |
| FineWeb-2 `arz` | ODC-By 1.0 | large web crawl | yes | yes, with attribution; underlying page rights are the crawl's problem, not the licence's |
| HPLT | CC0 on the packaging | very large | yes | yes |
| Mozilla Common Voice `ar` | CC0 | speech, hours | yes | yes |
| His own recordings and commands | his own | small, the most valuable | yes | yes |
| Sentences we generate from our own grammar and app inventory | ours | as large as we make it | yes | yes |

Two honest warnings. **CC BY-SA is the one people argue about**: training is clearly permitted, but whether the resulting weights are an "adaptation" that must be shared alike is untested in court anywhere. A commercial closed-source model trained on Wikipedia is common practice and legally unsettled; that is the true state, not "fine". **ODC-By and CC0 on a crawl** clear the compilation, not necessarily every page inside it.

## 2. Data we cannot, including the assumption that hurts people

**Outputs of closed models are not free to train on.** This is the red line, and it is in the terms rather than in folklore. Verified today, quoted from the providers' own pages:

- **OpenAI Terms of Use** prohibits: "Use Output to develop models that compete with OpenAI." (openai.com/policies/terms-of-use)
- **Anthropic Commercial Terms**, D.4 Use Restrictions: the customer "may not and must not attempt to (a) access the Services to build a competing product or service, including to train competing AI models or resell the Services except as expressly approved". (anthropic.com/legal/commercial-terms)

Both were read at the source page today. Google's Gemini API terms I did not read in this pass, so I am not going to state what they say: **unverified**.

Also out, on the corpus side: LDC catalogues (paid membership, per-corpus agreements), MADAR (non-commercial research licence), MGB-3 (research only), QALB and AOC (non-commercial, and built on news comments), QADI and anything else hydrated from X (the platform's terms forbid redistributing the content, and it needs a paid API), OSCAR (account-gated, which Ahmed ruled out anyway), and SHAMI (Apache 2.0, so lawful, but Levantine: it would teach the model the wrong dialect for his phone).

## 3. Knowledge we can absorb without data

These cost no corpus and no permission:

- **Distillation from an open-weight teacher.** A larger open-weight model can label or generate training pairs for a small one, and that is lawful when the teacher's licence permits it. It is also the route Ahmed closed today, because it needs a GPU session someone has to arrange.
- **Quantisation.** Knowing how to compress a trained model to 4-bit is knowledge, not data, and it is what makes any of this fit a phone at all.
- **The small-model recipes**: a narrow vocabulary, a short context, a task-specific head, heavy data augmentation from an error model, and evaluation on held-out real examples. This is how a 100 to 300M model does one domain well.
- **The architectural lesson from Hermes Agent**: skills that are created after a successful task and improve with use. That is a design idea, not data, and it is MIT licensed.

Which of these work with no account and no rented GPU: quantisation and the small-model recipes, fully. Distillation, only if a free session is arranged, and that is undecided.

## 4. What a model we train ourselves, at his ceiling, can realistically know

His command domain. The app names and their variants in his language. The error patterns of his own speech, which is the one thing no public corpus has. Not general knowledge, not conversation, not a topic it has never seen. That is the same limit he already accepted for the corrector, and it does not change because the artefact is now a model rather than a table.

## 5. The honest cost of training, without a rented GPU

- **Pretraining from scratch on a CPU is not a plan.** A 100M-parameter model needs on the order of 10^20 to 10^21 training operations to be worth anything; a laptop CPU does maybe 10^11 per second on a good day, which is years. This is the wall, and it is arithmetic, not pessimism.
- **Fine-tuning a small pretrained open-weight model on a few thousand of his sentences is practical.** Hours on a laptop CPU for a classifier-sized model, and it can be repeated per error class. This is the only training that fits "no account, no rented GPU".
- **Retraining a rules table or a classifier on new evidence is minutes.** That is what makes the loop usable: fix the largest error class, retrain, re-measure on the same 91.

## 6. The judgement, and it is not an encouraging one

**Training our own model is the right route only for routing, and only as fine-tuning of an existing small open-weight model. Training one from scratch is not viable here, and even a fine-tuned one will plateau below the rules engine on the thing he actually complained about.**

The reason is data, not effort. His domain has 185 commands and 91 measured sentences. A model trained on that learns his vocabulary and his errors, which is genuinely valuable and is exactly what a rules engine cannot do alone. But the planning, the ordering of steps, the decision to ask, and the refusal to invent an action are not learned from 185 examples; they are written as rules, and they are already written. Spending the effort on a model that then has to be constrained by the same rules buys nothing that the rules plus a learned error model does not already buy, and it adds a 200 MB budget problem that does not exist today.

**So: rules engine plus a learned error model plus a dictionary of his own words is the better spend.** The model's place is a small classifier that says which of his intents a repaired sentence is, trained on his sentences and improved as he uses it. That is a model we can train here, today, without an account, and it is the only one the arithmetic and the data support.

## Honest limits

No corpus licence in section 1 was read at source in this pass; they carry the citations of the pass that found them and are marked as leads. The two prohibitions in section 2 were read at source today and quoted. Google's terms are unverified. The training-cost figures are order-of-magnitude reasoning, not measurements on his machine. No model was trained in this pass.

## خلاصة بالعربي

اللي ينفع نتعلم منه قانونياً: نصوص ترخيصها بيسمح بالتدريب والاستخدام التجاري، زي AOSP (Apache 2.0)، وCLDR، وويكيبيديا بالمصري والعربي (CC BY-SA)، وتاتويبا (CC BY)، وFineWeb-2 (ODC-By)، وHPLT وCommon Voice (CC0)، وكلامه هو نفسه وتسجيلاته. بس تحذير: ولا واحد من التراخيص دي اتقري من المصدر النهاردة، فهي دلائل مش تصريح.

واللي مينفعش: مخرجات الموديلات المدفوعة. دي مش رأي، دي في الشروط نفسها: OpenAI بتمنع استخدام المخرجات عشان تبني موديل ينافسها، وAnthropic في البند D.4 بتمنع إنك تستخدم الخدمة عشان تدرّب موديل منافس. وكمان LDC وMADAR وMGB-3 وQALB وAOC وأي حاجة جاية من تويتر.

والتدريب من الصفر على جهاز عادي مش خطة أصلاً: الحساب بيطلع سنين. اللي ينفع هو تدريب إضافي (fine-tune) لموديل صغير مفتوح على كلامه هو، وده بياخد ساعات وينفع يتكرر.

والحكم بصراحة: موديلنا الصغير يستاهل بس في حاجة واحدة، إنه يحدد النية. أما التخطيط والترتيب وقرار إنه يسأل وإنه ما يخترعش فعل، فدي قواعد مكتوبة، ومكتوبة عندنا بالفعل. فالأحسن نصرف المجهود على محرك القواعد مع موديل صغير للأخطاء والنية، مش على موديل من الصفر.
