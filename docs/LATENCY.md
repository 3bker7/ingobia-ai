# Where the time actually goes

Measured 12 December 2026. The point of this file is to stop guessing: the decision is not the slow part, and
neither is the model. Everything that makes a simple command feel slow is a fixed wait or a file read.

## What was measured, and where

`test/Latency.java`, run on the build machine (x86 desktop JVM, warm, 360 sentences: 12 simple commands × 30
rounds). **Not his phone.** The numbers below are the decision stage only, and they are quoted with that caveat
everywhere they appear.

| stage | p50 | p95 | note |
| --- | --- | --- | --- |
| model load | 8 ms | — | once per process, from `assets/model.bin` (604 KB) |
| the model's guess | **36 µs** | 800 µs | the whole 16-class classifier, per sentence |
| the ethics pass | 124 µs | 1.9 ms | first-call JIT inflates the p95; steady state is microseconds |
| the decision (guess + gate) | **36 µs** | 1.2 ms | what turns a guess into act / ask / refuse |

Two conclusions follow, and the second one matters more than the first:

1. The model is not the cost. At 36 µs per sentence it could run fifty times per command and still be
   invisible. Any change that shortens the model's work is not worth a line of code.
2. The confidence floor must not move for speed. It buys microseconds and costs correctness, and the number in
   `Understanding.THRESHOLD` (0.70, 0 wrong of 143 acted on) is the one that must survive.

## The gathering stage

| what | cost here | when it happens |
| --- | --- | --- |
| the corrector: 16,215 words + 15,181 bigrams (216,097 and 311,795 bytes) | **189 ms** | lazily, at the first misheard word, on the thread that asks for it |

**Correction, 12 December 2026:** this line used to say 216,097 words and 311,795 bigrams. Those are the byte sizes of the two files, not their contents. The shipped lexicon is 16,215 words and 15,181 bigrams (`wc -l assets/lexicon-words.tsv assets/bigrams.tsv`). The load times below were measured on the real files, so they stand; only the counts were wrong.
| the app index (`AppIndex.warm`) | disk read | was on the drawing thread at launch; moved off it today |
| the dictionary (`Dicts.get`) | large file parse | was on the drawing thread at launch; moved off it today |

189 ms on a desktop is the shape of a second or more on a Helios P22, and it lands at the worst moment: the one
time the recogniser was unsure. That is a candidate for the "thinking" he sees, and it is not thinking at all.

## The causes of the loop, from the code

Each of these is a fact with a line, not a suspicion.

1. **Fixed sleeps between steps, regardless of readiness.** `WhatsAppStatusService` re-arms its own tick with
   `postDelayed(tick, …)` at lines 482 (800 ms), 517 (500 ms), 527 (700 ms), 534 (900 ms), 552 (500 ms), 582
   (600 ms), 612 (600 ms), 621 (500 ms). A status flow is five to seven ticks, so it spends **3 to 5 seconds
   asleep** even when the screen was ready after the first 100 ms. This is the single largest cause of a simple
   command taking seconds, and shortening it costs nothing in correctness: the readiness check is already in the
   loop, it just is not used to pace the loop.
2. **300 ms added after every action.** `ListeningService.scheduleRetry(300)` at lines 180, 293, 315, 353, 363,
   384, 441, 454, 509, 527, 539, 556. One command with three actions adds nearly a second of pure waiting.
3. **The corrector's 189 ms (desktop) load**, at the first misheard word, on the caller's thread
   (`ListeningService.corrector()`).
4. **The same fact read twice per send.** `identity(root)` runs before typing and again before the press. That
   one is deliberate and stays: it is the check that stops a message going to the wrong chat. It is named here so
   nobody removes it for speed.
5. **The confirmation screens wait on a timer, not on him.** 20 s for the status, 45 s for a route, 15 s for a
   call. Not latency, but it is the "fear" he describes: a screen sitting there with a clock on it.

## What narrowing the decision would save

