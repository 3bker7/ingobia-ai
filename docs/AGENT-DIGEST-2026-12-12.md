# The agent digest: what the open projects teach, and the nucleus we build ourselves

Dated 2026-12-12. Revised the same day after external review. Read with ROUTES, AUDIT, OPEN-PROBLEMS,
LICENCES, and the two review files (external-review-chatgpt-2026-12-12.md,
external-review-gemini-2026-12-12.md).

**Revision note.** Rules 2 and 3 changed after ChatGPT and Gemini reviewed this document. Rule 3 as first
written was wrong, and both reviewers found it independently. Part 5 records the four things neither they nor
we had, and the two review proposals we accept or reject. Part 6 turns the three experiments into build specs.
Anyone who read the first version should read rules 2 and 3 again before implementing anything.

The open-source survey asked what we could take. This document is the part that survives the answer: the
understanding and the method, in our words. It contains no code, no file paths from those projects, and no
licence text. It says how each one works, what it does that we do not, what we do that it does not, and the
rules we will implement ourselves. It is written to be handed to an outside reviewer as it stands.

One constraint on what "learning from" may mean, said once and then dropped: the most complete Android agent
app we read is under a copyleft licence with a network clause. We read it for understanding. We do not copy
from it, and we do not copy from anything whose terms are unclear. Ideas are not copied; every line we ship is
ours.

## Part 1 — The projects, in our terms

For each: how it sees the screen, how it represents elements, how it decides what to press, how it confirms a
step landed, how it recovers when a step fails, how it stores what it learned, and where it stops.

### 1. Mobilerun (framework) and its on-phone companion (companion app: copyleft, read only)

* **Sees the screen:** a companion app on the phone runs as an accessibility service and serialises the node
  tree to JSON when asked; the framework on a computer asks for that state, sometimes together with a
  screenshot.
* **Elements:** the full node tree with bounds, text, labels, ids, roles and flags. Coordinates are normalised
  to a 0-1000 grid so one number works on any screen size. It caps tree depth and drops nodes that are only a
  sliver visible, which is how it survives deeply nested apps without blowing up its own prompt.
* **Decides:** a hosted language model on the computer reads the state plus the task and returns one action.
  Nothing is decided locally.
* **Landing check:** it takes a fresh state after each action and asks the model to notice whether the screen
  changed. Nothing structural is enforced.
* **Recovery:** the loop continues with the new state; a stuck agent re-plans. There is no refusal and no stop
  condition other than the model saying it is done.
* **Learning:** none that survives the session.
* **Where it stops:** it needs a computer or their cloud and a model endpoint at run time. The phone is a
  peripheral. The phone side is also the part we may not copy.
* **Worth:** the tree-serialisation discipline (depth cap, visibility filter, normalised coordinates), and the
  insight that the phone side should be a thin, dumb, well-defined surface. We invert the second half: in our
  design the clever part has to live on the phone.

### 2. mobile-mcp (Apache-2.0)

* **Sees the screen:** the accessibility dump over the debug bridge.
* **Elements:** one line per element: a short handle for the element, then type, text, label, name, value, id,
  position and size, and only the states that differ from default. This is the best small format in the
  survey: readable by a small model, stable across screens, and every element ends up with a handle we can
  quote back to a human.
* **Decides:** an external model picks by handle or by coordinates; the server maps model coordinates back to
  device pixels.
* **Landing check:** none. It returns the new state and lets the caller judge.
* **Recovery:** none.
* **Learning:** none.
* **Where it stops:** no notion of a task, no confirmation, no safety, no plan.
* **Worth:** the element handle, the one-line format, and the separation between "coordinates the model talks
  in" and "pixels the device uses". The handle is what lets a confirmation screen name the exact node.

### 3. Open-AutoGLM (Apache-2.0)

* **Sees the screen:** state over the debug bridge or on-device, plus screenshots.
* **Elements:** textual state plus positioned targets.
* **Decides:** a phone-tuned model emits one action from a small fixed set: tap, swipe, type, back, home,
  launch, wait, finish.
* **Landing check:** takes a new state; no structural check.
* **Recovery:** this is where it earns its place. Its action result carries two outcomes that are not the
  model's business: a sensitive action asks a human callback before it runs, and a screen that needs a login
  or a challenge raises a "takeover" request and waits for the human. Both are fields in the result, not a
  sentence in a prompt.
