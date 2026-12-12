# Screens, OCR, and a knowledge base that carries its own confidence

Dated 2026-12-12. Fifth document in the family, with AGENT-DIGEST, AGENT-METHODS, AGENT-RESEARCH and
MODEL-PRINCIPLES. It answers three requests that belong together: on-device Arabic OCR, understanding a screen by
meaning rather than by coordinate, and a phone-side knowledge base where every entry carries a number.

Written for whoever builds it. Licences were checked today on the repositories themselves; sizes are either
measured from the published files or marked as unverified. Nothing here was benchmarked on a phone, because
nothing here has run on a phone yet, and the file says so where it matters.

## Part 1 — On-device Arabic OCR: the real options

### The constraint that decides half of it

**ML Kit is out, and not by assumption.** Google's Text Recognition v2 documentation, read today, states that it
"recognizes text in Chinese, Devanagari, Japanese, Korean, and Latin scripts". Arabic is not among them, and the
supported-scripts list has no Arabic entry anywhere on that page. So the convenience option, the one that would
have cost nothing in APK size and nothing in integration work, does not exist for us. That is worth stating
plainly because it is the option everyone will suggest first.

### The candidates that pass the licence gate

| option | licence, checked today | Arabic model size | offline | what it costs us |
| --- | --- | --- | --- | --- |
| **Tesseract** (`tesseract-ocr/tesseract`) | **Apache-2.0**, read from the repository licence | `ara.traineddata`: **1.4 MB** (fast), **2.4 MB** (standard), **12.0 MB** (best) — sizes read from the published files today | Yes. No network, no service, runs on the phone | Old engine, and its accuracy on short UI strings is its weakest case. Needs a wrapper to use from Android |
| **tess-two** (`rmtheis/tess-two`) | **Apache-2.0** | uses the same traineddata | Yes | An old Android wrapper for Tesseract 3; simplest integration, weakest engine |
| **Tesseract4Android** (`adaptech-cz/Tesseract4Android`) | **Apache-2.0** | same traineddata | Yes | A maintained Android wrapper for Tesseract 4; the sane choice if we choose Tesseract |
| **PaddleOCR** (`PaddlePaddle/PaddleOCR`) | **Apache-2.0**, read from the repository licence | Arabic detection+recognition models: **not measured** (published through their model zoo; sizes must be read from the files before committing) | Yes, with the mobile models and their native runtime | Heaviest integration; needs Paddle's native libraries or a converted model, which is a build project, not a dependency |
| **RapidOCR** (`RapidAI/RapidOCR`) | **Apache-2.0**, read from the repository licence | inherits PaddleOCR models; **not measured** | Yes | A lighter packaging of PaddleOCR models for other runtimes; still needs a runtime on Android |
| **EasyOCR** (`JaidedAI/EasyOCR`) | **Apache-2.0** | PyTorch models, **tens of MB, not measured** | Only with a PyTorch mobile build | Wrong shape for a phone: PyTorch mobile plus detector plus recogniser is far past what 200 MB and a mid-range CPU will accept |
| **MMOCR** (`open-mmlab/mmocr`) | **Apache-2.0** | research stack | No practical Android path | Research toolkit, not a shipping dependency |

### What we can honestly say about accuracy and speed

Nothing measured. That is the finding, not a gap in the writing.

* **Accuracy on app screens is not what OCR benchmarks measure.** Published OCR numbers come from document and
  scene-text datasets. Our input is the worst case for every OCR engine: short strings, mixed Arabic and Latin,
  digits, thin fonts, low contrast, and text at 12-14 sp on a 720p screen. No published figure predicts that.
* **Speed on a mid-range CPU is unmeasured here.** Published claims are for desktop or server. The only number
  that counts is on his phone, and it does not exist yet.
* The honest next step is a small measurement, not a decision: **200 crops taken from his own screens** — 100
  Arabic labels and buttons, 50 mixed Arabic/Latin, 50 names and digits — run through Tesseract (fast and
  standard models) and, if the integration cost is accepted, RapidOCR. Score exact string match and character
  error rate, and record milliseconds per crop. That is one day of work and it settles the question.

**Recommendation.** Start with Tesseract through Tesseract4Android and the standard Arabic model at 2.4 MB. It is
the only option whose licence, size and offline behaviour are all verified today, and 2.4 MB is affordable
inside a 200 MB budget. Treat PaddleOCR/RapidOCR as the second candidate if Tesseract's accuracy on short labels
turns out to be unusable, and expect that to cost a native build. Do not plan on ML Kit for Arabic.

## Part 2 — Understanding a screen by meaning

### What the accessibility tree gives us for free

The package name; the window and class names; every node's text, content description, view id and bounds;
whether a node is clickable, focusable, scrollable, editable, checkable, checked, selected, enabled; the
hierarchy and therefore the container each node sits in; and window change events. For most mainstream apps this
is a complete description of the screen, and it is free: no model, no OCR, no pixels.

