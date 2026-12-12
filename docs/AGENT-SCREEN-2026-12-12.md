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
evidence:    list of {what happened, when, which run, what it changed}
versions:    app version and screen signature it was learned under
seen/used/ok/failed: counters
```

The payload never contains message text, contact names or anything personal beyond a handle; those live in the
private layer, and the boundary from the digest's rule 6 applies unchanged.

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
