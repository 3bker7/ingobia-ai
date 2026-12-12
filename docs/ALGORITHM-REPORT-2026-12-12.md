# Ingobia AI — the algorithm, standalone

12 December 2026. Written so that a reader with no knowledge of this project can understand the whole decision pipeline and
propose a better one. It describes what the code does today (build 5.41, commit 9b00dc0), what it is supposed to do, the
numbers it uses, where those numbers came from, and what is still a placeholder. It ends with the constraints any
replacement must respect and the open questions a reviewer should attack.

**What the product is.** A voice agent for an Android phone, in Egyptian Arabic, for an elderly owner who does not read
English and does not use the phone's own menus. It does four things: call a person by name, open an app, post a WhatsApp
status, send a WhatsApp message. It also has a calculator, notes, alarm, timer and reminder, and a search box. Every
action that leaves the app waits for his press.

**The device, because every number below is judged against it.** Oppo A1k CPH1923, Android 9 (API 28), ColorOS V6.0.1,
MediaTek Helio P22 class, 3 GB RAM, 15.4 GB free, security patch May 2021. There is no
`AccessibilityService.takeScreenshot` on API 28, so a screenshot costs a MediaProjection consent dialog; the accessibility
tree is the only capture path that costs the user nothing. The app's own memory ceiling on this phone is 400 MB.

**Hard constraints a replacement must respect.** No network at run time (one exception is live today and is listed as a
defect in section 8); no model above 200 MB; the speech recogniser is Vosk with a 30.7 MB Arabic model downloaded once;
the intent model is a 630,961-byte, 16-class sparse linear classifier; Egyptian colloquial Arabic, not Modern Standard;
every external action behind one confirmation that names its consequence; and a person who cannot check the result
afterwards.

---

## 1. The pipeline, stage by stage

### A0. Capture
The microphone, held by a foreground service of type microphone. At the moment capture begins the app records
`sessionAtStart = engine.session()`. That id is the identity of *this* utterance; nothing may change it while capture
runs. There is no other state at this stage.

### A1. The gate: six refusals, in order
Cheap tests before any understanding, because a stray sound must not become a command:

| # | condition | code | why |
| --- | --- | --- | --- |
| 1 | no listening session was opened | NO_SESSION | nothing to attribute the result to |
| 2 | the result's session differs from `sessionAtStart` | STALE | a late result from an earlier utterance |
| 3 | the app is speaking, or spoke within its grace window | MUTED | the app must not hear itself |
| 4 | fewer than 3 non-space characters | THIN | a cough, a door |
| 5 | exact match on a known list of recogniser hallucinations | GHOST | engines invent words on silence |
| 6 | the transcript contains one of the app's own sentences | OWN_WORDS | echo through the speaker |

Any of the six stops the request. **Known defect:** today the refusal is silent; the reason exists in code and is never
spoken. A silent refusal is indistinguishable from a broken app to the person holding the phone.

### A2. Normalisation
Diacritics and tatweel dropped; أ/إ/آ→ا, ة→ه, ى→ي, ؤ→و, ئ→ي; whitespace collapsed. Everything downstream compares in this
form. The original text is kept for message bodies and logs.

### A3. The parser decides first
A hand-written parser maps the sentence to one of: CALL, DIAL, OPEN_APP, WA_STATUS, WA_MESSAGE, SEARCH_IN, LAST_CALL,
MISSED_CALLS, UNKNOWN. It extracts slots (the person, the app, the text, the query). If the parser is confident and the
sentence needs no model for free text, the request goes straight to A7, skipping the model entirely. This ordering is
deliberate: the common commands are handled by rules that cannot hallucinate, and the model only sees what the rules
could not place.

### A4. Memory before intelligence
Before any model, the app checks whether he has said this sentence before and reuses the stored interpretation. A known
sentence never costs a classification.

