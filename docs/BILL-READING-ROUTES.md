# Reading an amount: a ladder, not one engine

Direction from Ahmed, 13 December 2026, in his words:

> «استخدم برده تقنيه قراءه الشاشة في قراءة الصور ممكن يسرع العميلة اليدوية عن المستخدم برده فكر دايما بديناميكية مرن مش ثابت»

Two things in that sentence: the screen reader we already built is a way to read an image's content, and it
should also serve the manual flow, not only bills. And the route is chosen at run time, never fixed.

## The ladder

Three rungs, tried in this order, each deciding on what is actually in front of the phone right now.

**1. Text that is already on the screen.** The accessibility service walks the tree and collects the text
nodes, exactly the machinery `Screen`, `Skel` and `Reading` already use for tapping, and `BillText.plan`
already turns text into a plan with the amount never invented. Cost: no download, no model, milliseconds,
works offline, and it is the fastest possible path. This is the case when the bill is open in an app or a
browser page: he is looking at it, and so are we.

**2. An image with no text on screen.** Then something has to turn pixels into text. This is where the
comparison goes, and the screen route stays a candidate rather than being written off: if any app on the
phone can render that image's text as accessible nodes (a document viewer, a scanner's preview, the gallery's
own text selection), the same reader from rung 1 can take it, and that is cheaper than any engine. Where no
app does that, the candidates are on-device recognisers, and each has to be judged on: reads Arabic printed
text, reads Arabic-Indic numerals (٠١٢٣٤٥٦٧٨٩), licence, size on the phone, works with no network, and what it
does with a receipt's layout.

**3. Nothing readable.** One sentence, no guessing: the amount comes from him. This rung is not a failure
path bolted on at the end; it is the rule that the amount is never invented, applied to reading.

## What the comparison answers

Not "which engine wins". It answers "which route for which situation", with the numbers that decide it:
size added to the phone, how long a page takes, whether it works with the network off, how it does on Arabic
printed text and on Arabic-Indic digits, and its licence. The output is a table of situations against routes,
with the ladder's default for each, and the reason the rung above it did not apply.

## The same reader in the manual flow

The manual path (he types or says a movement himself) gets the same first rung: a "read what's on the screen"
action that pulls the text and offers the amount it found, for him to accept or correct. Same rule: nothing
is saved without his press, and nothing is filled in that was not read.

## What this does not change

- No new permission, no network, and nothing uploaded. The screen text stays on the phone.
- The 200 MB ceiling still applies to anything added for rung 2, and an engine that breaks it does not ship
  as the default; at most it becomes an optional download he chooses.
- `BillText` stays the single place that decides what the text means, whichever rung produced it.

## The rule that sits above the ladder

His words: «وخليه دايما في الفواتير المستخدم ياكد انه صح» — in bills, the user always confirms it is correct.

So no route, at any confidence, saves a bill. Every rung ends on the same confirmation screen, which shows what
was read and the number it produced, and the press is his. `PictureReadTest` holds it: the readers never write,
both routes open that one screen, and the only write in the app is the one inside that screen's save.