* **Learning:** none.
* **Where it stops:** it needs a large model, and its phone build assumes a capable device.
* **Worth:** the action envelope with "needs confirmation" and "hand over to the human" as values. For our
  case that is the single most useful idea in the whole survey, and the one thing worth copying in spirit.

### 4. Mobile-Agent v2 and E (MIT)

* **Sees the screen:** screenshots, with a localiser that finds icon and text candidates on the image.
* **Elements:** regions and recognised text, not the accessibility tree. It therefore works on screens that
  have no tree at all.
* **Decides:** three roles. A planner picks the next sub-goal, an operator performs one step, a reflector
  watches the result and writes one short note about it. Version E adds experience: initial per-app tips,
  accumulated tips, shortcuts, and progress notes, so a repeated task gets easier.
* **Landing check:** the reflector compares before and after in words. No predicate.
* **Recovery:** the reflector re-plans; repeated failure ends the task.
* **Learning:** the tips and shortcuts store, human-readable, plus a task set with checkers.
* **Where it stops:** it needs a strong vision model, several model calls per step, and it has no
  confirmation.
* **Worth:** the one-line note per step is cheap memory we do not have between sentences, and the tips layer
  is a better shape than our flat frequency table.

### 5. AppAgent (MIT)

* **Sees the screen:** screenshots with a numbered grid drawn on top, plus a tree dump as a fallback.
* **Elements:** numbered marks on the picture, so the model answers with a number.
* **Decides:** an explorer, either autonomous or watching a human demonstration, writes documentation per
  element: what it is, what it does, what happens after it is used.
* **Landing check:** compares successive screenshots in words.
* **Recovery:** exploration simply moves elsewhere. Nothing is enforced.
* **Learning:** the documentation set, keyed by the label the app itself shows for the element. This is the
  strongest transferable idea in the survey: knowledge keyed by label survives an app update; knowledge keyed
  by position does not.
* **Where it stops:** it needs a vision model, and the documentation is prose, so it drifts and cannot be
  checked.
* **Worth:** teach-by-demonstration, and label-keyed knowledge.

### 6. AutoDroid (MIT)

* **Sees the screen:** the tree.
* **Elements:** a UI transition graph. Nodes are screen states, edges are actions, learned by exploring an app
  ahead of time and then queried at run time.
* **Decides:** ask the graph first ("has this screen been seen, and what leads where?"), and call a model only
  for what the graph cannot answer.
* **Landing check:** an edge is recorded only when the resulting state matches the recorded one.
* **Recovery:** falls back to the model.
* **Learning:** the graph, persisted per app.
* **Where it stops:** a model is still in the loop, and the graph is tied to one app version.
* **Worth:** it is the closest thing to our own screen map, and it argues our direction: a remembered
  transition is faster, cheaper and more reliable than asking a model. Ours is that plus confirmation and a
  stopping rule.

### 7. UI-TARS and the grounding-model family (licences in LICENCES)

* **Sees the screen:** pixels only.
* **Elements:** none. It answers with a point or a box on the image.
* **Decides:** one action per step from a fixed grammar, with a short thought before the action.
* **Landing check:** none. **Recovery:** none. **Learning:** none.
* **Where it stops:** two to seventy billion parameters. Even a two-billion model is over a gigabyte in memory
  at four bits, six times our ceiling. The academic grounding models (SeeClick, OS-Atlas, ShowUI, and the
  rest) are the same story, and two of them have no clear licence for their weights.
* **Worth:** the action grammar, the coordinate-normalisation approach (scale the image to a fixed grid and
  answer in that grid), and a clear negative result: this whole category is out of reach at our size.
  Florence-2-base, at a quarter of a billion parameters and MIT, is the only grounding model that could
  conceivably fit under 200 MB, and only as a quantised build nobody has measured for us.

### 8. The computer agents, briefly

* **UFO (MIT):** splits into a host agent that reads the request and picks the application, and an app agent
  that knows one application's controls. Worth: the split matches our per-app maps, and it shows that
  reliability comes from per-app knowledge, not from a better planner.
* **Agent-S (Apache-2.0):** grounds first, acts second, re-grounds after acting. Worth: grounding is a
  separate, checkable step rather than something mixed into the decision.
* **Self-operating-computer (MIT):** the minimal screenshot-to-action loop. Worth: how little is needed when
  nothing is promised to the user.

