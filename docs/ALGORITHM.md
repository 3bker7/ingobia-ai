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
