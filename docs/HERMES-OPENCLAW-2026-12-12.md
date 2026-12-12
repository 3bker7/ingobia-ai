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