### What OCR adds, and what it does not

OCR adds text that is **drawn rather than declared**: labels inside images, canvas-drawn screens (some banking
and government apps, games, media players), and text where the developer forgot a content description. It gives
us the words but not the roles: OCR knows a rectangle contains «إرسال», not that the rectangle is a button.

### What stays unknowable

The intent of an unlabelled icon; whether a control is destructive when nothing on screen says so; hidden state;
server-driven content that changes without a version change; and the meaning of a control the app draws itself
with no accessible semantics. These are the cases where the assistant must ask or refuse, and no amount of OCR
changes that.

### The screen descriptor

From tree plus OCR, produce one structure per screen, with a confidence per field and the source of every
element:

* **identity:** package, app version, window title, and a *signature* built from the stable parts of the
  hierarchy (ids of the top-level containers and the roles present), not from the text, so that a chat with a
  different contact still has the same signature.
* **roles:** for every element, one of FIELD, BUTTON, NAVIGATION, TOGGLE, SCROLL_CONTAINER, LABEL, DESTRUCTIVE,
  or UNKNOWN. Roles come from class plus flags plus a small lexicon; a BUTTON whose label contains a destructive
  word in Arabic or English (امسح، احذف، إلغاء، دفع، اشتري، تأكيد، delete, remove, pay, buy) is promoted to
  DESTRUCTIVE and never treated as ordinary.
* **affordances:** what this screen allows, in plain terms — "you can type here", "you can pick one of these",
  "this goes back", "this sends". Derived from the roles present, not from the app's name.
* **evidence per element:** TREE, OCR, or BOTH, with the confidence that follows (BOTH is the only case that
  reaches high confidence for a label).
* **unknowns:** an explicit list of what could not be classified. The list is a feature: it is what the
  confirmation reads from when it says it is not sure.

### Why this makes an unseen app tractable

Because the agent stops asking "what is at 540,1980" and asks "is there a DESTRUCTIVE control here, and is there
a NAVIGATION control that goes back". Those two questions are answerable on a screen nobody has ever mapped,
using the tree alone. What is *not* answerable is which of two identical-looking controls is the one his sentence
means — and that is exactly where the app must ask, which is the correct behaviour rather than a failure.

### The success criterion, honestly

**An app he has never used, on a screen we have never seen, where the app can still say what the screen allows.**
That is reachable offline, and it is the strongest claim we can make: role and affordance recognition generalise
across apps because they come from Android's own semantics. What is not reachable is *acting* on such a screen
without asking, because choosing between plausible targets needs either a map or his word.

The closest achievable version, stated plainly: on a new screen the assistant can describe what it sees, name
the controls it recognises, and propose one action for his confirmation, with an explicit "I have not seen this
screen before" in the sentence. It cannot silently complete a task on an unmapped screen, and it should not try.

## Part 3 — The knowledge base, where everything carries a number

### The entry shape

One shape for all six kinds of thing, because six shapes means six lifecycles and six bugs:

```
kind:        app | screen | goal | step | control | name
key:         what it is (package; package+signature; package+goal; step ordinal; element fingerprint; contact handle)
payload:     the facts we hold (labels, roles, ids, versions, action, expected postcondition)
confidence:  0.00-1.00
state:       note | candidate | knowledge | stale | conflict
versions:    app version and screen signature it was learned under
seen/used/ok/failed: counters
evidence:    one or more records, and an entry with none cannot exist. Each record is:
             source       vendor page | his recording | a run on the phone | model (never alone)
             observed_at  ISO date the evidence was seen, not the date the entry was written
             app_version  the version the evidence came from
             signature    the screen signature it was seen under
             what         one line: what was observed
             result       what happened when it was used, or "observed only"
             run_id       the log line id, when it came from a run
references:  the ids of the decisions that used or considered this entry, appended by the agent
```

The payload never contains message text, contact names or anything personal beyond a handle; those live in the
private layer, and the boundary from the digest's rule 6 applies unchanged.

### Evidence, or the entry does not exist

He asked for knowledge bound to its evidence, and the shape above is how it is enforced rather than promised:

1. **An entry with an empty evidence list cannot be created.** The writer refuses it and says which field is missing.
   There is no path in the code that produces an entry from an observation without writing the observation down.
2. **A model's answer is never evidence on its own.** `source: model` may exist as a record only inside a NOTE whose
   confidence is below 0.40, and a NOTE can be offered as a question and never acted on. That is the whole difference
   between the terminology dictionary's verified rows and its unverified ones, expressed as a schema.
3. **Every decision records the evidence it used, by id, in the same log line.** The line has the shape
   `decision=<id> used=<entry ids> considered=<entry ids> rejected=<entry ids with reason code> outcome=<act|ask|refuse>`.
   A decision that cannot name its evidence is refused at build time, not excused at run time: the log writer throws
   when the used list is empty and the outcome is `act`.