### 9. The harnesses and the accessibility references

* **AndroidWorld (Apache-2.0):** a task suite where every task carries its own checker that reads device state
  and decides pass or fail. Worth: a test is a task plus a machine-checkable end state, not a screenshot a
  human looks at.
* **Maestro (Apache-2.0) and uiautomator2 (MIT):** declarative flows on a real device: tap, assert,
  screenshot. Worth: the flow file is the regression test we do not have. Nothing of theirs ships.
* **TalkBack (Apache-2.0):** how a screen reader walks a tree and announces it. Worth: the announcement order
  and the focus discipline for the elderly layer.
* **Shizuku (Apache-2.0):** uses the debug bridge from inside the phone, no computer and no root. Worth: a
  door for actions the tree cannot do. The price is a pairing step that is too much to ask of our user today.

## Part 2 — The comparison that matters

### What they do that we do not

Blunt, and in the order that hurts.

| they do | we do not | what it costs us today |
| --- | --- | --- |
| Read a screen that has no accessibility text, from pixels alone | Our design assumes the tree has something to say | A canvas-drawn app, a game, or a screen of unlabelled icons stops us; we say we cannot, and he does it himself |
| Improvise a multi-step plan for an app nobody has mapped | We refuse when no rule and no map match | A first-time app needs teaching; a cloud agent would at least try something |
| Localise a target from a picture | We localise only from the tree | An image button with no description is unpressable by us, however visible it is to him |
| Improve at an app from one exploration run or one human demonstration | We have a learned frequency table and our own explorer, but no "watch him do it once" path | Learning a new app costs us many interactions instead of one demonstration |
| Keep a short written note of what happened, step by step | We keep session state (last recipient, last plan, last failure) but no narrative memory | A request split across two sentences can lose the thread |
| Ask a human mid-task with a structured hand-over (login, challenge) | We have confirmations but no first-class "you do this part, I will wait" outcome | A login or a CAPTCHA is a dead end instead of a hand-over |
| Run a whole task suite against machine checkers on a real device | We have JVM tests and source guards; nothing has run on a phone | The biggest gap on this page: the seventeen findings came from a reader, not from a test run |

### What we do that they do not

| we do | they do not |
| --- | --- |
| Understand Egyptian colloquial Arabic, including mis-heard variants, with a 98 KB model and a 120 ms budget | Not one of them touches Arabic, let alone a dialect |
| Refuse instead of guessing, and say the reason out loud | All of them prefer an action to a refusal |
| Show the consequence and the exact target before acting, and act only on his press | One has confirmation at all, and it is a callback, not the product |
| End the plan exactly where his sentence ends, and ask about the next step | They run to task completion and stop |
| Keep every personal thing on the phone, with a shareable map layer that contains no person | All of them are cloud-first by construction |
| Work with no network and no key | None of them do |
| A deterministic, inspectable plan: seven keys per step, one checkable expectation per step | Theirs is a model's improvisation, re-derived from scratch every step |

## Part 3 — The nucleus: eight rules we implement ourselves

Each rule is ours to build and ours to hold with a test. The gap line names the finding or open problem it
answers; the source line names only where the idea came from.

