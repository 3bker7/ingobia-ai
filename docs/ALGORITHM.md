# The algorithm, end to end

From the words he says to the action on the screen. Every decision point, its inputs, its threshold, what stops it, and the state carried between steps.

**Re-derived from the tree on 14 December 2026** (row 121), not edited from the 5.41 text. The earlier version was written against `9b00dc0` and three of its statements had stopped being true; they are named at the end under *What changed since 5.41*, with the reason. Every line here was checked against the file and line it names. Where a claim could not be checked, it says so instead of sounding sure.

Read it as a pipeline. A sentence enters at A0 and either reaches an action, or stops at one of the stops in the list at the end with the sentence he is told.

---

## A0. Capture

- **Input**: the microphone. Two paths, chosen by `Apps.localEngineActive` (`ListeningService.java:219`): the local Vosk engine (`listenLocally`, `ListeningService.java:229`) or the downloaded Whisper model (`VoiceEngine.start`, `VoiceEngine.java:104`). There is no third path and no network recogniser: the phone's own recogniser was removed on 14 December 2026 because its setup method had no caller (row 122).
- **State set**: `sessionAtStart = engine.session()` at the moment capture begins (`ListeningService.java:222` and `:232`). The session counter is process-wide (`VoiceEngine.SESSIONS`), so two engines cannot both call themselves session 1.
- **Stop**: none. No session id, no command.

## A1. The gate — six refusals, in this order

`Gate.check(sessionAtStart, engine.session(), SpeechGate.muted(), text)` (`Gate.java:19`), called once per result at `ListeningService.java:357`.

| Order | Condition | Code | Why it exists |
| --- | --- | --- | --- |
| 1 | `sessionAtStart < 0` | NO_SESSION | no listening session was opened |
| 2 | `sessionAtStart != currentSession` | STALE | a result from an older utterance |
| 3 | muted | MUTED | the app is speaking, or spoke within its grace |
| 4 | `text == null` or `Echo.tooThin(text)` | THIN | a stray sound |
| 5 | `Echo.isHallucination(text)` | GHOST | the engine invented it on silence |
| 6 | `Echo.isOwnVoice(text)` | OWN_WORDS | the transcript contains one of the app's own sentences |

- **Stop**: any of the six.
- **And he is told why**: `Gate.reason(code)` is spoken at `ListeningService.java:363` and shown on the home screen at `Home.java:478`. The 5.41 text said the refusal was silent and called that a defect; it was fixed, and the fix is what this line describes.

## A2. Normalisation

- `NameSlot.norm(...)` (`NameSlot.java:24`) is the form everything downstream compares in: harakat and tatweel dropped, the alif forms folded to one alif, `ة→ه`, `ى→ي`, whitespace collapsed.
- The corrector has its own, narrower normalisation for tokens it repairs (`IngobiaModel.norm`, `IngobiaModel.java:142`); the two are not the same function and the document should not pretend they are.
- The original text is kept for the message body and for the log.

## A3. The parser decides first

- `CommandParser.parse(text)` returns a `Command` with a type: CALL, DIAL, OPEN_APP, WA_STATUS, WA_MESSAGE, SEARCH_IN, LAST_CALL, MISSED_CALLS, or UNKNOWN.
- **Confidence rule**: a parse is confident when it produced a command the free-text path does not need the model for. When it is confident the sentence goes to A7; when it is not, the memory and model stages below get their turn.
- The parser is asked twice more, for a different reason: once for each half of a compound sentence (A6) and once when the model's intent has to become a command (A5).

## A4. Memory before intelligence

- `fromHabits(said)` (`ListeningService.java:944`, called at `:732`): a phrase he has completed before, replayed without asking any model. It runs before the model on purpose, so a known sentence never costs a classification.

## A5. The intent model — only if the switch is on

