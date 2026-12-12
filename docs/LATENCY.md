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
flat `Corrector` on the same machine, and it is preloaded off the caller's thread either way.

Accuracy on 91 labelled sentences (assets/unseen8.tsv + assets/heldout.tsv), intent as the model reads it:

| | raw | flat corrector | tiered |
|---|---|---|---|
| intent right on clean text | 77/91 | 76/91 | 77/91 |
| clean sentences rewritten | — | 44 | 41 |

Then three kinds of damage I inflict on the same 91 sentences myself: one letter dropped inside the longest
word, two adjacent letters swapped, a letter doubled. **These are generated faults, not recordings of a
recogniser mishearing him**, so they compare the two engines on identical input and say nothing about his audio.

| damage | restored, flat | restored, tiered | intent right, flat | intent right, tiered |
|---|---|---|---|---|
| dropped letter | 6/91 | 6/91 | 66 | 65 |
| swapped letters | 9/91 | 8/91 | 63 | 63 |
| doubled letter | 0/91 | 5/91 | 78 | 77 |

Before the length guard was fixed, the tiered engine restored 1 of 91 dropped-letter cases, 6 of the swapped
ones and 5 of the doubled ones: a guard at six letters refused most Arabic words, which is a real regression and
was reported as one. What it cost to fix: the guard is now twelve letters, the distance rule is what keeps a long
token safe (one edit for a long token, two for a short one), and a swapped pair of letters counts as one edit
rather than two.

What is still true and not flattering: the flat corrector restores one more swapped-letter case, because it can
generate a candidate from any of the 16,215 words while the tiered engine only generates from 1,298. That is the
design, not a bug, and it is the price of a candidate space 12 times smaller. The tiered engine also rewrites 41
of 91 clean sentences, which is a lot of churn for no gain in intent, and the honest next step if that matters is
a higher bar before a rewrite is applied, not a bigger dictionary.
