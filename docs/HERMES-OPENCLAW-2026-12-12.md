# هيرمس and أوبن كلاو: what they are, what is lawful, and what is worth taking

12 December 2026, answering Ahmed's 14:12 request. Read at source: the OpenClaw repository LICENSE and README, the OpenClaw FAQ page, and the Hugging Face model cards for Hermes 4 14B and Hermes 4 70B. Nothing was cloned and no code was copied into our repo. This is a reading task, and it produced ideas, not dependencies.

## 1. What he most likely means, and why

**هيرمس = Nous Research's Hermes model family (Hermes 4 today).** That is the reading I would act on. Everything Ahmed has asked about today is about what intelligence runs inside or beside the app, and Hermes 4 is the open-weight model family that has been talked about in exactly that role: an openly released model trained for instruction following and tool calling. The other candidate with that name is the Hermes JavaScript engine that React Native uses. It is a real thing, it is MIT, and it is irrelevant to this question: it runs JavaScript, it does not correct Arabic and it does not plan. A third reading, an agent framework called Hermes, I found no established project for.

**أوبن كلاو = OpenClaw, the open-source personal assistant at github.com/openclaw/openclaw.** It runs on your own machine, meets you in your chat apps, and takes models and agent harnesses as swappable plugins. The other candidate is Captain Claw, the open-source reimplementation of the 1997 platform game. It has nothing to do with any of this.

**Where it stays ambiguous, and where I would not guess:** if he meant a specific Hermes model size, the licence changes with it (below), so the size matters. If he meant something else by هيرمس entirely, the answer changes completely, and that is worth one question to him rather than a guess.

## 2. Open source, and therefore no reverse engineering

Both are open. That settles the method before any other question: reading source is lawful, faster and more accurate than reverse engineering, and there is nothing closed here to reverse. For Hermes specifically there is even less to do, because what is released is model weights and a card, not a program with hidden logic: there is no behaviour to reverse engineer, only weights to evaluate.

## 3. Licences, read at the source

| Thing | Licence, where I read it | Usable in a closed commercial Android app? |
|---|---|---|
| OpenClaw | **MIT**, in `LICENSE` in the repository | Yes, with the copyright notice kept. MIT is the most permissive of the common licences. |
| Hermes 4 14B | **apache-2.0**, on the model card at Hugging Face | Yes for the licence. The size is the wall, not the licence. |
| Hermes 4 70B | **llama3**, the Llama 3 community licence, on its model card | Not straightforwardly. It is not an open-source licence: it carries acceptable-use terms, a naming requirement, and a clause that bites at very large scale. And 70B parameters cannot run on this phone in any form. |

The licence difference inside one family is the practical point: Hermes 4 14B is Apache 2.0 and Hermes 4 70B is under the Llama licence, so "Hermes is Apache" is true only for some sizes. Anyone acting on this reads the card for the exact size.

## 4. The architecture, described so it could be rebuilt without the code

**OpenClaw** is a local-first control plane, and the shape is worth understanding even though we will not adopt it. A single Gateway process owns sessions, tools, events and channel connections; the CLI, a terminal UI and a web Control UI are all clients of that Gateway. Models and agent harnesses are plugins, so the same assistant can be driven by Claude, by Codex, or by a local model without the rest changing. Inbound messages are treated as untrusted input by default, and unknown senders must be paired before they are answered. Tools run on the host unless sandboxing is configured, which the documentation states plainly. Memory, state and credentials stay on the machine that runs the Gateway. A shared deployment carries session identity: an immutable creator, an assignable owner, and the people who prompted the session.

**Hermes** has no architecture of that kind to copy. It is a model: weights plus a card, trained for instruction following and tool calling. What one learns from it is behavioural, through evaluation, not structural through reading.

## 5. What either of them has for our actual problem

Our problem, in Ahmed's words at 12:54, is that a simple command takes too long and the app circles in thinking and fear. Three things would help: a local model driving a phone, discipline about when to call a tool, and loops that stop instead of circling.

**OpenClaw has the third and part of the second, as design ideas.** One process owns session state, so a step cannot drift into another session's context; tools are declared as plugins with a boundary, so what a tool may touch is a property of the tool rather than of the model's mood; inbound content is untrusted by default, which is the same rule our own reviews keep arriving at. Its human-in-the-loop advice for anything that sends on a person's behalf matches what we already do with confirmation.

**OpenClaw has nothing for the first.** It is a Node.js gateway that runs on a Mac, a Linux box or a VPS, and its job is to reach chat services over the network. Our app has no network at runtime and no Node. Its trust model assumes a network boundary that we do not have.