Today the decision path assembles everything before it decides: the dictionary, the index, the corrector, the
contact ring, the route map. Measured cost of the pieces we can time here: 189 ms for the corrector alone, and
two file parses at launch for the other two.

The narrowing is worth doing because it removes work, not because it makes the classifier faster (the classifier
is already 36 µs). Intent first, then retrieve only the slice that intent needs:

| intent | what the decision actually needs | what it must not touch |
| --- | --- | --- |
| CALL | the contact ring for that name, the number, the call permission | the route map, the status composer, the dictionary |
| OPEN | the app index for that name | contacts, routes, the corrector |
| STATUS | the WhatsApp package, the status composer's route, the accessibility state | contacts, the call permission |
| SEND | the contact ring, the chat identity check, the send route | the app index, the status composer |
| CLOCK / REMINDER | nothing but the time parser | everything else |

That table is the design. It is not implemented yet, and this file says so rather than implying otherwise.

## What is still unmeasured, and cannot be measured here

- **Recognition**: end of speech to text, which needs the phone's recogniser or the offline pack on real audio.
- **The screen read**: `getRootInActiveWindow` plus the walk, which on his A1k with a full accessibility
  tree is the other candidate for a second of silence.
- **Execution and verification**: the taps and the postcondition check, which need a real phone.

The app already records all three on his phone (`Timing`, `Trail`, `Resp`), so the first run he does produces
the numbers this file cannot.

## Widening, measured 12 December 2026 (step 4)

Retrieval is intent-first now: the intent picks a slice, and the slice grows one ring at a time only when the
confidence came back below the floor (`Retrieve`). The floor is passed in as an argument, so widening cannot
move it. The structure, as the code reports it:

| intent | ring 0 | ring 2 (last) |
|---|---|---|
| CALL | contacts | contacts + habits + app_index |
| OPEN | apps | apps + habits + app_index |
| STATUS | status_route + accessibility | status_route + accessibility + routes + apps |
| SEND | contacts + routes | contacts + routes + habits + corrector |
| CLOCK / REMINDER | time | time + notes + habits |
| anything unreadable | nothing at all, no rings | nothing at all, no rings |

What the rings cost, in the JVM on the build machine (same 360-sentence run as above):

- model load 9 ms, one time.
- whole decision p50 53 us, p95 316 us. Ring 0 answers most of the simple set from this alone.
- **the corrector is ring 2 of SEND and of nothing else.** Loading it costs 189 to 341 ms depending on machine
  load (16,215 words and 15,181 bigrams; the 216,097 and 311,795 figures are bytes), one time, lazily. A pass over a misspelt sentence after that is
  p50 1 us, p95 2 us. So the expensive part of the old design is paid only when a SEND slice came back below
  the floor, never on a call, an app open, a clock question or a status.
- apps, contacts and the route map go through `PackageManager`, `ContactsContract` and file IO under Android,
  so their per-slice cost is not measurable in this harness. Step 6 measures them on his phone; until then the
  ring table above is structure, not a promise about milliseconds.
## The tiered text engine, measured 12 December 2026 (step 5)

`TextEngine` generates candidates only from the hot slice (1,298 words, count 20 or more), validates every
candidate against the full 16,215-word lexicon by binary search and never generates from it, adds exact edit-1
variants only for tokens of five letters or fewer, leaves tokens shorter than three letters alone, and scores
only the top three whole sentences against the bigram model. Load 170 ms on this machine against 295 ms for the
flat `Corrector`, and it is preloaded off the caller's thread either way. It is wired into the capture path:
`Corrector.correct` asks the tiered engine first and falls back to the flat path if it is missing or throws.

**The bar before a rewrite is applied**, which is the part that decides whether this engine corrects him or
edits him:

- a token of three letters may only move by one edit; four or five letters, two edits; longer, one edit;
- the replacement has to be a common word (count 50 or more in the corpus);
- the whole sentence has to gain at least 2 nats, measured against the sentence exactly as it was heard;
- a spelling variant of the same word (ة/ه, أ/ا, ى/ي) is never a rewrite;
- and if nothing was rewritten, he gets his sentence back character for character, not the normalised spelling
  the lookup used.