4. **`observed_at` is the date the evidence was seen, not the date the entry was written.** Copying an entry forward
   does not refresh its evidence, which is the quiet way a stale fact starts looking new.

### Retirement, and where it is recorded

Knowledge that is not used, or whose evidence has gone stale, is removed rather than left to rot in the base. Three
retirement triggers, each detectable by arithmetic rather than judgement:

| trigger | detected by | what happens |
| --- | --- | --- |
| unreferenced | no `references` appended in 90 days, and state below KNOWLEDGE | deleted, with a tombstone line so it is not re-learned from scratch |
| evidence expired by version | `versions.app_version` behind the installed version | confidence −0.30 and state STALE, then retired after 30 more days without a confirming run |
| evidence expired by signature | `versions.signature` no longer matches the screen | confidence −0.50 and state STALE, then retired after 30 days without a confirming run |
| contradicted | a decision recorded it in `rejected` with a contradiction code three times | split into two CONFLICT entries at half confidence, or retired if the split cannot be made |

Retirement is recorded in two places and nowhere else: a `tombstones.jsonl` line with the key, the reason, and the date,
and the run log line that caused it. A tombstone is not a cache: it carries no payload, so a retired route cannot be
silently resurrected with its old confidence.

### The connection record, which is the difference between connecting and recalling

Given a problem, the pipeline must show its work in one line per entry, not in prose:

```
problem:  «ابعت الصورة دي لسمر»
used:     control:com.whatsapp/attach  (knowledge, 0.95, 4 confirmations)
          name:samer                   (knowledge, 0.85, 2 confirmations)
          screen:com.whatsapp/gallery  (candidate, 0.55, unproven label)
rejected: control:com.whatsapp/camera  (wrong object: his sentence said the photo in the gallery)
          step:com.whatsapp/status      (wrong audience: a status is not a message to one person)
          term:ارفع                      (ambiguous across three apps, unverified)
```

A rejection line without a reason code is not a rejection, it is a shrug. The reason codes are a closed set:
`wrong_object`, `wrong_target`, `wrong_audience`, `destructive`, `unverified_label`, `stale`, `conflict`,
`not_licensed_by_sentence`.

This is the part that answers his principle directly. A system that recalls does not have rejected candidates, because
it never enumerated any. A system that connects can show what it considered and why it did not use it, and the
rejection is the proof that the choice was a choice.

### The audit that runs

"No dead knowledge" is a test, not an intention. One check, at build time and in the suite, never shipped to the phone:

```
for every entry in the base:
    if the evidence list is empty                     -> delete, count it, fail the build
    if any evidence record lacks source/date/version/signature/what -> fail the build
    if source == model and state is not NOTE          -> fail the build
    if a decision in the log has outcome=act and an empty used list -> fail the build
    if a decision names an entry id that does not exist -> fail the build
    if an entry is unreferenced past its trigger       -> retire it, count it, do not fail
```

`tools/kb_audit.py` in the repo implements exactly that over the JSONL base and the JSONL decision log, and exits
non-zero on the first three conditions. It runs on the JVM test box, so it costs the app nothing: not a byte in the APK,
which is the other half of what he asked for.

It has been run, not just written. Against a fixture with five planted faults it reported all five and exited 1: an
entry with no evidence, a model-sourced entry sitting at KNOWLEDGE, a decision that acted with an empty evidence list,
a decision naming an entry that does not exist, and a rejection with no reason code. Against a clean base it exited 0.
Against an entry that was considered and never used it retired it, and with `--fix` it removed the entry and wrote a
tombstone with the reason and the date. One rule came out of that test and is now in the code: only a decision that
**used** an entry keeps it alive. Being considered or rejected is not use, because an entry that is always considered
and never used is dead knowledge that still costs bytes.

### The lifecycle, with the exact numbers

Starting point: **0.20** on first observation. That is a note, not knowledge.

| event | change | cap/floor |
| --- | --- | --- |
| confirmed success (he pressed, the typed postcondition was verified) | **+0.25** | 1.00 |
| failure (postcondition failed, or he cancelled at the confirmation, or he corrected the sentence) | **−0.40** | 0.05 |
| app version changed | **−0.30**, and the entry is marked with the new version | 0.05 |
| screen signature changed | **−0.50** | 0.05 |
| contradiction (the same key now points at a different target) | **split**: two entries, each at half the parent's confidence, both marked CONFLICT | — |
| no use for 30 days | **−0.02 per week** | 0.05 |

The numbers are chosen so that the states fall out of ordinary use rather than out of a rule nobody remembers:
three clean successes take 0.20 to 0.95; one failure takes 0.95 to 0.55; one app update takes a 0.95 route to
0.65 and a second one to 0.35.