**Hermes has nothing usable on the device.** 14B parameters is roughly 28 GB in float16 before any runtime overhead; even a heavily quantized version is an order of magnitude outside a 200 MB app on a 3 GB phone. As a teacher it would be interesting, and the licence allows it for the 14B, but the owner closed the teacher route today: no paid service, no account, nothing he configures. A teacher we could run on a free GPU session is still undecided, and that is a separate decision from this document.

## 6. What we should not take, and why

- **Do not take OpenClaw's architecture as a model for the app.** A gateway with channels and network clients solves a problem we do not have, and it would add a process, a runtime and a trust boundary where we need none.
- **Do not take its default tool posture.** Tools run on the host unless sandboxing is configured. Our equivalent is an accessibility service that can press anything on the screen, which is a far sharper edge, and our rule must stay the stricter one: every action passes the same gate, and the confirmation is one-shot.
- **Do not take Hermes weights.** The 70B is out on licence and size, the 14B is out on size, and neither can run offline on his phone. Nothing about that changes with quantization at this budget.
- **Do not reverse engineer either.** Both are open, so there is nothing to reverse; doing it anyway would produce a worse copy of something we can read.

## 7. What is worth keeping

Three ideas, no code:

1. **One owner of session state.** OpenClaw's single Gateway that owns sessions and events is the same principle our merge already settled: one shared request state. Seeing it enforced by a process boundary in a shipping project is evidence the principle survives contact with reality.
2. **Tools as declared plugins with a boundary.** Each capability declares what it may touch, rather than the model deciding at runtime. For us that means each route's plan carries the exact node roles and package it may use, which is what RouteTap already does.
3. **Untrusted inbound by default, pairing before answering.** The nearest analogue on our side is an unknown sender or an unfamiliar screen: it should be treated as untrusted and asked about, not assumed.

## 8. Honest limits of this reading

I read the OpenClaw LICENSE, its README, and one FAQ page, and the model cards for two Hermes 4 sizes. I did not read OpenClaw's architecture document, its security guide, or its source. Everything above about how it plans, recovers and loops is from its own description, not from its code. The Hermes licence statement covers the 14B and 70B cards I opened; other sizes were not checked.

## خلاصة بالعربي

هيرمس اللي هو قصده على الأغلب هو موديلات Nous Research (Hermes 4)، وأوبن كلاو هو المشروع المفتوح OpenClaw بتاع المساعد الشخصي اللي بيشتغل على جهازك. الاتنين مفتوحين، فمفيش أي هندسة عكسية محتاجة: تقرا السورس وخلاص.

التراخيص: OpenClaw MIT (مقروء من ملف LICENSE)، وHermes 4 بحجم 14B ترخيصه Apache 2.0، لكن 70B ترخيصه Llama 3 community ومش مفتوح بالمعنى الكامل. يعني نفس العيلة بتراخيص مختلفة حسب الحجم.

والحاجة المهمة: مفيش حاجة منهم تتحط في التطبيق. OpenClaw جيت واي بيفتح على النت وبيشتغل بـNode، وإحنا أوفلاين ومفيش عندنا نت ولا Node. وهيرمس 14B لوحده أكبر من ميزانية التطبيق كله بأضعاف، ومستحيل يشتغل على موبايل 3 جيجا.

اللي يستاهل ناخده أفكار مش كود: إن حالة الجلسة تبقى في مكان واحد، وإن كل أداة تعلن حدودها بدل ما الموديل يقرر وقت التنفيذ، وإن أي حاجة جاية من بره تتعامل كإنها مش موثوقة لحد ما تتأكد.

---

# 9. Update, 14:16: the link Ahmed sent

He answered with a Google redirect link and the words «اقصد ده». The redirect resolved, and it lands on **Hermes Agent, by Nous Research**, at hermesagent.com, titled "Hermes AI Agent by Nous Research | Official Site".

**So it is not the model family I read earlier, and it is not the Hermes JavaScript engine. It is an agent product, and the difference matters.**

## What it is

An agent, not a model. The page sells it as "the agent that grows with you", a self-improving agent for every team member: it works in a browser, sorts an inbox and drafts replies, browses the web, runs tools, and keeps memory and skills across sessions. It is delivered in three surfaces: a hosted cloud agent that stays on when your laptop is closed, a desktop app, and a CLI. It is also sold as a subscription service with tiers at $0 (pay as you go), $20, $100 and $200 a month, with hosted tools and a cloud machine of 4 to 8 GB RAM in the paid tiers.