- `modelLive()` reads `model_live` (`ListeningService.java:1192`), and it is off unless he turned it on. Read at `:671` and `:1045` and nowhere else.
- `IntentModel.classify(said)`:
  - features are unigrams and bigrams of the normalised text, stop words removed, numbers collapsed;
  - repair before scoring: a token one edit from exactly one known word, or one split into exactly two known words, and only when the sentence already contains a word the model knows (`Repair.tokens`, `Repair.java:33`; the anchor rule is at `IntentModel.java:324`);
  - score per intent = `min(1.0, Σ weight·decay·idf·(bigram ? 1.5 : 1)) / REFERENCE_WEIGHT`, with `REFERENCE_WEIGHT = 2.0` (`IntentModel.java:40`, scoring at `:365` and `:403`);
  - **threshold** `DEFAULT_THRESHOLD = 0.45` (`IntentModel.java:34`), replaced by `calibrate()` when a calibration exists;
  - **margin** `MARGIN = 1.02` (`IntentModel.java:36`): the winner must lead the runner-up by 2% or the model refuses.
- `sure()` false → the model path stops and the parser's answer (or none) carries on to A7.
- `sure()` true → `IntentRoute.from(intent, said)`; if that yields no command, `Assist.decide(...)` answers directly (calculator, notes, clock, alarm, timer, reminder), and the four that create something go through `ConfirmAssist`.

## A6. A compound sentence — checked before the model, not after

- `Split.compound(said)` is asked **first**, at `ListeningService.java:474` and again at `:749`, before the model path is offered the sentence. The 5.41 text had this the other way round; row 29 caught it and the order here is the code's.
- `Split.parts(said, reader)` (`Split.java:40`) splits at a `و` that stands alone, or at a strong joiner, **only when both halves are things the app already knows how to do**. Depth is capped at `MAX_DEPTH = 4` (`Split.java:38`).
- `reader()` asks the parser, and the model only when `modelLive()`. With the switch off, a half the parser does not know stays unknown.
- If the split fails and `Split.compound(said)` is true, the whole sentence is refused: «الجملة دي فيها أكتر من طلب، ومقدرتش أفصلها». Running half of what he asked is never the answer.
- Each part becomes an `Action`; only CALL, OPEN, STATUS, SEND and SEARCH can be steps of a plan, and any part that cannot be a step refuses the whole plan.

## A7. Who and which app

For every CALL or SEND step, before anything is shown:

1. `Recipient.split(said, lookup)` (`Recipient.java:55`) finds the first trigger word, skips fillers, then tries one, two and three words against the contact list, keeps the candidates that resolve to exactly one person, and uses the longest.
2. Two different people among the candidates → AMBIGUOUS, he is asked which. Never the first of a tie.
3. The preposition ل/ب/ك is stripped **only** when the word as spoken resolved to nobody, so «كريم» is not turned into «ريم».
4. `Contacts.find2` (`Contacts.java:162`, used at `PlanRun.java:58`) returns the person and the number; several people with the same name → he chooses.
5. For CALL: `Dial.whyNot(name, number)` (`Dial.java:22`, used at `PlanRun.java:69`) — a missing number, a short number, or a number that is not dialable stops the step with its own sentence.
6. For OPEN or SEARCH: `Apps.resolve(c, said)` (`Apps.java:200`) — exact name or alias, then partial with one candidate, then the installed label, then one letter of tolerance, else nothing. Never a long list: at most three choices.

## A8. The confirmation

- The whole plan is resolved **before** the screen opens: names from his contacts, apps from his app list, text exactly as he dictated (`PlanRun.prepare`, `PlanRun.java:48`).
- `Pending.put(plan)` → an id; `Pending.LIFE_MS = 120000` (`Pending.java:11`), and `Pending.take` (`:31`) takes it once.
- `ConfirmPlan` shows the plan and the note, and the plan that runs must equal the plan on screen: `shown.equals(plan.encode())` is checked at `ConfirmPlan.java:104`.
- A plan that is one OPEN step and nothing else runs without a screen (`Brain.needsConfirm`, `Brain.java:54`).

## A9. Execution — the five step types

| Step | Sequence | Stops |
| --- | --- | --- |
| OPEN | `AppIndex.hitFor(target)` → `startActivity` | not found / cannot open |
| CALL | `Dial.whyNot` → CALL_PHONE permission → `ACTION_CALL` | each with its own sentence |
| SEND | service alive? → `sendMessage(number, text)`: wait for `com.whatsapp*` in front, open the chat, find the edit box whose hint says message, set the text, find the send control, press it, then prove the box is empty | wrong package (waits), wrong screen («دي مش شاشة شات»), no send button, typed-not-sent |
| STATUS | `postStatus(text)`: the same package discipline, the status composer, then the post control, then the "just now" mark as proof (`WhatsAppStatusService.java:1487`) | service absent, not posted |
| SEARCH | `Typing` may type only for a SEARCH step (`Typing.java:43`) and only into a field the route calls search (`:50`) → else a deep link → else learn the way in once, inside bounds | no field, no deep link, explorer refused |