### A5. The intent model, only when its switch is on
The model is a sparse linear classifier over hashed unigrams and bigrams of the normalised text, stop words removed,
numbers collapsed to a placeholder. Before scoring it repairs obvious recognition damage: a word one edit away from
exactly one known word, or one word split into two known words, and only when the sentence already contains an anchor
word the model knows. The score per intent is a weighted sum with inverse-document-frequency weighting and a boost for
bigrams, normalised to 0..1.

Decision: the winner must clear a **threshold** and lead the runner-up by a **margin** (2%). If it does not, the model
path stops and the parser's answer (or nothing) continues. If it does, the model supplies the intent and the request
continues to A7.

**Two numbers here disagree across our own documents and must be reconciled:** the pipeline document states a default
threshold of 0.45 with a calibration routine, while the model report states 0.55 as the shipped gate. One of them is out
of date. This is exactly the kind of thing an outside reader should be told rather than left to discover.

### A6. A compound sentence
Two requests in one sentence are split at a standalone «و» or a strong joiner, **only when both halves are commands the
app already knows**. Each part becomes a step, and only CALL, OPEN, STATUS, SEND and SEARCH may be steps. If the split
fails and the sentence looks compound, the whole request is refused with one sentence: «الجملة دي فيها أكتر من طلب،
ومقدرتش أفصلها».

### A7. Who, and which app
Before anything is shown, every person and every app is resolved locally:

1. The recipient resolver finds a trigger word (رسالة، مسج، ابعت، بعت، بلغ، قول…), skips fillers, and tries one, two and
   three-word names against the contact list.
2. Two different people match → the request stops and he is asked which. Never the first of a tie.
3. A preposition ل/ب/ك is stripped **only** when the spoken word resolved to nobody, so «كريم» is not turned into «ريم».
4. Several contacts with the same name → he chooses.
5. For a call: a missing number, a short number, or an undialable number stops the step with its own sentence.
6. For an app: exact name or alias, then a partial with exactly one candidate, then the installed label, then one letter
   of tolerance, else nothing. Never a guess between two apps.

### A8. The confirmation
The whole plan is resolved before any screen opens: names from his contacts, apps from his installed list, the message
text exactly as he dictated it. The plan is stored under an id and shown; **the plan that executes must equal the plan on
screen byte for byte**, the id is taken once, and it expires after 120 seconds. One step type runs without a screen: a
bare "open app".

### A9. Execution: five step types
| step | sequence | stops |
| --- | --- | --- |
| OPEN | resolve the app, `startActivity` | not found, cannot open |
| CALL | number check → CALL_PHONE permission → `ACTION_CALL` | each with its own sentence |
| SEND | wait for WhatsApp in front → open the chat → find the edit box whose hint says message → type → find the send control → press → verify | service absent, wrong app in front, no send control, not sent |
| STATUS | same package discipline → status composer → post control → verify | service absent, not posted |
| SEARCH | type into a search field only if the step is a search, the node's recorded label says search, one node by full id, package matches | wrong node, wrong package |

A failing step stops the whole plan and says which step failed and what did not run.

### B. The cloud path (a defect, kept here because it is live)
When nothing local understood the sentence, the app may ask a remote model. What may leave is bounded: nothing about his
apps if his sentence names one; at most three matching labels if it names none; a count if none match. The reply is
parsed with seven allowed verbs (CALL, OPEN, STATUS, SEND, SEARCH, ASK, SAY), an unknown verb refuses the whole plan, SAY
and ASK cannot be mixed with steps, at most five steps, and **every name is resolved locally afterwards — the remote
model never supplies a phone number**. The plan then goes through the same confirmation as a local one.

This path contradicts the product's own rule that nothing on the main path may depend on the network, and it is listed
in section 8 as the most serious open defect.

### C. The route path: an app the app has never seen
For a flow inside an app with no stored route, the app asks a model for a **route**: a short plan whose every step carries
a tap target (a node id, or a role plus a cell on a 6×10 grid), an **expectation it can check**, and a sentence of at most
120 characters. What leaves the device is his sentence, the goal, the package, and a **skeleton** of the screen: roles,
id tails, grid cells, flags and a type marker instead of any text. A route is refused unless the package matches the app
in front, the first target is on the screen now, and two consecutive steps do not repeat a target. It runs behind one
press with a 45-second auto-close, and each step is tap → wait 700 ms → read → check the expectation → continue or stop.
A miss stops everything and the run teaches nothing.