Accuracy on 91 labelled sentences (assets/unseen8.tsv + assets/heldout.tsv):

| | raw | flat corrector | tiered |
|---|---|---|---|
| intent right on clean text | 77/91 | 76/91 | 77/91 |
| clean sentences rewritten | — | 44 | **0** |

**Do not treat the flat corrector as the safe fallback.** It rewrites 44 of 91 clean sentences, almost all of them his spelling rather than a mishearing, so if the tiered engine ever fails to load and the flat path takes over, the app is back to editing sentences he said correctly. The fallback exists so a bad asset cannot leave him with no corrector at all, not because it is gentle.

The 44 is the number that mattered: the flat corrector rewrites almost half of the clean sentences it sees,
mostly normalising his spelling, and the tiered engine rewrites none of them. One case drove the last rule:
«زود الصوت» came back as «وعد الصوت», a two-letter swap inside a three-letter word that the corpus happened to
like better. Three-letter tokens are now one edit only, and that sentence comes back untouched.

Then three kinds of damage I inflict on the same 91 sentences myself: one letter dropped inside the longest
word, two adjacent letters swapped, a letter doubled. **These are generated faults, not recordings of a
recogniser mishearing him**, so they compare the two engines on identical input and say nothing about his audio.

| damage | restored, flat | restored, tiered | intent right, flat | intent right, tiered |
|---|---|---|---|---|
| dropped letter | 6/91 | 5/91 | 66 | 69 |
| swapped letters | 9/91 | 7/91 | 63 | 66 |
| doubled letter | 0/91 | 5/91 | 78 | 77 |

Before the guard was fixed the tiered engine restored 1 of 91 dropped-letter cases and 6 of the swapped ones: a
guard at six letters refused most Arabic words. It is twelve letters now, and what keeps a long token safe is
the distance rule rather than the length.

What is still true and not flattering: the flat corrector restores more cases exactly, because it can generate a
candidate from any of the 16,215 words while the tiered engine only generates from 1,298. It does not turn into
better intent, which is the thing that matters: the tiered engine reads intent right more often after the damage
than the flat one on two of the three kinds. The honest gap is the third: on a doubled letter the flat corrector
is one case ahead (78 against 77), and none of this has been measured on his audio.

## The device numbers, as they actually came back (12 December 2026)

Measured by the app itself on the CI emulator (API 28, x86_64, software-emulated CPU), not on his phone:

```
tree runs=15 nodes=15 p50=14ms p95=37ms max=37ms      (first pass, cold)
tree runs=15 nodes=15 p50=7ms  p95=13ms max=14ms      (second pass, warm)
gesture runs=5 cancelled=0 answered=0 unanswered=0     (no latency: nothing answered)
```

**What the tree number is worth, and what it is not.** 7 to 14 ms for a 15-node screen says the walk is cheap at
that size. It says nothing about a real application's tree, which is hundreds of nodes deep and wide, so **no
decision changes on the strength of it**: the 250 ms walk target, the eight-step ceiling and the per-action budget
all stand as they were. Anyone quoting "7 ms" later is quoting a 15-node emulator screen.

**The gesture number does not exist.** Five gestures were dispatched and nothing answered: no completion, no
cancellation, and no refusal. Two attempts at measuring it have now failed for two different reasons, both of them
in the instrument rather than the app: the first tapped the corner of the screen, which is the status bar, and the
second printed a contradictory line because the unanswered counter only ran when something had answered. Both are
fixed, and the third attempt rides the capability flag on the same line so a service that is not allowed to perform
gestures says so instead of going quiet.

If the third attempt is also silent, the emulator route is exhausted for this measurement and the honest next step
is a diagnostic build on his phone: one tap, one log line, ten minutes, clearly labelled as a diagnostic and not
the product.