A failing step stops the plan and says which step it was and what did not run (`PlanRun.java:14`).

## B. The cloud path — when nothing local understood him

1. `CloudApps.choose(said, labels)` decides what may leave: **nothing** about his apps if his sentence names one; at most `CloudApps.MAX = 3` matching labels if it names none (`CloudApps.java:28`, `:45`); a **count** if none match.
2. `Cloud.chat(...)` with a connect timeout and a read timeout; a timeout falls back to the local parse rather than dropping the command (`BrainRun.java:79`).
3. `Brain.parsePlan(reply)`:
   - **7 verbs only** — CALL, OPEN, STATUS, SEND, SEARCH, ASK, SAY (`Brain.java:19-20`);
   - an unknown verb refuses the **whole** plan, not the step;
   - SAY or ASK cannot be mixed with steps (`Brain.java:163-165`);
   - at most **5** steps; more is cut with a visible note (`Brain.java:188`);
   - every name is resolved locally afterwards (A7); the model never supplies a number.
4. Then A8, exactly as above. The model has no path to execution that a local command does not also take.

## C. The route path — an app the app has never seen

1. **What leaves**: his sentence, the goal, the package, and a skeleton of the screen in front — roles, id tails, grid cells, flags, and a type marker instead of any text (`RoutePrompt.build`, `RoutePrompt.java:17`; `Skel`, `Skel.java:14`).
2. `RoutePlan.parse` (`RoutePlan.java:119`): the package must look like a package, the plan may hold at most `MAX_STEPS = 8` (`:20`, checked at `:111`), each step needs a tap, an **expectation it can check**, and a short sentence; a plan that asks to be remembered is refused outright.
3. `RouteGate.check(plan, pkgInFront, now)` (`RouteGate.java:20`): the plan's package must be the app in front, the first target must be on the screen right now, and two consecutive steps may not repeat a target.
4. `ConfirmRoute`: one press, `AUTO_CLOSE_MS = 45000` (`ConfirmRoute.java:31`), the plan decoded from the token the screen was given.
5. `RouteExec.run` (`RouteExec.java:35`): for each step — tap → wait `SETTLE_MS = 700` (`:33`) → read the screen → `Expect.check` → continue or stop. A miss stops everything and the run is not learnable. **Gap, audit S1/S2:** `tap()` itself applies no package check and no `SafetyGate`, so the promise "the app is still the one I think it is" is made at the gate and not kept at the tap.

## D. The explorer — learning a way in

1. `SafetyGate` refuses a press when the app in front is not the expected one, the node is not visible, enabled, clickable, or when it is editable, checkable, dismissable, inside a form or a confirmation, in a destructive context, or when its navigation score is under `NAV_MIN = 85` (`SafetyGate.java:19`, refusal at `:181`).
2. `Walk`: settle `SETTLE_MS = 800` after a press (`Walk.java:13`), one step gets `STEP_TIMEOUT_MS = 8000` (`:15`), `MAX_RETRIES = 2` (`:17`), then he is offered the two real choices. An EDIT node is never pressed.
3. `Dest.find`: evidence classes in order — exact id, exact description, exact label, partial; a partial must reach `MIN = 80` to count (`Dest.java:26`, classes at `:33`); a tie is broken by evidence, then parent text, then clickability, then group membership, and otherwise it is AMBIGUOUS.
4. Learning: `RouteState.PROPOSED → OBSERVED` on one clean observation, `CONFIRMED` after three in three separate sessions (`RouteState.java:5-6`, states at `:15`), and `mayAct` (`:62`) still requires his press for `CONFIRMED`.

   > **Correction, 12 December 2026.** This line used to read "`Routes.observe` always passes `newSession=true` (audit S3)". That is not what the code does: `Routes.observe` computes `boolean fresh = RouteState.newSession(stored, SESSION)` at `Routes.java:49` from a per-process token built at `Routes.java:19`, so repeats in one run do not advance the count (`Routes.java:51`). S3 as originally worded was wrong; `test/RouteStateTest.java` now pins the property. See `docs/MERGED-ALGORITHM-2026-12-12.md`.