**What it is not:** it is not a phone agent. Nothing on that page runs on Android as an on-device agent, and the desktop and cloud surfaces assume a machine far larger than his.

## Open source, and the licence read at source

Yes, open source. `NousResearch/hermes-agent` on GitHub, and the `LICENSE` file in the repository is **MIT, Copyright (c) 2025 Nous Research**, read at the file itself. MIT permits use in a closed commercial app with the notice kept.

One qualifier sits at the bottom of that same licence file, and it is the kind of thing that is missed when a licence is summarised: open-source forks and redistributions need their own Google Cloud OAuth client and must not reuse Nous Research's, and the MIT grant covers the source code only, not their registered credentials. That does not affect reading the code or re-implementing an idea. It would matter if we ever redistributed their build.

So the paid tiers are the hosted service, not the software. The software is free to read and free to reuse.

## What it actually is, technically

The installer pulls Python 3.14, Node.js, npm, pnpm, ripgrep and FFmpeg, which tells you the shape: a desktop and server stack, not a mobile one. Its own README describes the parts that are worth our attention:

- a **closed learning loop**: agent-curated memory with periodic nudges, autonomous skill creation after complex tasks, and skills that improve during use, with FTS5 full-text search over stored knowledge;
- **subagents**: isolated workers spawned for parallel workstreams, with their own provider, model and limits;
- **trajectory generation**: batch runs that produce trajectories for training the next generation of tool-calling models.

## What this changes about my earlier answer

The earlier section was about Hermes the model family, and it stands as written for the weights. But the thing Ahmed meant is an agent, and an agent's architecture is exactly what our problem is about. Three ideas in it map onto our open questions:

1. **Skill creation and skill improvement after a task succeeds.** This is the same shape as our routes: a successful path should become a named, reusable thing, and it should improve with use. Our version must stay bounded by the confirmation and verification rules we already have.
2. **FTS5 over stored knowledge.** A small, offline, SQLite full-text index for the knowledge base is the cheap retrieval shape we already chose, and seeing it used in a shipping agent of this kind is support for it rather than news.
3. **Subagents with their own limits.** Our pipeline has no subagents and should not grow any on a 3 GB phone, but the principle behind them is ours already: a bounded worker with a declared budget, not one loop that keeps thinking.

## What we still should not take

- **Not the stack.** Python, Node, pnpm and FFmpeg are four runtimes we cannot ship in a 200 MB APK.
- **Not the hosted product.** Its cloud agent and its subscription tiers are exactly what Ahmed ruled out at 13:54: nothing paid, nothing he configures.
- **Not the learning loop as written.** Agent-curated memory that rewrites itself and skills that self-improve during use is a design that assumes an operator watching. Ours must be bounded by evidence, with the rollback and decay rules the builder is putting in.
- **No reverse engineering.** It is MIT and public: read the source, cite the file, re-implement the idea in our own code.

## Honest limits of this update

I read the product page the link resolved to, the repository's `LICENSE`, and its `README`. I did not read its source, its agent loop, or its sandboxing implementation, so everything above about how it plans and recovers is from its own description. The $20/$100/$200 figures are from its pricing table on that page today.

## خلاصة بالعربي

اللينك اللي بعته فتح على Hermes Agent بتاع Nous Research، وده مش الموديل اللي كنت كتبت عنه، ده أچنت كامل: بيشتغل في البراوزر وفي ديسكتوب وفي CLI، وبيشتغل على السحابة كمان، وبيدفع له اشتراك 20 و100 و200 دولار في الشهر.

بس الكود نفسه مفتوح: الريبو NousResearch/hermes-agent وملف الـLICENSE فيه MIT، يعني ينفع نقراه وناخد منه الأفكار، ومينفعش نربطه في التطبيق لأنه Python وNode وpnpm وFFmpeg، ومفيش منه حاجة على الموبايل.

اللي يستاهل ناخده أفكار: إن المسار الناجح يتحول لمهارة اسمها معروف وتتحسن مع الاستخدام، وإن البحث في المعرفة يبقى FTS5 صغير أوفلاين زي اللي إحنا اخترناه، وإن أي شغل يتقسم لعاملين ليهم سقف واضح بدل حلقة واحدة بتفكر كتير. واللي مش هناخده: الاستاك نفسه، والخدمة المدفوعة، وحلقة التعلم اللي بتعيد كتابة نفسها من غير رقيب.