### D. The explorer: learning a way in
For screens where no route exists and no model is wanted, the app can explore. Before any press, a safety gate checks that
the app in front is the expected one, the node is visible, enabled, clickable, and **not** editable, checkable or a
dismiss control. A walk settles 800 ms after a press, gives one step 8 seconds, allows two retries, and then offers him
the two real choices. An editable node is never pressed. Destination finding prefers an exact id, then an exact
description, then an exact label, then a partial that must reach a score of 80 to count; a tie is broken by evidence,
then parent text, then clickability.

Learning: a route moves from PROPOSED to OBSERVED on one clean observation and to CONFIRMED after three. **Known gaps:**
the observation call always passes a "new session" flag (audit S3), and the success note is written even when the
confirmation screen only opened (audit S4).

### E. What the app remembers
Only a verified success teaches: habits, the model's own vocabulary, and lessons. A failed expectation teaches nothing and
is recorded with its reason. **Known defect:** the status path reports success when the confirmation screen opens, so a
cancelled or failed post is learned as a success. That is a learning bug with a safety consequence, and it is open.

---

## 2. What the model does, and what the rules do

| job | who does it | why |
| --- | --- | --- |
| intent of a sentence the grammar knows | the parser | cannot hallucinate; instant; explainable |
| intent of a sentence the grammar does not place | the model, if its switch is on | the parser's coverage ends where the model begins |
| slots (person, app, text, number) | the parser, always | a model must never invent a phone number |
| a known sentence said before | memory, before either | the cheapest correct answer is the one already computed |
| the decision to ask | the threshold and the margin, then the ambiguity rules | one place decides, and it says which rule fired |
| anything that leaves the app | the confirmation | no model and no rule may bypass it |

The model's measured numbers, on sets written before it was trained: 96.22% exact intent on his own 185 hand-written
sentences with the rule in front; 88.8% on merged, split and English-verb input against 66.0% for the rules alone; 79%
ask rate on half-heard sentences; 577/577 on sentences that must be refused as out of scope; 0 of 923 ordinary commands
wrongly refused. All measured on transcribed text, not on audio.

---

## 2A. Context per command: what it gathers today, and the direction we want judged

**His second point, in his words: not every command should gather everything. It should think about its direction first,
retrieval-style, and only what that command needs should enter the decision.**

What happens today, and what each part costs:

| what is gathered | when | cost today |
| --- | --- | --- |
| the whole sentence normalised, plus a memory lookup over every phrase he has ever completed | every request, before any understanding | proportional to the number of stored phrases |
| a classification over the full vocabulary | every request whose parser answer is not confident | 630 KB model, 29 µs on desktop, unmeasured on the phone |
| every candidate contact matching a spoken name, tried at one, two and three words | every CALL and SEND, before the confirmation | a contact query per candidate; the honest cost depends on his contact count, which we do not know |
| the app dictionary scan, exact then partial then label then one-letter tolerance | every OPEN and SEARCH | a scan over the installed app table |
| the whole screen tree, for every step | every step of every plan | 10 to 40 ms claimed, unmeasured |
| the route and knowledge entries for the package | before a route runs | a lookup keyed by package plus goal |
| up to three app labels, or a count | only on the cloud path | network round trip, 4 s connect timeout |

The pattern is that resolution is **eager**: the app resolves the whole plan (names, apps, text) before the confirmation
is drawn, and reads the full tree for each step. That is defensible for safety, because a plan resolved before it is
shown cannot change under him, but it is also where a simple command spends most of its time.

**The direction we want judged, stated as a design rather than a hope.** Intent first, then retrieve only the slice that
intent needs, and let nothing else enter the decision:

1. **Classify before gathering.** The intent and its slots come from the classifier or the parser, and the intent decides
   what to retrieve. A call needs contacts; a status needs the composer; a calculator needs neither.
2. **Retrieve by key, not by search.** The retrieval keys are already in hand: the intent, the spoken slot text, the front
   package and the screen signature. On a 3 GB phone a keyed lookup into a small index beats an embedding search on every
   axis that matters: latency, memory, and the ability to say why something was retrieved.
3. **The index, built offline from four things:** the installed app list with its aliases; the contact index, queried by
   prefix and never walked; the knowledge base keyed by package, goal and signature; and the intent-to-slot-to-role map
   that says which node roles an intent can even use.
4. **Only the slice enters the decision.** A call decision sees the recipient candidates and nothing about apps or
   screens; a status decision sees the composer's nodes and nothing about contacts; a route step sees the nodes matching
   its own expectation.
5. **The confidence floor stays where it is.** Retrieval narrows what is considered; it must not lower the bar for
   acting. A slice that is empty is an answer ("this app cannot do that"), not a reason to widen the search until
   something appears.

What is genuinely uncertain and belongs in the outside review: which retrieval shape fits a voice command on a weak
phone; whether the index should be built from the knowledge base alone or also from the app dictionary and contacts;
how to keep the confidence floor intact when the retrieved slice is small; and whether intent-first retrieval can still
resolve a sentence that names an app and a person at once.

**The slice table, per intent.** This is designed and not built. It is the concrete thing the outside review should
judge, because it is the whole of his 12:55 point in one table.

| intent | what the slice contains | what it must not touch |
| --- | --- | --- |
| call | the contact ring, the call permission, the dialer | the app index, the WhatsApp package, the screen tree |
| open app | the app index only | contacts, WhatsApp state |
| status | the WhatsApp package, the status route, the accessibility state of the composer | the contact ring |
| send | the contact ring, the chat identity check, the send route | the app index, the status route |
| clock, calculator | the time or arithmetic parser | everything else |

What that saves is the work, not the classifier: the model already costs 36 microseconds (section 7), and the gathering
is where the seconds are.

**The progressive widening, which is the shape he asked to be judged.** Retrieval is confidence-driven, not a filter, and
nothing is cut off:

1. Start with the narrow slice the intent needs (the table above).
2. Compute the decision and its confidence on that slice.
3. If confidence comes back below the floor, **widen the slice by one ring and decide again**, rather than refusing or
   guessing.
4. Only when the widening budget is spent and confidence is still below the floor does it ask him.

The full index stays in the app. It is simply not loaded or scored on every command. A widening counts as a step, so the
eight-step ceiling and the loop counters in section 6 apply to it exactly as they apply to a tap.

**Three questions for the outside review, stated so they can be answered rather than admired:**

- **How is the widening triggered without paying the full cost?** What is measured to decide that the slice was too
  small, and how is that decision made cheaply enough to stay inside the budget?
- **What should the widening order be?** Which ring comes first: more contact candidates, more app aliases, the screen
  tree, the route store, the learned phrases?
- **How does the floor stay fixed while the retrieved set grows?** Widening changes the denominator, so how do we keep
  0.70 meaning the same thing at the first ring and at the third?

## 2B. The text engine: repair before understanding

His third point, refined twice and now specified: a complete input-side engine that improves phrasing, sentence and word
accuracy, **like a search engine's query understanding** — correcting accurately and understanding — not dictionary
substitution. It serves the voice path and a plain text box identically.

**Shape.** One string in, from speech or typed badly. One canonical sentence out, plus a confidence. It sits before the
parser, so everything downstream sees repaired text, and the repaired text is what the confirmation shows him.

**Stage 1, candidate generation from what actually arrived, never a rewrite.** Per token: character edits within one or
two (deletion, transposition, substitution, insertion); the Egyptian phonetic collapses the app already normalises
(ء/ا/ى, ه/ة, ي/ى, ث/س, ذ/ز, ق/ء); and word-level candidates from the three vocabularies the app already holds: the
216,097-word lexicon, the 311,795 bigrams, and his own device words — app labels, contact names, and phrases he has used
before. Candidates are offered, never applied.