| state | confidence | what the agent may do |
| --- | --- | --- |
| **NOTE** | below 0.40 | Nothing. It may be offered as a question ("I think this is how it works — shall I try?"), and it is logged |
| **CANDIDATE** | 0.40 to 0.69 | Read-only and navigation steps, and only with a confirmation that says it is unproven. Never an external-irreversible action |
| **KNOWLEDGE** | 0.70 and above | Navigation without extra wording; external-irreversible actions still require the consequence confirmation from rule 2 of the digest |
| **STALE** | any value, with a version or signature mismatch | Nothing until re-verified. The app says one sentence about it and asks |
| **CONFLICT** | two entries | The agent asks which one. It never picks, and it never merges them silently |

### What he sees

Nothing until it matters. No percentages, no dashboards, no "confidence: 62%". When an entry that is about to be
used is STALE or in CONFLICT, the app says one short sentence in his words and asks, for example: «الواتساب اتحدّث
وبقى الطريق مختلف. أجرّبه تاني ولا تفتحه إنت؟» — and then it waits. When everything is KNOWLEDGE, he sees exactly
what he sees today: the confirmation, then the action.

### Storage, size, and compaction

One entry is roughly 300-600 bytes. Ordinary use — say twenty commands a day, mostly repeats — produces about
three new entries a day in the first weeks and then mostly updates. A year of ordinary use lands somewhere
between 4,000 and 8,000 entries: **2 to 4 MB**. Compaction, on a schedule and at app start:

* merge entries whose signature and payload are identical;
* drop entries that have not been used in six months and sit below CANDIDATE, keeping a tombstone so they are not
  re-learned from scratch;
* keep a hard cap of 20 MB, evicting the oldest low-confidence entries first;
* the whole base is inspectable and deletable from the log page, and export is a button he presses, nothing else.

### The honest limit

This base can never know, offline: whether a phone number still reaches the person; whether an app's server-side
content changed without a version change; what an unlabelled icon does; whether an external effect really
happened when the app reports nothing; and what he meant. In each of those five, the correct behaviour is to ask
or to say "unverified", never to assert.

## Part 4 — Worked example: «افتح واتساب وشات سمر», first time, second time, tenth time, and the day WhatsApp updates

**First time.** He says it. Understanding 0.9 (grammar match, both verbs known); the app resolves WhatsApp from
the installed list with one candidate, 0.98; the recipient "سمر" has one contact match, 0.9; the plan is two
steps: open WhatsApp, then find and tap the chat. Step 1 lands (foreground package = WhatsApp), verified by
package. Step 2 has no stored target, so the assistant builds the screen descriptor, finds the search control by
role and label, and proposes: «هفتح واتساب وأدور على سمر وأفتح الشات — أكمّل؟» He presses. It searches, taps the
result, and the postcondition is verified (the chat header contains «سمر»).

What is stored: one `app` entry for WhatsApp (0.20 → 0.45 after this run: first observation plus one confirmed
success, so NOTE to CANDIDATE); one `screen` entry for the chat list signature (0.45); one `step` entry for "open
the chat named X" holding the search control's role and label, the expected postcondition (header contains the
name), and the app version it was learned under (0.45); one `name` entry for سمر with the handle only (0.45).
All four are CANDIDATE. The app says what it did and asks about the next thing, and stops there.

**Second time.** Same sentence. The step entry is now usable: CANDIDATE means navigation with a confirmation that
says it is unproven. He presses, it lands, and the four entries go to 0.70 — KNOWLEDGE. From here the navigation
steps stop needing the "unproven" wording, though the confirmation still names the target.

**Tenth time.** All entries sit at 1.00 or near it, the step has 10 successes and 0 failures, and the walk is
fast because nothing is being discovered. One failure would take the step to 0.60 and it would be offered as a
question again until two more successes. At ten clean runs the honest statement about reliability is still
modest: with 10 successes and no failures the 95% upper bound on the failure rate is about 26% (the rule of
three, Hanley & Lippman-Hand, 1983, "If nothing goes wrong, is everything all right?", JAMA). Twenty clean runs
bring it to about 14%. This is why the confirmation does not disappear at KNOWLEDGE.

**The day WhatsApp updates.** Version change: every WhatsApp entry drops 0.30 and is marked with the new version.
The step falls from 1.00 to 0.70 and stays KNOWLEDGE, but the next use re-verifies the postcondition before
continuing. If the search control moved, the signature check fails, the entry drops another 0.50 to 0.20, goes
STALE, and he hears one sentence: «الواتساب اتحدّث، خلّيني أشوف الطريق من الأول» — then the assistant re-learns
the step and asks before acting. Nothing was silently reset, and nothing was silently trusted.

## Part 5 — What this costs, and what it does not buy

* **Costs:** an OCR dependency of 2.4 MB plus a wrapper (or a native build for PaddleOCR), a screen descriptor
  layer over the tree we already read, and a knowledge base of a few megabytes. No model, no network, no new
  permission.
* **Buys:** a screen the assistant can describe before it has ever mapped it, roles instead of coordinates, and a
  memory that degrades visibly instead of failing silently.