## E. Learning — what the app remembers

- Only a step that actually finished teaches: `Lessons.success` is called with the step's own outcome (`ListeningService.java:1499`), never when the confirmation screen merely opened.
- **Closed, audit S4, 12 December 2026 (`ac748d9`):** the status path used to report success when the confirmation screen opened (`Runner.java:262`). It now looks for the mark a posted status leaves, a "just now" stamp, and only that counts (`WhatsAppStatusService.java:1487`); an unreadable screen is UNKNOWN and never OK (`StatusProofTest`).
- A failed expectation teaches nothing and is recorded with its reason (`Lessons.failure`).

---

## The state carried between steps

| State | Lives in | Reset by |
| --- | --- | --- |
| utterance identity | `sessionAtStart` (`ListeningService.java:103`) | each capture |
| mic mute | `SpeechGate.mutedUntil` | 8 s ceiling, or the speech end plus grace |
| busy / one command at a time | `ListeningService.busy` | every exit path of a capture and of each handled result, not a timer: the `finally` at `ListeningService.java:255-256` for the local capture, and the explicit clears at `:400, :429, :449, :480, :557, :570, :610, :623, :629, :642, :657, :698, :716, :728, :746, :755`. The 5.41 text said "400 ms after `run()`"; that was never the code and is not now |
| the plan awaiting a press | `Pending` (id → plan, 120 s, `Pending.java:11`) | one take, expiry, or cancel |
| a send in progress | `WhatsAppStatusService`: `body`, `chatNumber`, `messageMode`, `typed`, `sent`, `deadline` | the next `sendMessage`/`postStatus` — **no mutual exclusion** (audit S15) |
| a route walk | `walkMap`, `walkRetries`, `lastPressAt` | the end of the walk |
| refusals per screen | `RouteSession.failures` | process death; the success reset is broken (S12) |
| route trust | `Routes` prefs, one row per package+goal | an app update (to PROPOSED) |
| learned phrases | `Habits`, `Lessons`, `IntentModel` | the wipe buttons |
| which engine heard him | `Apps.localEngineActive` | the engine choice in settings; the log column says `vosk` or `whisper` (`ListeningService.java:584`) |

## The stops, in one list

NO_SESSION · STALE · MUTED · THIN · GHOST · OWN_WORDS · model unsure (threshold or margin) · compound refused · name ambiguous · name not found · number not dialable · app not found · permission missing · confirmation expired or already used · plan not identical to the screen · wrong package · wrong screen (no chat box) · no send button · typed-not-sent · status not posted · no search field · deep link failed · route plan invalid · wrong app for the plan · first target absent · loop · expectation missed · screen unreadable · step stuck after two retries · unknown node kind · edit node refused · safety risk R2/R3 · low navigation score.

---

## What changed since 5.41, and why

1. **The gate's refusal is spoken.** 5.41 said `Gate.reason()` existed and was never spoken, and called that a defect. It is spoken now (`ListeningService.java:363`, `Home.java:478`).
2. **`busy` is not cleared by a 400 ms timer.** It is cleared on every exit path, including a `finally` (`ListeningService.java:255-256`). The old line described a timer that never existed.
3. **The compound check comes before the model.** `Split.compound` is asked at `ListeningService.java:474` and `:749`, before the model is offered the sentence. The old document had the model first; row 29 caught it.
4. **There is one speech engine, the downloaded model.** The phone's own recogniser was removed on 14 December 2026 (row 122): its setup method had no caller, and its own comment said there was no network recogniser in the app at all. `Speech` no longer claims a phone can hear Arabic offline on the strength of its own recogniser.
5. **The log's engine column names the engine that ran.** It printed "ondevice" or "google" from a predicate that was always false; it now prints `vosk` or `whisper` from `Apps.localEngineActive`.
6. **The app resolver moved.** The document cited `AppDictionary`; the resolver the pipeline calls is `Apps.resolve` (`Apps.java:200`), with `AppDictionary` holding the tables.

Not re-checked today, and said so rather than implied: the exact WhatsApp composer selectors behind A9's SEND and STATUS rows, and the cloud request timeouts in B. Their files and methods are named above; the line numbers inside `WhatsAppStatusService` beyond `:1487` are not.