**1. One action envelope, no exceptions.** Every action the app can take passes through one function that
returns the same small record: what it did, whether it landed, whether it needs his press, whether it needs
him to do it himself, and one sentence of reason. No path may act without passing through it, and a test
asserts that every action class is reachable only that way.
*Gap closed:* S1 (a route's taps bypassed every safety class) and the missing hand-over path.
*Idea from:* the one project that treats confirmation and hand-over as data rather than as a prompt line.

**2. The confirmation names the consequence, not the target.** Before anything leaves the phone he sees, in
one short Arabic sentence: who receives it (a person, a group, or a status his contacts can see), the exact
text, which app carries it, and one line on whether it can be taken back. The target is still named — the label
his own screen uses, with the element handle small underneath — because a correct consequence attached to the
wrong button is the same failure in the other direction. And the approval is bound to what he approved: if the
target, the package, or any parameter of the action changes between his press and the execution, the approval
is void, the action stops, and it asks again.
*Gap closed:* S1's second half (he approved a sentence, not a target), and the deeper gap both external
reviewers found — we were verifying that he approved an element, not that he approved what the element does.
*Idea from:* the consequence-based consent proposal in the ChatGPT review, adopted as a rule rather than a
suggestion.

**3. A step is verified by the type of action it is, and nothing is called a success without its own evidence.**
Navigation checks the destination screen. A toggle checks its own checked, selected or focused state. A message
checks the app's own terminal result, not the composer opening. A call checks the phone's call state. A launch
checks the foreground package. A step whose type has no verifier is refused when the plan is built, and an
action that cannot be verified at run time is reported as **unverified** — never as success, and not
automatically as failure either.

**This replaces the first wording of this rule, which said a tap that leaves the screen byte-identical is a
failed step. That wording was wrong, and both external reviewers found it independently.** A call can start, a
toggle can flip and a field can take focus without changing the tree, so the old rule would have reported
false failures on correct taps; and a screen that does change is not proof that the external effect happened,
so it would also have reported false successes. Saying "the screen moved" is not verification.
*Gap closed:* S5, S4, and the whole class of "we reported success because something moved".
*Idea from:* ChatGPT's criticism 2 and Gemini's criticism 3, which landed on the same fix from different
directions.

**4. Act on the node in front of us, at the moment we act.** The target is resolved against the live tree in
the front package, never against a stored coordinate. If the front package is not the one the plan was
confirmed for, stop.
*Gap closed:* S2 and S8, and a whole class of drift as apps update.
*Idea from:* the grounding-is-a-separate-step pattern in the computer agents.

**5. Learn only from the end of the road.** A step counts as learned only when the app's own terminal result
confirms it, and a route may be stored only after one full run on the phone in which every expectation was
met. A correction is a first-class event, not an overwrite.
*Gap closed:* S4 (success inferred from a screen opening) and the "a wrong word stays learned forever"
problem.
*Idea from:* the reflector writing down what actually happened, and the tips store that accumulates
corrections.

**6. Two stores, one boundary, held by a test.** A shareable layer (packages, screen signatures, element
labels and roles, navigation outcomes) and a private layer (voice patterns, names, contacts, corrections,
session state). Nothing from the private layer may be written into the shareable one, and a test fails the
build if a personal string can reach it.
*Gap closed:* our layers document states the principle today; nothing holds it.
*Idea from:* our own design, sharpened by watching every one of them be cloud-first.

**7. Refusal is an answer, and a tie is a refusal.** Collect every candidate at the top score, refuse unless
one survives against all the others, and say the reason in his words. Calibration prefers a refusal to a
guess.
*Gap closed:* S7, S9 and S14.
*Idea from:* the opposite of what all of them do.

**8. Nothing is true until it ran on a device.** Every rule above is held by a device-level flow: the four
commands, a refusal, a wrong-screen stop, a hand-over, a learned-route walk. The flow asserts the end state,
not the absence of a crash.
*Gap closed:* the largest open problem in the repo, that no claim here has met a real screen.
*Idea from:* the task-plus-checker harness.

**Second wave, only if the nucleus holds.** Teach-by-demonstration: record one human run, generalise it to
labels rather than positions, store it as a candidate that must pass a verified run before it is used. A
per-app tips layer on top of the frequency table, with per-item use and correction counts. And a grounding
ladder for screens the tree cannot describe: on-device OCR of the visible text first, and only then, behind a
switch, a quantised vision model.

## Part 4 — The cloud question, answered plainly

**Is there a gap in our design that a cloud vision agent closes and we cannot, given offline and 200 MB? Yes.
One, narrow but real: understanding a screen the tree cannot describe, and improvising a plan for an app we
have never mapped.**

It bites in three places:

1. **A screen drawn on a canvas, with no labels.** Some banking and government apps, games, some players. A
   cloud agent looks at the picture and finds the button. We cannot.
2. **A brand-new app, first use, no map and no rule.** A cloud agent tries something plausible and often gets
   there. We say we cannot, and he teaches us.
3. **Content that exists only as a picture on screen** (a bill, a PDF preview, a photographed form). A cloud
   agent reads it. We do not.

**What we lose by not having it:** in those three cases he does the step himself, and the app cannot answer
"what is this on my screen?". That is the honest cost, and it is bounded: the apps he actually uses expose
their trees, and what we lose is a refusal, not a wrong action.

**What we should not do about it:** put a model endpoint on the main path. That trades the two things that
make this product trustworthy (nothing leaves the phone, nothing acts without his press) for coverage of
cases that are rare for him. The answer is the second wave: OCR first, a small on-device vision model only if
it can be measured under the ceiling, and teaching by demonstration for the apps that matter.

## Part 5 — What the two external reviews added, and what they got wrong

Five things neither review found in our documents and neither did we. Each is written here as what it means for
the build, not as a wish list.

**5.1 A local consented trace buffer.** Today, when a walk fails on his phone we have nothing to read: nothing
leaves the phone by design, and he cannot describe a failed tap. Build: an encrypted ring buffer on the phone
holding the last N steps (sentence as heard, the class of each step, the verdict and the evidence used, the
screen signature). No message text, no contact names — hashes and labels only. It never leaves the phone on its
own. Export happens only when he presses one button, and he sees what is being sent first. Size-capped and
rotated. The existing log page and the "check the app" report are its front end.

**5.2 A written threat model.** Accessibility automation is a security surface. Enumerate at least: an app that
draws misleading labels; a tree whose label and id disagree; a contact name that looks like another; another
app taking focus between the press and the tap (S2 today); a notification or overlay over the confirmation; an
accidental microphone activation; a hostile app asking to be the accessibility service. Each entry gets a rule
and, where it can be tested, a test. We have two of these already (package check, word-overlap refusal) and no
document that says what the rest are.

**5.3 Failure severity by consequence.** Not every mistake costs the same. Attach a severity to every action
class: read-only, reversible-local, external-irreversible. Verification strength, refusal thresholds and the
wording of the confirmation scale with it. Only external-irreversible actions need the full consequence
confirmation from rule 2; a read-only step does not, and pretending otherwise is how a confirmation becomes
noise he learns to dismiss. Severity is written to the log line.

**5.4 The Android lifecycle reality on ColorOS.** Corrected 12 Dec: the phone is an Oppo A1k on ColorOS 6, Android 9 (API 28), not MIUI. ColorOS differs from MIUI in ways that matter here: it has its own "Battery optimisation" per-app list and a "Startup manager" that decides whether an app may run in the background at all, the accessibility service is turned off by the system after some updates, and the exact menu names are ColorOS's, not MIUI's. What is the same: the manufacturer kills background accessibility services and revokes permissions after reboots and battery optimisation. Build: an explicit spec for reboot (re-arm), service
killed (foreground service with a visible notification, re-arm on resume), permission revoked (detect, then a
guided one-screen re-enable with the exact menu path for his phone), battery optimisation (ask once, with the
path), and a self-check screen that states the service state in plain Arabic. Test: kill the service and revoke
the permission from a debugging shell, and confirm the app either recovers or tells him what to do.

**5.5 Elderly comprehension as its own acceptance criterion.** Being understood is not understanding. He must be
able to tell apart, without coaching: a proposed action from a completed one; confirmation from cancellation; a
failure from a success; a clarification question from a request for permission. Build: four distinct words,
four distinct sounds and four distinct screens for those four pairs, and one supervised session with him as the
pass condition — 4 of 4, no coaching. This is the criterion nobody in either document had.

**5.6 Two review proposals recorded, one accepted and one rejected.**

* **Accepted: the two-option disambiguation question.** When the top two candidates are close, ask instead of
  refusing flatly: «قصدك أحمد محمد ولا أحمد علي؟» and accept «الأول» or «التاني» as an answer as well as the
  name. It still refuses to guess; it just refuses kindly. This is Gemini's proposal 2.
* **Rejected: plan-level batch confirmation.** Gemini proposed one confirmation for a whole navigation plan,
  with per-step stops only for send, pay, delete and call. That is right in general and wrong for this user: he
  asked for a press before every action, and S3 was closed in the audit precisely because a confirmed route
  acted without a button. The answer to confirmation fatigue is a cheaper, clearer confirmation — one short
  Arabic sentence and one big button — not fewer of them. ChatGPT reached the same conclusion from the other
  side: predictability beats fewer taps for an elderly user.

## Part 6 — The three experiments, as build specs

These are for the builder, not for a report. Each names what changes, the pass condition, and what to revert.
Order matters: E-A first, then E-B, then E-C. The workflow-memory experiment from the research document waits
until E-B holds, because both reviewers argued that memory without live validation makes mistakes repeatable
and they are right.

**E-A — Twelve device flows with end-state checkers.**
*Goal:* every claim in the repo has a device run behind it.
*Build:* twelve flows, each a sentence plus a machine check of the end state read from device state, not a
screenshot a human looks at: the four commands (call, open app, post status, send message); three refusals
(harmful, ambiguous name, app not installed); two hand-overs (an unexpected dialog, a login screen); one
wrong-screen stop (package changed between press and tap); two learned walks (one that lands, one that stops on
an unchanged screen). Each flow also asserts what the confirmation showed before it presses. Driver: a device
UI-flow tool plus a state reader, on a computer; nothing of it ships in the APK.
*Pass:* 12 of 12 green on his build, and each flow fails when its end-state assertion is removed. A flow that
passes while the app is visibly broken means the checker is wrong, and that is a bug in the flow, not a pass.
*Revert:* the flow.

**E-B — Typed postconditions per action class.**
*Goal:* stop reporting false failures on correct taps and false successes on wrong ones.
*Build:* an action taxonomy with one verifier each — NAVIGATE, TYPE, TOGGLE, SEND_MESSAGE, POST_STATUS, CALL,
LAUNCH, UNKNOWN. Every verifier returns VERIFIED, FAILED or UNVERIFIED, with the evidence it used. A plan is
refused when it is built if a step's class has no verifier. Evidence sources, in order of preference: the front
package, the screen signature, node attributes (checked, selected, focused, text), accessibility events (click,
content changed, window state), and for message and status the app's own terminal result already used for S4.
One log line per step: class, verdict, evidence.
*Pass:* 100 executions across the classes; at least 98% correctly classified; zero false successes on
SEND_MESSAGE, POST_STATUS and CALL; false failures on valid single taps under 2%; and no step may report
VERIFIED with empty evidence.
*Revert:* the class that misbehaves, never the taxonomy.

**E-C — Consequence consent, and asking instead of refusing.**
*Goal:* he approves what will happen, and ambiguity is asked, not refused.
*Build:* the confirmation payload becomes {app, recipient (human name and how it was resolved), content
verbatim, a reversibility line, target label and handle, and what should change next}. At the press, capture a
hash of (package, target, recipient, content); if it differs at execution, stop and ask again. When the top two
candidates are within a margin, ask the two-option question in Arabic, distinguishing part first.
*Pass:* 30 deliberately ambiguous or adversarial cases with zero approved-versus-executed mismatches; the
refusal and ask-again rate on lookalike names down by at least half; wrong-target executions still zero; and
the four-pair comprehension check from 5.5 at 4 of 4 in a supervised session.
*Revert:* the disambiguation margin. Never the consequence fields.

## Caveats on this document

Everything here summarises how these projects work, read from their public code and documentation. No code, no
paths and no licence text are reproduced, deliberately, so this can be handed to anyone. Numbers that appear
(parameter counts, memory sizes) are published or estimated figures, not measurements on his phone. Nothing in
this document was executed.

## خلاصة بالعربي

قرأنا المشاريع المفتوحة اللي بتتحكم في الموبايل، وفهمنا طريقتها، وكتبناها بكلامنا من غير ما ناخد كود حد.

أهم حاجة اتعلمناها: كل خطوة لازم تعدّي من مكان واحد، والمكان ده بيقول: محتاجة موافقته؟ لازم هو يعملها بنفسه؟
وصلت ولا لأ؟ وكل خطوة لازم يكون معاها شرط نتأكد بيه إنها حصلت، ولو مفيش شرط نرفضها.

وإحنا أقوى منهم في حاجتين مفيش حد فيهم بيعملها: بنفهم مصري، وبنرفض بدل ما نخمّن. وناقصنا حاجة واحدة بجد:
برنامج جديد أو شاشة مش بتوصف نفسها. ومفيش حد فيهم بيشتغل من غير نت وموديل كبير.

وبعد ما راجعنا الملف مع شات جي بي تي وجيميني، اتصلحت حاجتين: الشاشة اللي بيوافق عليها بقت تقوله هو هيبعت
إيه لمين وينفع يرجّعه ولا لأ، والتأكد بعد كل خطوة بقى على حسب نوع الحركة مش «الشاشة اتغيرت ولا لأ». وفيه
تلات تجارب مكتوبة بشرط نجاح لكل واحدة، أولها اختبارات على التليفون نفسه.