* **Does not buy:** silent action on an unseen screen, the meaning of an unlabelled icon, or a phone number that
  still works. Those stay questions.

## Part 6 — A brand-new app, end to end, with no prior knowledge

The design does not depend on a catalogue. The installed app list is the catalogue, read at run time; everything
else is earned by running. This is the whole path for an app nobody has ever seen, in order.

1. **Resolve the app.** The sentence names it, or describes it; resolution is against the installed list, never
   against a fixed set of names. If two installed apps match, ask which. If none matches, say it is not on the
   phone — that is a fact we hold, not a guess.
2. **Get there.** Launch by package when we have it. When we do not, the launcher's own app drawer and its
   search field are the universal path, because every Android phone has one and it is itself an app we can read.
3. **Describe the unseen screen.** From the tree, and OCR only where the tree is silent: the package, the roles
   present, the affordances ("you can type here", "this goes back", "this one sends"), and an explicit list of
   what could not be classified. It says, in one short sentence, that it has not seen this screen before.
4. **Propose exactly one action.** Chosen by role first (is this a control that navigates, a field, a
   destructive control) and then by label overlap with his sentence. If two candidates are equally plausible, it
   does not pick: it asks the one question that separates them.
5. **Act only on his press**, then verify the typed postcondition. If nothing checkable is available, it says
   "unverified" and stops. It does not continue to a second step on an unseen screen.
6. **Store a note, not knowledge.** Package, screen signature, the roles and labels it used, the postcondition
   that was met, and the app version. Confidence 0.20, state NOTE. The second successful run takes it to 0.45
   (candidate), the third to 0.70 (knowledge). Any failure takes 0.40 off.

What it can do on an unseen screen, stated as the claim we can defend: **describe the screen, name the controls
it recognises, and propose one action for his confirmation, with the fact that the screen is new said out loud.**

What it cannot do, stated just as plainly: complete a multi-step task silently; know what an unlabelled icon
does; choose between two identical-looking controls; or tell him the app's purpose. Those are questions, not
failures.

The cost of this path is zero new machinery: the explorer, the gate, the typed postconditions and the note/plan/
route separation already carry it. The cost in experience is real and worth saying: the first run in a new app is
slow and asks a lot, and it gets fast only after two or three confirmed runs.

## Part 7 — The OCR measurement, with the pass mark fixed in advance

A threshold chosen after seeing the result is not a threshold. So the numbers below are fixed now, before any
crop exists, and the run either clears them or it does not.

### What is measured, and on what

* **The sample:** 200 crops taken from his own recordings — 100 Arabic labels and buttons, 50 mixed Arabic and
  Latin, 50 names and digits. Whoever crops also types the ground truth by hand; that typing is the only source
  of truth in the measurement and it is done blind to the engine's output.
* **The engines:** Tesseract with the standard Arabic model (2.4 MB) as the candidate, the fast model (1.4 MB) as
  a latency comparison, and PaddleOCR or RapidOCR only if either can be built for this machine — if it cannot be
  built, that is recorded as not measured rather than assumed.
* **The metrics:** exact string match after normalisation (strip tatweel and diacritics, unify the alef forms,
  collapse whitespace — and report the raw match beside the normalised one), character error rate by edit
  distance, and milliseconds per crop.
* **The unit that matters for the budget:** per crop for scoring, **per screen** for the budget, because a screen
  is what the app actually pays for.

### The pass marks, fixed now

| verdict | condition | what it licenses |
| --- | --- | --- |
| **Usable** | normalised exact match **≥ 85%** and **CER ≤ 5%** on the Arabic labels, with the lower bound of the 95% interval at or above **80%** | the label may be shown in the confirmation and used as a match key |
| **Marginal** | exact match **70-85%** or CER **5-15%** | the label may be used only as a hint; the confirmation must say it was read from the picture, and the match may not depend on it |
| **Useless** | exact match **< 70%** or CER **> 15%** | do not ship it: a wrong label makes the overlap test refuse correct steps and shows him a wrong name |
| **Latency** | **≤ 800 ms per screen** at p95 on his phone, and ≤ 120 ms per crop | OCR is out regardless of accuracy if it breaks the per-screen budget, because the two seconds belong to the whole request |

The interval bound is not pedantry: with 100 crops, a measured 85% has a 95% interval of roughly 78-92%, so the
sample must produce about 88 hits to clear the bar. That is the difference between a result and a hope.

Why 85% and 5%: the label is used for two things, naming the target to him and checking the overlap with his
sentence. At 85% exact, roughly one label in seven is wrong, and a wrong label mostly produces a refusal (cheap)
or a confirmation with the wrong name on it (bad, but visible). Below that, refusals on correct steps become the
normal experience, which is the one thing an elderly user will not tolerate. CER is the diagnostic rather than the
gate because Arabic is morphology-dense: one wrong character in a six-letter word can change the word entirely,
so exact match is the honest gate.