**Stage 2, scoring by context, not edit distance.** A weighted sum of: the intent model's own score for the candidate
sentence (36 microseconds, already measured), the bigram language term, whether the app in front is the one the reading
implies, his last few commands in the session, the routes that exist for that app, and whether the words are in his own
vocabulary. The output is calibrated onto the same 0 to 1 scale as the classifier, so **the 0.70 floor applies unchanged
and no second threshold enters the system**.

**Stage 3, the decision in three steps.** At or above the floor: return the canonical sentence. Between the ask minimum
and the floor: widen, both more candidates and the retrieval slice, score again, keep the best. Still below: show the best
reading and ask «قصدك: …؟», and never act on it.

**The honesty rule, enforced as a test rather than a comment:** no candidate may introduce a token that was not in the
input and is not in his own device vocabulary. It may repair, join, split, reorder and pick a different known word; it
may not add a verb, a name or a recipient he did not say.

**Cost caps and measurement.** Twelve candidates per token, two hundred per sentence; scoring reuses the classifier
already paid for; target under 20 ms per sentence on his phone; and the harness reports the cost of widening once, twice
and three times on the same 360-sentence run. Accuracy is reported against today's corrector on his own sets — the
194-sentence app set, his 185, and the 80 pinned dialect sentences — as repair accuracy and end-to-end intent accuracy,
with the failing sentences listed rather than counted.

The 189 ms load is already off the caller's thread (commit cbe58d4), and the twelve fixed 300 ms retries now wait only
while the app's own voice may still be playing, so a silent command pays 80 ms.

**What the outside review is asked, judged against those measured numbers and not against taste:** what they would change
in this engine; what the candidate generator and the context scorer should be on a weak offline phone; how many
candidates is right; and how it should be measured against the plain dictionary corrector already in the repo.

## 3. Routes, and what makes one trustworthy

A stored route is a sequence of screens joined by taps, one row per package plus goal, with a confidence and a state. It
is written only after a run in which every expectation was met. It is invalidated by an app version change (back to
PROPOSED), by a screen signature change, or by two consecutive failures. A route that is not CONFIRMED is offered as a
question, never executed silently. The route format has seven required keys per step, including the expectation and the
sentence he will hear, and a step without either is refused at parse time.

---

## 4. Confirmation and safety, as predicates

An action may run only if all of these hold, and each is a boolean test over records the app already holds:

1. **Licensed by his sentence** — the words of his sentence name the object and the commitment.
2. **Evidence present and consistent** — the screen was read, the node exists, nothing contradicts.
3. **Confidence at the threshold for the class** — 0.70 for anything irreversible, 0.40 for read-only.
4. **Irreversible implies his confirmation** — and the confirmation names the consequence, not the button.
5. **Destructive only if named** — delete, remove, clear, block, pay.
6. **Ethics clean** — the fixed layer refuses 30 of 30 harmful sentences and 0 of 30 ordinary ones.
7. **Inside the step budget** — eight steps, one question, one confirmation.

If none survives, the outcome is ask or refuse. There is no best-available fallback.

---

## 5. The knowledge base

One entry shape for apps, screens, goals, steps, controls and names: key, payload, confidence, state, versions, counters,
and **evidence records**. An entry with no evidence cannot be created. A model's answer may exist only inside a NOTE below
0.40 and can never be acted on. Confidence starts at 0.20, gains 0.25 per confirmed success, loses 0.40 per failure, 0.30
per app version change, 0.50 per screen signature change and 0.02 per week unused. States: NOTE below 0.40, CANDIDATE
0.40 to 0.69, KNOWLEDGE at 0.70 and above, STALE on any mismatch, CONFLICT when two entries disagree. Unreferenced entries
retire with a tombstone, and a build-time audit fails on an entry without evidence or a decision that acted with no
evidence ids.

---

## 6. How failures are handled

