# Device checks — the list, not the prose

For the emulator the builder is bringing up, and for his phone after it. Every check has an ID, the exact thing it asserts, what to feed it, what passing looks like, what failing looks like, and where it runs. A route that fails any check here never becomes knowledge.

Notation: **S** = static, runs on a captured screen tree, no tap, no risk. **D** = device, needs a real tap and a real screen. **E** = end-to-end, a whole flow.

The five flows in scope, and nothing else for now: WhatsApp status, WhatsApp photo to a contact, Facebook post, a note, and the existing send-message path.

---

## S — Static checks, on a captured screen (`SkelBuild` output, no tap)

| ID | Asserts | Feed | Pass | Fail |
| --- | --- | --- | --- | --- |
| S1 | The plan's `pkg` equals the package of the captured screen | plan + capture | equal | `WRONG_APP`, reject |
| S2 | Step 1's target is on that screen: `tap_id` present, or `tap_role`+`tap_cell` names an existing node | plan + capture | found | `TARGET_ABSENT`, reject |
| S3 | Every step has an expectation that can distinguish before from after | plan | `expect_id` or `expect_gone` on every step | reject any step whose only expectation is `expect_role` |
| S4 | Exactly the seven keys per step, and no forbidden root key (`learn`, `remember`, `save_route`, `state`, `trust`, `auto_run`) | plan JSON | seven keys, no forbidden | reject |
| S5 | 1..8 steps; `why` non-empty and ≤120 chars | plan JSON | in range | reject |
| S6 | No two consecutive steps with the same target (`tapId`, else `role@cell`) | plan | all differ | `LOOP`, reject |
| S7 | The sentence he reads names the thing the target names | plan + the `why` text | the target's own words appear in `why` | reject: a confirmation that says "the comment box" while the id is a group is a lie he approved |
| S8 | `pkg` passes `isPackage()`: 3..120 chars, a dot, only `[A-Za-z0-9._]` | plan JSON | passes | reject |
| S9 | The corpus row it came from is marked UNVERIFIED and carries a source | corpus row | both present | do not run: an unsourced candidate is a guess |

S3 and S7 are the two that carry most of the weight. S3 is what stops a role-only expectation from being "verified" by a run that could not tell the difference; S7 is what stops the confirmation screen from describing one thing while the executor does another.

---

## D — Device checks, per step, inside a run

Each step is a sequence, and each stage has its own failure sentence.

| ID | Asserts | How | Pass | Fail |
| --- | --- | --- | --- | --- |
| D1 | The app is in front at the moment of the tap | read `getRootInActiveWindow().getPackageName()` and compare with `plan.pkg` | equal | `WRONG_PACKAGE`, stop the run, store nothing |
| D2 | The node the plan names exists now | find by id, else by `role`+`cell` | exactly one match | `NOT_FOUND`, stop |
| D3 | The node is clickable and belongs to a navigation control, not an edit field, not a checkable, not a dismissable | `SafetyGate.refuse(expectedPkg, foregroundPkg, systemWindow, node)` | `""` | the refusal code, stop |
| D4 | The tap was performed | `performAction(ACTION_CLICK)` or the ancestor climb | true | `TAP_REFUSED`, stop |
| D5 | The screen changed and settled | wait `SETTLE_MS`, read again | a readable screen arrives | `UNREADABLE`, stop (a screen that cannot be read is a miss, not a pass) |
| D6 | The step's expectation is satisfied | `Expect.check(after)` | ok | `EXPECT_MISSED` with the id or role that was missing, stop |
| D7 | The app is still the one in front after the tap | package of the new root | equal | `LEFT_APP`, stop |
| D8 | Time on this step is inside the budget | wall clock from tap to settled read | under the step timeout | `STEP_TIMEOUT`, retry once, then stop |

A run is `learnable` only when D1–D8 passed on every step. One failure anywhere means nothing is stored — that is the whole rule, and it is already structural in `RouteExec`; these checks are what make it true at the tap layer, where today it is not (finding S1: `tap()` applies no `SafetyGate` and no package check).

---

## E — End-to-end, the five flows only

| ID | Flow | The sentence that ends it | Pass | Fail |
| --- | --- | --- | --- | --- |
| E1 | WhatsApp status | «انشر حالة …» | the status appears in his own Updates list, read back on screen | anything else: stop, say which step |
| E2 | WhatsApp photo to a contact | «ابعت الصورة دي لـ…» | the photo is in the chat with that contact, not merely attached | a typed caption with no attachment is a fail |
| E3 | Facebook post | «انشر بوست على فيسبوك» | the post is on his own timeline, read back | a composer left open is a fail |
| E4 | A note | «اكتب ملاحظة …» | the note is in the notes list with his text | a composer left open is a fail |
| E5 | Send a message (existing path) | «ابعت رسالة لـ…» | the chat box is empty after send and the message is in the thread | `TYPED_NOT_SENT` is a fail for the flow, and must not be learned as a success |

E2 and E5 are where a route can look right and be wrong: both can end with the app open on a chat and nothing sent. The check is the artefact on screen, never the intent.

---

## F — Drop and record

Every failure writes one row, and the row is what makes the corpus honest:

```
{ app_pkg, app_versionCode, screen_digest, check_id, step_no,
  expectation, sentence_given, at, verdict: FAILED }
```

Rules that go with it:

| Rule | Why |
| --- | --- |
| The verdict is keyed by `versionCode`. An app update expires it. | A route that was right in 5.32 is not evidence about 5.41, and a route that failed there is not a life sentence. |
| A static failure (S-series) is recorded as `REFUSED_STATIC` and never consumes a device run. | Cheap filter first; a device minute is the scarce thing. |
| Two failures on the same screen in one session stop the app asking for that screen (`RouteSession`). | Already shipped, but its success reset is broken (audit S12): fix before running the corpus at volume or the corpus poisons itself. |
| A pass moves the row UNVERIFIED → OBSERVED only on a full run with every expectation met. | One observation is one observation. |
| CONFIRMED requires three observations in three separate sessions. | Today `Routes.observe` always passes `newSession=true` (audit S3), so three runs in one sitting promote a route. Until that is fixed, do not let anything reach CONFIRMED. |
| A route that fails is never retried blind on the same version. | Retrying a guess is how a wrong tap becomes a habit. |

---

## What the emulator cannot prove

- **His ColorOS.** The emulator is AOSP. Vendor screens (the OPPO notepad, the ColorOS clock, the dialer) do not exist there, so a pass on those is a pass on a screen he does not have.
- **WhatsApp and Facebook as he has them.** The emulator's builds and account state are not his. A flow that passes there can still differ in his version, his language, and his notification state.
- **Timing on his hardware.** An emulator on a build runner is not a 3 GB OPPO from 2019. The settle windows and the 6 s send window are unmeasured on his phone either way.
- **The microphone and the voice path.** No TTS, no Vosk pack, no real acoustics.
- **Anything about his contacts, his chats, his posts.** The emulator has no data, and a flow that works on an empty account is not the same flow.

So the emulator settles the mechanics — does a tap land, does the expectation check hold, does a failure stop and record — and his phone settles the screens. Both are needed; neither substitutes for the other.
