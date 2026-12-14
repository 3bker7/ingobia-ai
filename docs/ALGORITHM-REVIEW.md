# Algorithm review — plan row 29

Outside reader: Gemini, in the session already used on this project, 14 December 2026, given
`docs/ALGORITHM-REVIEW-PACKAGE.md` and the whole of `docs/ALGORITHM.md`. It answered in Arabic, which is the language
that document's subject speaks; the reply follows verbatim and our verification is underneath.

## What we checked in the tree

- **Its first headline claim does not hold in today's tree.** It says the app treats itself as free after about 400ms
  and can accept a second command while the first is still running. `busy` is cleared in a `finally` block
  (`ListeningService.java:255-256`), not by a timer, so the next command waits for the work to finish or fail. The
  claim was true of the tree the document describes (5.41); it is not true of this one. That is a staleness in
  `docs/ALGORITHM.md`, not a defect in the code.
- **Its second headline claim does not hold either.** It says the local model runs before the compound-sentence split,
  so half of a two-part command could be executed and the other half dropped. In this tree `Split.compound(said)` is
  checked at `ListeningService.java:474`, well before the model path at `:520`. The document's order is stale; the code
  already does the right thing first.
- **Its third claim holds.** `Gate.check` (`Gate.java:19-27`) tests `THIN` (fewer than three non-space characters)
  before `OWN_WORDS` (the app's own sentence coming back), so a short echo of the app's own voice is refused as "too
  short" rather than recognised as an echo. The reader is right that the order should put the app's own voice first,
  because knowing the sound was ours is more useful than measuring its length. It is a one-line reorder and it is the
  only thing in this review that is a defect in the code rather than in the document.

## What this review actually found

The document is the artefact that was wrong, not the pipeline: two of the three headline findings are places where
`docs/ALGORITHM.md` still describes 5.41 and the code has moved on. That is worth more than it sounds, because the
document is what a builder implements to and what a reviewer checks against, and it has now been shown to lag the tree
in at least two decisions. The honest conclusion is that it needs to be re-derived from the code, not patched.

---

Gemini
New chat
Library
Images
Scheduled
Daily brief
More
Notebooks
New notebook
Ingobia AI - Egyptian Arabic intents (sourced)
WhatsApp route shapes (Android)
Messenger and Telegram route shapes (Android)
All notebooks
All
Antigravity SDK & Ollama
برومت نظام مطعم
تشغيل n8n محلياً
مراجعة خوارزمية إنگوبيا AI
Ingobia AI Review
Noor Al-Shaab Economy Launch Audit
تشخيص مشاكل مشروع نور الشعب
قراءة أشعة الأسنان
Missing Test Evaluation
Android Apps Lists
قوالب مسارات التطبيقات
خطط مسارات تطبيقات أندرويد
Android Assistant Architecture
Intent Model Refactoring
Android Voice Agent Architecture
Ingobia AI Review
Ingobia AI Review
Voice Assistant Architecture
Android Cloud Code Review
Voice App Review
Vosk Android Migration
Ingobia Code Review
Voice Engine Review
ثغرات حماية تابلت الوزارة
تقرير فحص اللعبة
تحليل تدفق n8n
Ahmed Nasr
Conversation with Gemini
You said Plan row 29: an algorithm review of an Android app called Ingobia AI. Below is the package, then the…

Plan row 29: an algorithm review of an Android app called Ingobia AI. Below is the package, then the pipeline document it is about, in full. Check the document against the code as described in the package, and answer the three questions with numbered findings - file and line for the code, paragraph for the document, what it costs the user, smallest change. Say plainly when a claim in the package or the document does not hold.




--- BEGIN PACKAGE ---




# Package for plan row 29: the algorithm review




`docs/ALGORITHM.md` is the pipeline from the words he says to the action on the screen: every decision point, its

inputs, its threshold, what stops it, and the state carried between steps. It was written against `9b00dc0` (5.41) and

says so in its first paragraph. The tree has moved a long way since, and that is the first thing this review has to

deal with.




## What changed after the document was written




Every one of these is a behaviour change on the path the document describes, and each has a plan row:




- **The tap decision moved.** `Touch.decide` used to describe the gate; nothing called it. The rules now run in

`RouteTap.decide`: the app in front, a money app (`MONEY_APP`), and a screen that moved since the step before

(`MOVING_SCREEN`), each with a sentence. Row 120.

- **The tap matcher asks instead of guessing.** When the exact label is not on screen and the rules propose exactly one

control, the app offers it as a choice and taps only on his press; more than one, it asks which. `TapAsk`. Row 95.

- **The corrector's reach is labelled, not assumed.** `Mistake` names the kind of a (heard, meant) pair and says

whether it is in reach, needs grammar, needs another tool, or must not be touched. Row 54.

- **A word he said is never changed into one he did not.** The 65 sentences in `data/his-correct.tsv` come back exactly

as said, asserted by `test/HisCorrectTest`. Rows 109-118.

- **The trail masks what it stores**, a name he actually has and any phone number (`LogMask.trail`, `NameBook`), and

`SafeLog` keeps only codes, ids and small numbers. Rows 25, 27.

- **The measurement instrument works**, so numbers quoted in the document can be reproduced on a device: five answered

gestures at p50 46ms, `canPerformGestures=true`.




## What the review is asked




1. **Where the document and the code disagree**, with the line in each. The document is the thing a builder implements

to and a reviewer checks against, so a stale paragraph is a defect of the same weight as a wrong rule.

2. **Where a documented decision is wrong on its own terms**: a threshold with no evidence behind it, a stop that can

never fire, a state variable that two steps write, a decision made on one read where the rule says two.

3. **The order of the stops.** If two refusals can both apply to one utterance, which one speaks to him, and is that

the one that tells him the most useful thing?




Answer with numbered findings: the file and line for the code, the paragraph for the document, what it costs him, and

the smallest change. Where the document is right and the code matches, one line saying so. Where a claim in this

package does not hold, say that plainly - a previous review in this project was misled by a claim of mine, and the

correction was worth more than the finding.




--- END PACKAGE ---




--- BEGIN docs/ALGORITHM.md ---




# The algorithm, end to end




From the words he says to the action on the screen. Every decision point, its inputs, its threshold, what stops it, and the state carried between steps. Written against `9b00dc0` (5.41) so the builder can implement to it and a reviewer can check the code against it.




Read it as a pipeline. A sentence enters at A0 and either reaches an action at E, or stops at one of the numbered stops with the sentence he is told.




---




## A0. Capture




- **Input**: the microphone, while `ListeningService` holds a foreground service of type `microphone`.

- **State set**: `sessionAtStart = engine.session()` at the moment capture begins (`ListeningService.java:131, 141`). This is the identity of *this* utterance and nothing else may change it while capture runs.

- **Stop**: none. No session id, no command.




## A1. The gate — five refusals, in this order




`Gate.check(sessionAtStart, engine.session(), SpeechGate.muted(), text)` (`Gate.java:19-27`):




| Order | Condition | Code | Why it exists |

| --- | --- | --- | --- |

| 1 | `sessionAtStart < 0` | NO_SESSION | no listening session was opened |

| 2 | `sessionAtStart != engine.session()` | STALE | a result from an older utterance |

| 3 | `SpeechGate.muted()` | MUTED | the app is speaking, or spoke within its grace |

| 4 | `Echo.tooThin(text)` — fewer than 3 non-space characters | THIN | a stray sound |

| 5 | `Echo.isHallucination(text)` — exact match on the known Whisper inventions | GHOST | the engine invented it on silence |

| 6 | `Echo.isOwnVoice(text)` — the transcript *contains* one of the app's own sentences | OWN_WORDS | the app heard itself |




- **Stop**: any of the six. Today the refusal is silent — `Gate.reason()` exists and is never spoken (`ListeningService.java:244`). That is a defect, not a design.




## A2. Normalisation




- `NameSlot.norm(Normalize.of(text))`: harakat and tatweel dropped, أ/إ/آ→ا, ة→ه, ى→ي, ؤ→و, ئ→ي, whitespace collapsed (`NameSlot.java:24-43`).

- Everything downstream compares in this form. The original text is kept for the message body and for the log.




## A3. The parser decides first




- `CommandParser.parse(text)` → a `Command` with a type: CALL, DIAL, OPEN_APP, WA_STATUS, WA_MESSAGE, SEARCH_IN, LAST_CALL, MISSED_CALLS, or UNKNOWN.

- **Confidence rule**: `confident = (local != null && !freeTextNeedsModel(local))` (`ListeningService.java:329`).

- If confident → A7.

- If not → A4, A5, A6 in that order, then A7.




## A4. Memory before intelligence




- `fromHabits(said)`: a phrase he has completed before, replayed without asking any model (`:390-397`). Chosen deliberately before the model so a known sentence never costs a classification.




## A5. The intent model — only if the switch is on




- `modelLive()` reads `model_live`, default **false** (`:755-759`). Read at two call sites (`:342`, `:653`) and nowhere else.

- `IntentModel.classify(said)`:

- features = unigrams and bigrams of the normalised text, stop words removed, numbers collapsed to `#NUM` (`IntentModel.java:314-343`);

- repair before scoring: one edit away from exactly one known word, or one split into exactly two known words, and only when the sentence contains an anchor word it already knows (`Repair.java:33-82`, `IntentModel.java:324-328`);

- score per intent = `min(1.0, Σ weight·decay·idf·(bigram?1.5:1)) / REFERENCE_WEIGHT` (`:399`); a word owned by one intent carries idf 1.0, shared by three carries 0.33 (`:258-264`);

- **threshold** `0.45` by default, replaced by `calibrate()` (`:34`, `:423-437`);

- **margin** `1.02`: the winner must lead the runner-up by 2% or the model refuses (`:36`, `:409`).

- `sure()` false → stop the model path, keep going to A7 with the parser's answer (or none).

- `sure()` true → `IntentRoute.from(intent, said)`; if that yields no command, `Assist.decide(...)` answers directly (calculator, notes, clock, alarm, timer, reminder) — the four that create something go through `ConfirmAssist`.




## A6. A compound sentence




- `Split.parts(said, reader)`: split at a `و` that stands alone or at a strong joiner (`وبعدين`, `ثم`, `بعد كده`), **only when both halves are commands the app already knows** (`Split.java:47-74`). Depth capped at 4.

- `reader()` asks the parser, then — only if `modelLive()` — the model (`ListeningService.java:645-660`). With the switch off, a half the parser does not know stays unknown.

- If the split fails and `Split.compound(said)` is true (a strong joiner, or `و`+verb), the whole sentence is refused: «الجملة دي فيها أكتر من طلب، ومقدرتش أفصلها» (`:106-115`). Running half of what he asked is never the answer.

- Each part becomes an `Action`; only CALL, OPEN, STATUS, SEND, SEARCH can be steps (`SplitPlan.java:141-151`). Any part that cannot be a step refuses the whole plan.




## A7. Who and which app




For every CALL or SEND step, before anything is shown:




1. `Recipient.split(raw, lookup)` — find the first trigger word (`رسالة`, `مسج`, `ابعت`, `بعت`, `بلغ`, `قول`, send, message, tell, text), skip fillers, then try **one, two and three** words against the contact list; keep the candidates that resolve to exactly one person; use the longest (`Recipient.java:54-96`).

2. Two different people among the candidates → AMBIGUOUS, he is asked which (`:69`). Never the first of a tie.

3. The preposition ل/ب/ك is stripped **only** when the word as spoken resolved to nobody (`:63-68`), so «كريم» is not turned into «ريم».

4. `Contacts.find2` returns the person and the number; several people with the same name → he chooses (`PlanRun.java:58-65`).

5. For CALL: `Dial.whyNot(name, number)` — a missing number, a short number, or a number that is not dialable stops the step with its own sentence (`PlanRun.java:69`).

6. For OPEN or SEARCH: `Apps.resolve` — exact name or alias, then partial with one candidate, then the installed label, then one letter of tolerance, else nothing (`AppDictionary.java:120-213`). Never a long list: at most three choices.




## A8. The confirmation




- The whole plan is resolved **before** the screen opens: names from his contacts, apps from his app list, text exactly as he dictated (`PlanRun.java:48-83`).

- `Pending.put(plan)` → an id; `ConfirmPlan` shows the plan and the note; the plan that runs must equal the plan on screen byte for byte (`ConfirmPlan.java:281-286`); the token is taken once and expires after 120 s (`Pending.java:31-37`).

- One step whose verb is OPEN and nothing else runs without a screen (`Brain.needsConfirm` returns false only for OPEN) (`Brain.java:54-57`).




## A9. Execution — the five step types




| Step | Sequence | Stops |

| --- | --- | --- |

| OPEN | `AppIndex.hitFor(target)` → `startActivity` | not found / cannot open |

| CALL | `Dial.whyNot` → CALL_PHONE permission → `ACTION_CALL` | each with its own sentence |

| SEND | service alive? → `sendMessage(number, text)`: wait for `com.whatsapp*` in front, open the chat, find the edit box **whose hint says message**, set the text, find the send control, press it, then prove the box is empty (`WhatsAppStatusService.java:301-381`) | wrong package (waits), wrong screen («دي مش شاشة شات»), no send button after 6 s, typed-not-sent |

| STATUS | `postStatus(text)`: the same package discipline, the status composer, then the post control | service absent, not posted |

| SEARCH | `typeSearch` (only a SEARCH step may type, only an EDIT node whose recorded label says search, only one node by full id, package must match — `Typing.java:233-247`, `WhatsAppStatusService.java:435-455`) → else a deep link → else learn the way in once, inside bounds | no field, no deep link, explorer refused |




A failing step stops the plan and says which step it was and what did not run (`PlanRun.java:152-164`).




## B. The cloud path — when nothing local understood him




1. `CloudApps.choose(said, labels)` decides what may leave: **nothing** about his apps if his sentence names one; at most **3** matching labels if it names none; a **count** if none match (`CloudApps.java:45-68`).

2. `Cloud.chat(...)` with a 4 s connect timeout and a read timeout; a timeout falls back to the local parse rather than dropping the command (`BrainRun.java:79-87`).

3. `Brain.parsePlan(reply)`:

- **7 verbs only** — CALL, OPEN, STATUS, SEND, SEARCH, ASK, SAY (`Brain.java:19-21`);

- an unknown verb refuses the **whole** plan, not the step (`:161`);

- SAY or ASK cannot be mixed with steps (`:165-167`);

- at most **5** steps; more is truncated with a visible note (`:188-192`);

- every name is resolved locally afterwards (A7); the model never supplies a number.

4. Then A8, exactly as above. The model has no path to execution that a local command does not also take.




## C. The route path — an app the app has never seen




1. **What leaves**: his sentence, the goal, the package, and a skeleton of the screen in front — roles, id tails, grid cells, flags, and a type marker instead of any text (`RoutePrompt.java:17-34`, `Skel.java:14-49`).

2. `RoutePlan.parse`: package must look like a package; 1–8 steps; each step needs a tap (id, or role+cell on a 6×10 grid), an **expectation it can check**, and a sentence ≤120 chars; a plan that asks to be remembered is refused outright (`RoutePlan.java:57-88`).

3. `RouteGate.check`: the plan's package must be the app in front, the first target must be on the screen right now, and two consecutive steps may not repeat a target (`RouteGate.java:155-178`).

4. `ConfirmRoute`: one press, 45 s auto-close, the plan decoded from the token the screen was given.

5. `RouteExec.run`: for each step — tap → wait 700 ms → read the screen → `Expect.check` → continue or stop. A miss stops everything and the run is not learnable (`RouteExec.java:35-61`). **Gap, audit S1/S2:** `tap()` itself applies no package check and no `SafetyGate`, so the promise "the app is still the one I think it is" is made at the gate and not kept at the tap.




## D. The explorer — learning a way in




1. `SafetyGate.refuse(expectedPkg, foregroundPkg, systemWindow, node)` — the app in front must be the expected one, the node visible, enabled, clickable, not editable, not checkable, not dismissable, not inside a form or a confirmation, not in a destructive context, and its navigation score must reach 85 (`SafetyGate.java:112-129`, `NAV_MIN` at `:64`).

2. `Walk.decide`: settle 800 ms after a press, one step gets 8 s, two retries, then he is offered the two real choices (`Walk.java:167-236`). An EDIT node is never pressed (`:222-224`).

3. `Dest.find`: evidence classes in order — exact id, exact description, exact label, partial; a partial must reach 80 to count; a tie is broken by evidence, then parent text, then clickability, then group membership, and otherwise it is AMBIGUOUS (`Dest.java:135-200`).

4. Learning: `RouteState.PROPOSED → OBSERVED` on one clean observation, `CONFIRMED` after three. **Gaps:** `noteSuccess` is called with a null screen (S12).




> **Correction, 12 December 2026.** This line used to read "`Routes.observe` always passes `newSession=true` (audit S3)". That is not what the code does: `Routes.observe` computes `boolean fresh = RouteState.newSession(stored, SESSION)` at `Routes.java:49` from a per-process token built at `Routes.java:19`, so repeats in one run do not advance the count (`Routes.java:51`), and `RouteState.mayAct` (`RouteState.java:62`) requires his press for `CONFIRMED` as well. S3 as originally worded was wrong; the property it asked for already holds and `test/RouteStateTest.java` now pins it. `docs/AUDIT-2026-12-12.md` row S3 was right all along. See `docs/MERGED-ALGORITHM-2026-12-12.md`.




## E. Learning — what the app remembers




- Only a `done(ok=true)` teaches: `Habits`, `IntentModel.learn(intent, phrase)`, and `Lessons.success` (`ListeningService.java:827-845`).

- **Closed, audit S4, 12 December 2026 (`ac748d9`):** the status path used to report `done(true)` when the confirmation screen *opens* (`Runner.java:262`). It now looks for the mark a posted status leaves (a "just now" stamp) and only that counts as success; an unreadable screen is `UNKNOWN` and never `OK` (`StatusProofTest`, 12 checks).

- A failed expectation teaches nothing and is recorded with its reason (`Lessons.failure`).




---




## The state carried between steps




| State | Lives in | Reset by |

| --- | --- | --- |

| utterance identity | `sessionAtStart` | each capture |

| mic mute | `SpeechGate.mutedUntil` | 8 s ceiling, or the speech end plus grace |

| busy / one command at a time | `ListeningService.busy` | the command's `done`, or 400 ms after `run()` |

| the plan awaiting a press | `Pending` (id → plan, 120 s) | one take, expiry, or cancel |

| a send in progress | `WhatsAppStatusService`: `body`, `chatNumber`, `messageMode`, `typed`, `sent`, `deadline` | the next `sendMessage`/`postStatus` — **no mutual exclusion** (audit S15) |

| a route walk | `walkMap`, `walkRetries`, `lastPressAt` | the end of the walk |

| refusals per screen | `RouteSession.failures` | process death; the success reset is broken (S12) |

| route trust | `Routes` prefs, one row per package+goal | an app update (to PROPOSED) |

| learned phrases | `Habits`, `Lessons`, `IntentModel` | the wipe buttons |




## The stops, in one list




NO_SESSION · STALE · MUTED · THIN · GHOST · OWN_WORDS · model unsure (threshold or margin) · compound refused · name ambiguous · name not found · number not dialable · app not found · permission missing · confirmation expired or already used · plan not identical to the screen · wrong package · wrong screen (no chat box) · no send button · typed-not-sent · status not posted · no search field · deep link failed · route plan invalid · wrong app for the plan · first target absent · loop · expectation missed · screen unreadable · step stuck after two retries · unknown node kind · edit node refused · safety risk R2/R3 · low navigation score.




--- END docs/ALGORITHM.md ---

Gemini said

يا باشا، المراجعة دي محتاجة نمسك الورقة والقلم ونمشي على الكود والدوكيومنت خطوة بخطوة عشان نطلع كل الثغرات من غير ما نقع في نفس فخ المرة اللي فاتت.

أولاً: تصحيح الادعاءات اللي في الباكدج أو الدوكيومنت (Claims that do NOT hold)

قبل ما نبدأ في الأسئلة التلاتة، لازم نحط النقط على الحروف في حاجتين مش راكبين على بعض في الكلام اللي مبعوت:

ادعاء الباكدج عن أداة القياس (Measurement Instrument):

الباكدج بيقول إن أداة القياس اشتغلت وجابت: five answered gestures at p50 46ms, canPerformGestures=true عشان نقدر نعيد إنتاج الأرقام المكتوبة في الدوكيومنت.

الواقع في الدوكيومنت: الدوكيومنت (docs/ALGORITHM.md) مفيهوش أي أرقام لزمن استجابة الإيماءات (gesture latency) أصلاً! الأرقام الزمنية الوحيدة اللي فيه هي المهلات الثابتة (timeouts) زي: 120s لانتهاء صلاحية التأكيد، 4s للاتصال بالكلاود، 45s لإغلاق شاشة الراوت، 700ms للانتظار بعد الضغط، 800ms لتهدئة الشاشة، 8s كحد أقصى للخطوة أو الكتم، و400ms لـ busy. مفيش أي قياسات p50 في الدوكيومنت عشان تتعاد!

تضارب أرقام الكوميت/الإصدار جوه الدوكيومنت نفسه:

أول فقرة في docs/ALGORITHM.md بتقول إن الملف مكتوب على كوميت 9b00dc0 (5.41)، لكن في القسمين D و E جوه نفس الملف في تحديثات بتاريخ 12 December 2026 بتشير لكوميت أحدث (ac748d9) وملفات تانية (docs/MERGED-ALGORITHM-2026-12-12.md). ده معناه إن الدوكيومنت مش لقطة ثابتة لنسخة 9b00dc0 زي ما بيقول في أول سطر، ده ملف مترقّع جزئياً.

ثانياً: الإجابة على الأسئلة التلاتة (الملاحظات المرقمة)
السؤال الأول: فين الدوكيومنت والكود مش ماشيين مع بعض؟ (Stale Paragraphs)

1. قرار الضغط (Tap Decision) ومكانه:

في الكود: القواعد انتقلت لـ RouteTap.decide (Row 120) وبتفحص التطبيق اللي في الواجهة، وتطبيقات الفلوس (MONEY_APP)، والشاشة اللي اتحركت (MOVING_SCREEN)، وكل حالة ليها جملة بتتقال. و Touch.decide مبقاش حد بينده عليه.

في الدوكيومنت: قسم C.5 (RouteExec.run) لسه بيقول إن tap() مفيهاش فحص للتطبيق (package check) ولا بوابة أمان (SafetyGate) وبيعتبرها ثغرة (Gap, audit S1/S2).

التكلفة على اليوزر: أي مبرمج هيقرا الدوكيومنت هيفتكر إن الضغط بيتم عمياني من غير حماية، أو هيحاول يبني حماية مكررة، وكمان الدوكيومنت مش ذاكر حظر تطبيقات الفلوس (MONEY_APP) ولا الشاشة المتحركة (MOVING_SCREEN) كأسباب للرفض.

أصغر تعديل: تحديث قسم C.5 لاستبدال ثغرة S1/S2 باستدعاء RouteTap.decide، وإضافة MONEY_APP و MOVING_SCREEN لقائمة التوقفات في آخر الملف.

2. تخمين الزرار مقابل سؤال اليوزر (TapAsk):

في الكود: لو الاسم المطابق مش موجود على الشاشة والقواعد اقترحت عنصر تحكم واحد (TapAsk, Row 95)، التطبيق بيعرضه كاختيار ومبيلمسش الشاشة غير لما اليوزر يضغط، ولو أكتر من واحد بيسأله يختار أنهي.

في الدوكيومنت: قسم D.3 (Dest.find) بيقول إنه لو لقى تطابق جزئي (partial) سكوره 80 أو أكتر بيكمل، ولو في تعادل بيكسره بالـ evidence أو الـ parent text أو الـ clickability، ومبيسألش اليوزر غير لو لسه في تعادل (AMBIGUOUS). مفيش أي ذكر لـ TapAsk اللي بيوقف ويسأل حتى لو لقى عنصر واحد مقترح.

التكلفة على اليوزر: الدوكيومنت بيوصف سلوك "بيخمن وينفذ لوحده" في حين إن الكود الفعلي بقى "بيسأل الأول"، وده يضلل أي حد بيراجع الأمان أو بيختبر الـ UX.

أصغر تعديل: تعديل D.3 لتوضيح إن أي تطابق غير حرفي (non-exact) بيتحول لـ TapAsk عشان ياخد موافقة اليوزر قبل اللمس.

3. تصحيح الكلمات وحدوده (Mistake و his-correct.tsv):

في الكود: كلاس Mistake (Row 54) بيصنف زوج الكلمات (heard, meant) وبيحدد هل هو في النطاق ولا محتاج جرامر أو أداة تانية أو ممنوع لمسه، وملف data/his-correct.tsv بيضمن إن 65 جملة صحيحة ترجع زي ما اتقالت بالظبط من غير تعديل (test/HisCorrectTest, Rows 109-118).

في الدوكيومنت: قسم A5 (The intent model) بيوصف Repair.java:33-82 إنه بيصلح أي كلمة على بُعد خطوة واحدة (one edit away) أو يقسمها كلمتين لمجرد وجود كلمة ارتكاز (anchor word)، من غير أي ذكر لفلتر Mistake ولا حماية الجمل الصحيحة.

التكلفة على اليوزر: اليوزر ممكن يفتكر إن الموديل بيعدل كلامه الصحيح غصب عنه، والمبرمج لو عدل في Repair ممكن يكسر قاعدة عدم المساس بكلام اليوزر الصحيح.

أصغر تعديل: إضافة سطر في A5 تحت نقطة repair before scoring يوضح إن التصحيح محكوم بتصنيف Mistake ومحمي باختبارات his-correct.tsv.

4. تشفير السجلات والخصوصية (LogMask و SafeLog):

في الكود: LogMask.trail و NameBook بيشفروا اسمه الحقيقي وأي رقم تليفون قبل التخزين، و SafeLog بيحتفظ بالأكواد والـ IDs والأرقام الصغيرة فقط (Rows 25, 27).

في الدوكيومنت: قسم A2 (Normalisation) بيقول بالنص: The original text is kept for the message body and for the log (النص الأصلي بيتحفظ عشان اللوج)، وقسم E (Learning) بيقول إن Lessons.success و Lessons.failure بيسجلوا العبارات وأسباب الفشل من غير ذكر أي إخفاء للبيانات.

التكلفة على اليوزر: انتهاك ظاهري لخصوصية اليوزر في التوثيق بيوحي إن أسماء جهات اتصاله وأرقامه بتتخزن كنص صريح (Plaintext) في السجلات.

أصغر تعديل: تعديل A2 و E للتوضيح إن النص المحفوظ في السجلات بيمر الأول على LogMask.trail و SafeLog لإخفاء الأسماء والأرقام.

السؤال الثاني: فين القرار الموثق غلط في حد ذاته؟ (Flawed on its own terms)

1. عنوان القسم A1 بيقول "خمسة" والجدول فيه "ستة":

المكان: docs/ALGORITHM.md، عنوان قسم A1 والجدول اللي تحته (Gate.java:19-27).

المشكلة: العنوان بيقول The gate — five refusals (خمس حالات رفض)، بينما الجدول مرقم من 1 لـ 6 (NO_SESSION, STALE, MUTED, THIN, GHOST, OWN_WORDS) والسطر اللي تحت الجدول بيقول any of the six.

التكلفة على اليوزر: لخبطة لأي مبرمج بيراجع حالات البوابة، ممكن يفتكر إن الحالة السادسة (OWN_WORDS) مش متفعلة أو زيادة.

أصغر تعديل: تغيير كلمة five في عنوان A1 إلى six.

2. التوقف الصامت في البوابة (Silent Refusal Defect):

المكان: ListeningService.java:244، و docs/ALGORITHM.md آخر سطر في A1.

المشكلة: دالة Gate.reason() موجودة وجاهزة، لكن الكود مبينطقهاش، فالتطبيق بيرفض الأمر في صمت تام.

التكلفة على اليوزر: اليوزر بيتكلم والتطبيق بيطنشه ومبيردش، فمبيعرفش هل المايك مقفول (MUTED)، ولا صوته واطي (THIN)، ولا التطبيق سمع نفسه (OWN_WORDS)، فيضطر يعيد الكلام على الفاضي.

أصغر تعديل: تمرير ناتج Gate.reason() لمحرك النطق (TTS) في ListeningService.java:244 في الحالات اللي تهم اليوزر (زي THIN و MUTED).

3. تضارب حالة الإرسال المتزامن (Race Condition / No Mutual Exclusion):

المكان: WhatsAppStatusService.java (متغيرات body, chatNumber, messageMode, typed, sent, deadline)، وقسم The state carried between steps (صف a send in progress).

المشكلة: مفيش قفل (Lock / Mutex) يمنع تداخل عمليتين إرسال. لو أمر جديد (sendMessage أو postStatus) دخل والتطبيق لسه بينفذ أمر قديم، المتغيرات المشتركة بتتكتب فوق بعضها.

التكلفة على اليوزر: كارثة خصوصية؛ ممكن التطبيق يفتح شات "أحمد" ويكتب فيه رسالة كانت رايحة لـ "محمد"، أو يبعت نص ناقص.

أصغر تعديل: رفض أي طلب sendMessage أو postStatus جديد طول ما في عملية شغالة (deadline لسه مخلصش و sent == false).

4. تصعيد الأوامر الغامضة للسحابة (Cloud) قبل استنفاد المحاولات المحلية:

المكان: ListeningService.java:329 (قاعدة confident)، وقسم A3 و B.

المشكلة: الدوكيومنت بيقول في A3 إن الأمر لو مش confident بيروح لـ A4 (العادات)، ثم A5 (الموديل المحلي)، ثم A6 (الجمل المركبة)، ثم A7. لكن في B بيقول when nothing local understood him بيروح للكلاود، بينما في A5 السويتش model_live مقفول افتراضياً (false). ده معناه إن الموديل المحلي مبيشتغلش أصلاً في الوضع الافتراضي، فأي جملة مش حرفية بتروح للكلاود فوراً أو بتقع.

التكلفة على اليوزر: إرسال بيانات صوتية للكلاود بدون داعي، أو فشل أوامر بسيطة لمجرد إن model_live مطفي افتراضياً.

أصغر تعديل: توضيح الشرط الدقيق للانتقال من A7 إلى B في الدوكيومنت، أو تفعيل model_live افتراضياً لو الموديل المحلي جاهز.

5. قفل busy بيتفك بـ تايمر أعمى (400ms) قبل انتهاء التنفيذ:

المكان: ListeningService، وجدول The state carried between steps (صف busy / one command at a time).

المشكلة: متغير busy بيتم تصفيره لما الأمر يخلص (done) أو بعد 400ms من استدعاء run()، أيهما أقرب. بما إن خطوات زي SEND أو RouteExec بتاخد ثواني (700ms للخطوة الواحدة أو 6 ثواني انتظار زرار الإرسال)، الـ 400ms بتخلص والأمر لسه شغال!

التكلفة على اليوزر: النظام بيفتكر نفسه فاضي بعد أقل من نص ثانية، فبيسمح بدخول أمر تاني يضرب في الأمر الأولاني اللي لسه شغال على الشاشة.

أصغر تعديل: إزالة تايمر الـ 400ms من busy والاعتماد فقط على done() مع مهلة أمان طويلة (Watchdog) تساوي أقصى مدة تنفيذ ممكنة.

السؤال الثالث: ترتيب التوقفات (The Order of the Stops)

لو جملة واحدة ينطبق عليها سببين للرفض في نفس الوقت، مين اللي بيكلم اليوزر، وهل ده أفيد رد؟

1. داخل البوابة A1 (Gate.java:19-27):

الترتيب الحالي: NO_SESSION (1) ← STALE (2) ← MUTED (3) ← THIN (4) ← GHOST (5) ← OWN_WORDS (6).

التقييم:

الترتيب من 1 لـ 3 ممتاز ومنطقي (مشاكل تقنية في الجلسة أو المايك مقفول قبل فحص النص).

المشكلة بين 4 (THIN) و 6 (OWN_WORDS): لو التطبيق نطق كلمة قصيرة زي "تم" أو "ماشي" (حرفين) والمايك لقطها، شرط THIN (أقل من 3 حروف غير المسافات) هيضرب الأول قبل OWN_WORDS.

الأثر على اليوزر: لو اتقال لليوزر "صوتك واطي/قصير" (THIN) وهو أصلاً متكلمش والتطبيق هو اللي سمع نفسه، اليوزر هيستغرب. بس بما إن A1 أصلاً صامتة حالياً، فالأثر مؤجل لحد ما تنطق.

أصغر تعديل: تبديل الترتيب عشان OWN_WORDS تيجي قبل THIN؛ لأن التأكد إن الصوت مش صدى صوت التطبيق أهم من قياس طول الكلمة.

2. بين الموديل المحلي (A5) والجمل المركبة (A6):

الترتيب الحالي: A5 (الموديل المحلي) بيشتغل الأول، ولو فشل بيروح لـ A6 (فصل الجمل المركبة).

التقييم:

لو اليوزر قال جملة مركبة فيها طلبين مش محفوظين في الـ Parser (مثلاً: "احسب 5 في 5 وبعدين ابعت رسالة لأحمد")، الموديل المحلي في A5 هيحاول يفسر الجملة كلها كـ intent واحد (مثلاً Calculator)، وممكن ينجح (sure() == true) وينفذ النص الأولاني بس ويتجاهل النص التاني تماماً من غير ما يوصل لـ A6!

ده بيكسر قاعدة ذهبية مكتوبة في قسم A6 نفسه: Running half of what he asked is never the answer (تنفيذ نص اللي طلبه عمره ما يكون حل).

الأثر على اليوزر: اليوزر يفتكر إن الرسالة اتبعتت، في حين إن التطبيق حسب الحسبة وطنش الرسالة.

أصغر تعديل: تقديم فحص Split.compound(said) (A6) قبل الموديل المحلي (A5)؛ لو الجملة فيها أداة ربط مركبة، تتفصل الأول وكل نص يتبعت للموديل لوحده، ولو مقدرش يفصلها يرفض الجملة كلها فوراً.

3. بين فحص جهة الاتصال (A7) وفحص التطبيق/الأمان (A9 / RouteTap):

الترتيب الحالي: في A7 التطبيق بيدور في جهات الاتصال ويسأل اليوزر "تقصد مين؟" (AMBIGUOUS) قبل ما يشوف أصلاً هل واتساب متسطب أو شغال، أو هل الشاشة مقفولة/تطبيق بنكي.

الأثر على اليوزر: اليوزر بيضيع وقت في اختيار الشخص من القائمة، وبعدين التطبيق يرفض ينفذ عشان التطبيق مش موجود أو الصلاحية ناقصة.

أصغر تعديل: في خطوات SEND و STATUS، التأكد إن الخدمة شغالة والتطبيق موجود قبل الدخول في دوامة البحث في الأسماء وسؤال اليوزر.

New




Auto

Gemini is AI and can make mistakes.

Upgrade