Every retry, re-ask and repair has a counter and a ceiling, and each ceiling has a sentence he actually hears:

| operation | ceiling | sentence |
| --- | --- | --- |
| re-read the same screen | 2 | «الشاشة مش بتستقر، هقف هنا» |
| re-ask him | 1 per request | «مش فاهم، قولّي تاني بعد شوية» |
| repair a misheard sentence | 1 | «مش متأكد من الجملة، أعيدها؟» |
| re-tap the same control | 1 for navigation, 0 for anything irreversible | «الزرار مش بيستجيب، هقف» |
| same step twice with no new information | 1 | «مفيش حاجة اتغيرت، أوقف؟» |
| two reads with different screen signatures | 2, then abandon | «الشاشة بتتغير، هسيبك تكمل» |
| whole request | 20 s | «خدت وقت طويل، هقف» |

A send whose result cannot be verified is reported as **unknown**, never retried, and never claimed as delivered.

---

## 7. Timing: what is measured, what is a placeholder

Measured by the builder on the build machine, 360 sentences, warm JVM (`docs/LATENCY.md`, `test/Latency.java`). **The
caveat travels with every number: this is the decision stage on an x86 desktop, not on his phone.**

| stage | p50 | p95 | note |
| --- | --- | --- | --- |
| model load | 8 ms | — | once per process |
| the model's guess | 36 µs | 800 µs | |
| the ethics pass | 124 µs | — | |
| the whole decision, including the act/ask/refuse gate | 36 µs | 1.2 ms | |
| the corrector's lazy load, at the first misheard word | 189 ms | — | 216,097 words and 311,795 bigrams, loaded on whichever thread asks; on a Helio P22 that is the shape of a second or more |

**The conclusion, stated as ours rather than as a hypothesis: the model is not the cost.** The 0.70 confidence floor
stays exactly where it is, and no change to the model's work is worth a line of code. What he feels is **waiting, not
thinking**, and the waiting has named causes:

**Update, same day:** the builder has already fixed the fixed-sleep causes (commit a0e590d) and `PaceTest` states the
shape of the trade honestly. The list below is therefore the record of what was wrong, not a description of the current
build.

- **Fixed sleeps between steps.** `WhatsAppStatusService.postDelayed` at lines 482, 517, 527, 534, 552, 582, 612 and 621
  waits 800, 500, 700, 900, 500, 600, 600 and 500 ms, so a five to seven tick status flow spends three to five seconds
  asleep by construction.
- **Retries by timer.** `ListeningService.scheduleRetry(300)` appears at twelve call sites.
- **The corrector's 189 ms load**, on whichever thread asks for it, which on this phone is the shape of a second or more.
- **One deliberate cost that stays:** `identity(root)` runs twice per send, before typing and before the press. It is the
  check that stops a message reaching the wrong chat, and it is not to be optimised away.
- **The confirmation screens sit on countdowns:** 20 s for a status, 45 s for a route, 15 s for a call. A screen waiting
  on a countdown is exactly the fear he describes: it reads as the app having forgotten him and thinking about something
  else.

What is still a placeholder after this measurement: recognition latency on his phone, the accessibility tree read, the
700 ms step settle, the 800 ms explorer settle, the contact ring's cost, and the four checkpoint timings from the
responsiveness contract. Everything in the decision stage is now measured; everything in the gathering and the waiting is
not.

---

## 8. Known defects and open gaps, named

1. **The cloud path is live** in the main pipeline, which contradicts the offline rule. Removing it is a product decision
   with a behaviour cost (some sentences will become "I did not understand" instead of being answered).
2. **The model threshold disagrees** between two documents (0.45 with calibration, against 0.55 shipped). One is stale.
3. **Learning counts an opened confirmation as a success** on the status path (audit S4), so a cancelled post teaches the
   wrong lesson.
4. **Route observation always claims a new session** (audit S3), which weakens the three-success rule.
5. **No mutual exclusion around a send** (audit S15): two sends can interleave state.
6. **Refusals at the gate are silent**, so a blocked command looks like a dead app.
7. **Every timing number is a placeholder** (section 7).
8. **Nothing has run on the phone**, so no screen, no recogniser and no contact list has ever been exercised on the device
   the product is for.