### The scoring script

Run on the machine that builds the APK, with the crops and the Arabic traineddata installed. Standard library
plus the tesseract command line; no Python packages.

```python
# crops.tsv: one row per crop -> <path>\t<ground truth>
import subprocess, time, sys, unicodedata

def norm(s):
    s = unicodedata.normalize('NFKC', s)
    for a in '\u0623\u0625\u0622\u0671': s = s.replace(a, '\u0627')
    s = s.replace('\u0640', '').replace('\u064B\u064C\u064D\u064E\u064F\u0650\u0651\u0652', '')
    return ' '.join(s.split())

def cer(a, b):
    if not a: return 1.0 if b else 0.0
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        cur = [i]
        for j, cb in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j-1] + 1, prev[j-1] + (ca != cb)))
        prev = cur
    return prev[-1] / max(len(a), len(b))

exact = cer_sum = 0; times = []; n = 0
for line in open('crops.tsv', encoding='utf-8'):
    path, truth = line.rstrip('\n').split('\t', 1)
    t0 = time.time()
    out = subprocess.run(['tesseract', path, 'stdout', '-l', 'ara', '--psm', '7'],
                         capture_output=True, text=True).stdout
    times.append((time.time() - t0) * 1000)
    got, want = norm(out), norm(truth)
    exact += (got == want); cer_sum += cer(got, want); n += 1

times.sort()
print(f'n={n} exact={exact/n:.1%} cer={cer_sum/n:.1%} '
      f'p50={times[len(times)//2]:.0f}ms p95={times[int(len(times)*0.95)]:.0f}ms')
```

### If neither engine passes

Then the honest answer is the one already built: **read the tree only, and ask him when a screen is
picture-only.** Concretely, on a screen with no accessible text the app says it cannot read that screen, offers to
open the app so he can do it himself, and — where he wants — takes one demonstrated run and turns it into a route
through the explorer. What that costs: nothing in APK size, no OCR dependency, no new failure mode; and on canvas
screens the experience is a refusal instead of an action. That is a worse experience and a better product than a
label that is wrong one time in five.

Today's status of the measurement: **not run.** Tesseract 4.1.1 is present on the machine class I used, but with
English data only, and no crops exist until his recordings arrive. Nothing here is a result yet; the protocol and
the pass marks are the deliverable.

### What Google's own engines are, what two model services said, and what the documentation confirms

He asked the question the right way round: before paying for our own engine, find out whether Google already ships an
Arabic text reader on the phone and whether an app like ours can call it. Two model services were asked the same
question with the constraints stated up front (Android 9, no network at run time, Arabic UI labels, no paid service,
sideloaded, avoid Play Services). Every claim either of them made was then checked against the vendor's own page. The
verdict column says which claims survived.

**What ChatGPT said** (asked 12 December 2026, conversation `chatgpt.com/c/6b1d09a9-8518-83e9-a263-cf88429d1d8d`):

- ML Kit Text Recognition v2 supports Latin, Chinese, Devanagari, Japanese and Korean scripts. Arabic is not among
  them, and there is no Arabic recognizer to select. Passing an Arabic locale to the Latin recognizer does not add it.
- ML Kit can run offline with a bundled model and needs no Play Services that way; the unbundled variant downloads
  through Play Services. Bundled costs about 4 MB per script per architecture, unbundled about 260 KB.
- Google Lens is a user-facing feature. There is no documented public OCR interface an app can hand a screenshot to.
- "Select text" in the recents screen is a system feature whose behaviour depends on the device. No public API returns
  its results.
- Gemini Nano runs on-device through AICore, needs a supported device and a recent Android, and Google's own guidance
  puts text recognition before it rather than inside it. Arabic image-text accuracy is not documented.
- On the fallback: accessibility tree first, ask him when a screen is picture-only, and treat our own OCR engine as an
  optional module rather than a first-release component, because it adds native binaries, model management and another
  source of wrong answers.
- Two points we had not written down ourselves: `AccessibilityService.takeScreenshot` is API 30, so on Android 9 the
  only capture route is MediaProjection with its consent dialog; and Arabic right-to-left ordering and punctuation in
  OCR output need validating before the text is used.

**What Gemini said:** nothing yet. The account's free tier was at its limit when the question was sent ("limit reached,
resets at 15:09"), so the question is queued for after the reset and this section will carry Gemini's answer and its
verification when it arrives. Nothing from Gemini is in the table below.

**What the vendor documentation actually says** (all pages fetched 12 December 2026):

