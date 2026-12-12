# Open problems — 2026-12-12

Nothing here is fixed. Each row says what is wrong, what it costs, and what would settle it. A row leaves
this file only when a test holds the fix.

## The model file: three numbers in three places, and the real one

| where | what it says | true? |
| --- | --- | --- |
| `docs/MODEL-2026-12-12.md`, written against the first 14-class export | 14 classes, 596 KB | **out of date**: that was model16 before it was replaced |
| the model agent's pruning table | 16 classes at 98 KB reachable at no measurable cost | **a claim, not a measurement**: no 98 KB export exists in this tree and none was scored |
| what ships | `assets/model.bin`, **630,961 bytes**, **16 classes** | **this is the real answer**, checked with `IngobiaModel.load` and `LABELS.length` in `ModelPortTest` |

So: the shipped model is 16 classes and 630,961 bytes. The 596 KB figure belonged to the intermediate 16-class
export (617,971 bytes) that model_reg replaced. The 98 KB figure is a pruning result the model agent reported
but did not ship, and until an export of that size is built and scored on the pinned sets it stays a claim.
No document should cite 596 KB or 98 KB as the shipped size; `SIZE-2026-12-12.md` carries the real one.

## Corrected on 12 December

The phone is an Oppo A1k on Android 9 (API 28), ColorOS, 3 GB (CPH1923, ColorOS V6.0.1, build CPH1923EX_11_A.42, 15.4 GB free, security patch 5 May 2021) - not a Redmi 13 on MIUI. Every speed and thermal
claim written before today was reasoned against the faster phone and is optimistic: DEVICE-2026-12-12.md has the
device and the list of numbers that must be re-measured. The capture path is settled by the same fact: no
takeScreenshot on API 28, so a screenshot costs him a MediaProjection consent dialog, and the tree stays the only
capture path that costs him nothing.

## Waiting on a phone

| problem | cost | what settles it |
| --- | --- | --- |
| Nothing in this repo has run on his phone. Every claim is compile, JVM tests and a live download check. | The first real screen may break something no test can see. | One run on the device, or the device simulation harness another agent is building. |
| The landing check reads the screen once before the first tap of every walk. | Unknown milliseconds on a slow phone; it may stop a walk early if an app repaints nothing after a working tap. | A measured walk on the phone. |
| The ring now asks the phone's index for one number instead of reading every contact. | Faster and bounded, but how much faster depends on his contact count, which we do not have. | His contact count, or a measured ring. |
| The ColorOS battery screen has two rows in the table that disagree. Both are shown. | He may follow the wrong one first. | A photo of his settings screen. |
| The trained model's threshold (0.55) and budget (120 ms) are starting values. | Too high refuses too much; too low guesses. | His own log lines, which the app now writes for every utterance. |
| The corrector is off. Its "clearly better" rule is a word-count proxy, not a judgement of meaning. | If it is wrong it changes a sentence he meant. | His own corrected/kept log lines once it is on. |

## Known weaknesses in the code

| problem | cost | what settles it |
| --- | --- | --- |
| The sentence-vs-target overlap test is dumb on purpose and errs both ways. | It refuses a fair step when the words share nothing, and passes a wrong target when they share a common word. | Nothing cheap: it is a floor, not a check. |
| The label on the confirmation is read once, when the screen opens. | If the node is not drawn yet, the target is described by kind and the overlap test has nothing to compare. | A second read, or the harness. |
| The main path still falls back to the cloud when the rules fail and the model is off. | Point 3 of the elderly-user brief says nothing on the main path may depend on a network. | Deciding what the app does when it cannot understand and has no network, offline. |
| The elderly-user flow is not built: one control, big text, every stop offering the next thing. | This is the core of what he asked for, and only the stopping rule is in. | Screen work, next. |
| The own-app command surface (store, notes, expenses) is not built. | «ضيف مصروف ٢٠٠ بنزين» still has to walk a screen. | The other apps' intents, which are not in this repo. |
| `«قول لمحمود عبد الرحمن»` is fixed for the recipient resolver, but the parser still takes the first word after the verb. | A two-word name can still be cut before the resolver sees it. | A parser change with its own test. |
| S9 and S10 of the audit are closed in code but not held by a named test. | A drift would show up as a number moving, not as a failure. | Pinning the calibrate tie-break and the single scorer in a test. |
| The 32-bit build of the native libraries needs an NDK this machine does not have. | Older 32-bit phones cannot run the offline engine. | An NDK, or a decision not to support them. |