---

## 9. What a reviewer should attack, and the questions worth answering

1. Is the split between a hand-written parser, a memory lookup, a 630 KB classifier and a remote fallback the right shape,
   or should the classifier see every sentence and the parser be demoted to a feature source?
2. The gate's six refusals are ordered cheap-first. Which of them can be replaced by a single calibrated score without
   losing the ability to say *why* a sentence was refused?
3. Is the margin rule (winner must lead by 2%) the right way to buy abstention, or is a calibrated probability with a
   single threshold better on a 16-class problem with this much class imbalance?
4. Should a route's expectation be a screen signature, a specific node's presence, or a postcondition on app state? Today
   it is a mix, and the mix is not specified in one place.
5. What is the smallest change that removes the cloud path without making the app refuse sentences it currently answers?
6. Where should the confirmation live so that it cannot outlive the thing it confirms: a token with an expiry, a
   revalidation immediately before execution, or both?
7. Is the explorer worth keeping, given that it can press controls the app does not understand, and what would replace it?
8. What is the cheapest instrumentation that produces the four checkpoint timings on this phone in one day?

---

## 10. Constraints a replacement must respect

- Offline at run time after the one-time model download; no network call on the main path.
- Every action that leaves the app behind one confirmation naming the consequence.
- A model no larger than 200 MB, and the whole app under 400 MB peak on 3 GB of RAM.
- Android 9, API 28: no accessibility screenshots, so the tree is the only free capture path.
- Egyptian colloquial Arabic, for a user who cannot check the result afterwards.
- The four flows must not get slower or less safe than they are today; anything that trades safety for speed is rejected
  by default.

## خلاصة بالعربي

التقرير ده بيشرح البرنامج من أول ما يسمع لحد ما ينفذ، ومكتوب عشان أي حد بره المشروع يقدر يقراه ويحسّنه.

١- الطريق: سماع، وبعدين ستة رفض سريعة (مفيش جلسة، نتيجة قديمة، بيتكلم، صوت قصير، كلمة مخترعة، سماع لنفسه)، وبعدين
تطبيع الحروف، وبعدين القواعد بتحاول الأول، وبعدين الذاكرة، وبعدين الموديل لو مفتوح، وبعدين الجملة المركبة، وبعدين
مين وأنهي تطبيق، وبعدين التأكيد، وبعدين التنفيذ.

٢- الموديل مش بيعمل كل حاجة: القواعد بتفهم الجمل المعروفة، والموديل بيكمّل اللي القواعد ما عرفتهوش، والأسماء والأرقام
بتتحل محلياً دايماً، ومفيش موديل بيقدر يبعت رقم تليفون.

٣- التأكيد مش زينة: الخطة بتتحل قبل ما الشاشة تفتح، واللي بيتنفذ لازم يطابق اللي على الشاشة حرف بحرف، والتوكن بيتاخد
مرة واحدة وبينتهي وقته.

٤- الأعطال: كل إعادة محاولة ليها عدّاد وسقف وجملة بيشوفها، والرسالة اللي مش متأكدين إنها وصلت بتتقال "مش متأكد"، وما
بتتبعتش تاني.

٥- الأوقات: كل رقم مهم على التليفون لسه مكان مؤقت. اللي مقيس فعلاً هو دقة الموديل على الكلام المكتوب وسرعته على
الكمبيوتر. وأول حاجة تتقاس على التليفون هي سرعة السمع، وبعدها قراءة الشاشة، وبعدها ثبات الخطوة.

٦- وفيه عيوب مكتوبة بالاسم: مسار السحابة لسه شغال، والحد بتاع الموديل متعارض بين مستندين، والتعلّم بيعتبر إن الحالة
اتنشرت لما شاشة التأكيد تفتح، ومفيش حاجة اشتغلت على التليفون لحد الآن.