| Claim | Checked against | Verdict |
| --- | --- | --- |
| ML Kit text recognition covers five scripts and not Arabic | Google, ML Kit Text Recognition v2 overview, `developers.google.com/ml-kit/vision/text-recognition/v2` | Confirmed. The page names Chinese, Devanagari, Japanese, Korean and Latin, and Arabic appears nowhere in it. This one fact closes the ML Kit route for us. |
| Bundled model works offline, unbundled needs Play Services, ~4 MB against ~260 KB, minimum API 23 | same site, the Android guide page `.../v2/android` | Confirmed, with a wrinkle: the same page says "API level 21 or higher" in its opening line and "API level 23 or above" in the installation section. Both sit below Android 9, so the contradiction costs nothing here, but it is the vendor disagreeing with itself on one page. |
| Google Lens has no public OCR API for apps | Google developer documentation, searched | No such interface found. A negative cannot be proved by searching; the honest form is "not documented", which is enough for a design that must not depend on it. |
| Recents "select text" is a device feature with no public API | Android documentation and press coverage of the feature | Confirmed as a user-facing feature (Pixel, from Android 11; a US-English-only first-generation Pixel version existed on Android 9) and no public API for its results was found. |
| Gemini Nano needs Android 14 and a supported device, and Arabic OCR is not documented | `developer.android.com/ai/gemini-nano` and `developers.google.com/ml-kit/genai` | Device lists confirmed, naming Pixel 9, 10 and 11 families plus OEM partners, and nothing from the Android 9 era. Availability depends on RAM, OS version and AICore update state. The GenAI page also states a per-app inference quota and that background use can be blocked, which matters for a voice agent answering while the screen is elsewhere. Arabic image-text recognition is nowhere promised. |
| Google recommends text recognition before passing a document to Nano | the two pages above | Confirmed in substance: text extraction is presented as the step before the model. |
| `AccessibilityService.takeScreenshot` is API 30, not 28 | the API 30 difference report for `AccessibilityService` | Confirmed: it appears in the API 30 added-methods list. On Android 9 the only capture route is MediaProjection, which shows a consent dialog. |

**What this changes in the design.** Nothing about the default path, and three things at the edges.

1. The tree stays the default, and for a stronger reason than before: no Google engine gives an app offline Arabic
   text off a screen, so the tree is not the cheap option, it is the only offline option that carries no model at all.
2. OCR stays our own engine and stays a fallback, because the capture step costs a consent dialog on Android 9 and
   nothing on Android 11 and later. The device this is built for is an Oppo A1k, CPH1923, Android 9 (API 28), 3 GB
   of RAM, read off his own About screen on 12 December, so the consent dialog is the path we actually get and not a
   hypothetical. Correction to an earlier draft of this paragraph: it named a Redmi 13, which is a different phone
   and the wrong baseline. Every speed and size claim in this document is measured against the A1k.
3. None of this is permission to add an engine. The pass marks above were fixed before any crop existed and they
   still decide; a vendor page saying "offline" is not a measurement of Arabic accuracy on small labels.

## Part 8 — Dynamic routes: a route built at the moment, from what the screen allows

The goal he named: not a stored script, but a route assembled at the moment of the request from what the screen
offers, with the stored ones reserved for what is proven and repeated. This part designs that, and then argues
about when it should run.

### 8.1 The loop, one step at a time, with what each turn costs

| turn | what happens | what it needs | machine time |
| --- | --- | --- | --- |
| **read** | the tree of the front window, plus OCR only where the tree is silent | nothing but the accessibility API; OCR if that engine passed its measurement | 10-40 ms; +300-800 ms when OCR is needed |
| **describe** | the screen descriptor: package, signature, roles, affordances, unknowns | rules only — no model | under 5 ms |
| **choose one action** | score the candidates by role, then by label overlap with his sentence | rules; the 98 KB classifier only once per request, to understand the sentence, never per step | under 10 ms per step |
| **show it** | the confirmation: consequence, target label, what should change next | his attention | seconds — the real cost |
| **act** | one accessibility action, on the node that is in front | the gate and the package check | 50-200 ms including the app's own response |
| **verify by type** | the typed postcondition for that action class | one more tree read | 20-50 ms |
| **decide the next step** | from the new screen, not from the old plan | rules | under 5 ms |

**The number that matters: a dynamic step costs about 100-300 ms of machine time and one press of his.** One model
call per request, not per step. If a step ever needs a model call to decide, the design has failed at that step:
on a phone-sized model a mid-route call costs more than the step is worth, and it puts the decision somewhere
nobody can inspect afterwards.

### 8.2 The boundary between generated and stored

**A generated sequence becomes a stored route only when all four hold:**

1. one complete run in which every step's expectation was met;
2. the same shape repeated — same package, same screen signature, same sequence of roles and labels — on at least
   two separate occasions;
3. every step carries a checkable postcondition (a step that cannot be checked keeps the whole route out of the
   store, which is rule 3 of the digest applied to generation);
4. no step was resolved by a question he answered. If he chose between two candidates, that choice is a parameter
   of the route, not a fixed step, or the route encodes his answer rather than his task.

**A stored route gives way to generation when any of these hold:** the signature no longer matches; the app
version changed and the first step failed; the store has no entry for the screen we are actually on; or two
consecutive failures on the same route. And never silently: the route goes STALE, the app says one sentence, and
only then does the loop generate.

### 8.3 Where it stops, structurally

A dynamic route is the most likely thing in this design to run away, so the stop cannot be a judgement the loop
makes about itself. Three mechanisms, all structural:

1. **`ask_end` is fixed when the sentence is understood, before any step is generated.** A step past it cannot be
   generated at all — not generated-then-hidden, not generated and refused. The generator is not allowed to
   produce it.
2. **A hard budget:** at most eight steps, one question per request, and one confirmation per irreversible
   action. When the budget is spent the loop stops and asks, whatever state it is in.
3. **The licensing rule:** every proposed step must quote the words in his sentence that license it. A step with
   no licensing words cannot be proposed, even if it is the obvious next step on that screen. This is what stops
   "while I am here I may as well…".

### 8.4 What can go wrong here that a fixed route cannot, and the guard for each

| failure | how it shows up | the guard |
| --- | --- | --- |
| **Plausible at every step, wrong overall** | each action is reasonable and the task is never reached | the goal check after each step (did the postcondition move toward the goal?), the step cap, and the licensing rule |
| **A loop between two screens** | the same two signatures alternate | a visited-signature set; on a repeat, stop and say so |
| **A screen that keeps changing** | a loading state, an animation, a list still filling | two identical reads a short interval apart before acting; if it never settles, stop |
| **A goal that was never achievable** | the app has no such function; the candidate set is empty | say "this app cannot do that" — an empty candidate set is an answer, not an invitation to improvise |
| **Compounding error** | step two is built on a wrong step one | stop at the first unverified step; never continue on an assumption |
| **His patience** | too many presses, too many questions | one question per request, and navigation confirmations batched into the plan confirmation rather than one per tap |
| **Scope creep through politeness** | it offers helpful extras | `ask_end` plus the licensing rule; the next step is always a question, never an action |

### 8.5 The honest comparison, and the recommendation

**What dynamic generation buys:** any app on the phone, on day one, with no mapping and no catalogue. That is not a
small thing — it is the difference between an assistant that works on the four apps we prepared and one that
works on the phone he actually has.

**What it costs:** it is slower (more reads, more presses), it has more chances to be wrong (every step is a fresh
judgement on a screen we have not verified before), it spends his patience rather than our preparation time, and
it cannot be regression-tested the same way, because the path varies between runs. A fixed route is one press;
a generated walk is four or five.

**The recommendation, plainly: stored routes are the default; dynamic generation is the fallback that runs when
no route exists, and its main job is to produce the first route.** Dynamic to learn, stored to act. For this
user specifically, predictability is worth more than coverage: a four-confirmation walk through an app he does not
know is a worse experience than a single refusal that offers to learn the app once, with him watching.

The one exception worth stating: **read-only questions can be dynamic freely.** "What can I do on this screen?"
acts on nothing, costs one read and one sentence, and is exactly where generation is better than any store.

## Caveats

Licences were read today from each repository; ML Kit's script list was read today from Google's documentation.
Tesseract model sizes were read from the published files; PaddleOCR, RapidOCR and EasyOCR model sizes are marked
unmeasured and must be read before any decision. No accuracy or speed figure in this document is measured on a
phone. The confidence numbers in Part 3 are a design choice with a rationale, not a calibrated result; they
become calibrated only when the device produces outcome data.

## خلاصة بالعربي

١- قراءة الكلام من الشاشة (OCR) من غير نت: جوجل نفسها ما بتقرأش عربي في أداتها الجاهزة، ده اتأكدنا منه من صفحتهم
النهارده. فأفضل خيار عندنا Tesseract، رخصته تسمح بالتجاري، وحجم العربي فيه ٢.٤ ميجا. بس دقته في الكلام القصير
على الشاشة مش معروفة، ولازم نقيسها على ٢٠٠ صورة من شاشته قبل ما نقرر.

٢- فهم الشاشة: الشجرة اللي أندرويد بيديها مجانًا بتقول لنا العنصر ده زرار ولا خانة كتابة ولا رجوع. واللي بيقرأ
الصور بيضيف الكلام اللي مرسوم جوه الصور بس مش معناه. فالوكيل يختار بالمعنى (فيه زرار خطير؟ فيه رجوع؟) مش بالمكان،
واللي ما ينفعش يتعرف عليه يتسأل عنه.

٣- قاعدة المعرفة على التليفون: كل حاجة ليها رقم. أول مرة بتتخزن «ملاحظة» ومش بتعمل حاجة. كل نجاح بيزوّد، وكل
فشل أو تحديث للبرنامج بيقلّل. لو حصل تناقض بتتقسم لاتنين ويسألك، ما بيمسحش حاجة في السر. الحجم في سنة استخدام
عادي ٢ لـ ٤ ميجا، وكل حاجة تتشال بزرار منه.
