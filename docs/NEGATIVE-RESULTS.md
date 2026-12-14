# Negative results, kept so nobody builds the same thing twice

A negative result is a measurement that says a road is closed. It belongs in the repository for the same reason a
fix does: the next person cannot see the work that is not there.

## 1. The repair path cannot be gated on the sentence score (13 December 2026)

`TextEngine.pick` is already gated: the replacement must be a corpus word with at least 50 occurrences, the whole
sentence must score better by at least 2.0 nats, and the change must not be a spelling swap. The question was
whether that score separates a good repair from a damaging one. It does not.

| heard | chosen | gain | bigram before | bigram after | right? |
|---|---|---|---|---|---|
| صجل | سجل | 2.30 | 0 | 0 | yes |
| الغي | عالي | 2.30 | 0 | 0 | no |

Same gain to two decimals, no context on either side, an unknown token replaced by a common word. No threshold
separates them: any margin that refuses the second at 2.30 refuses the first at 2.30.

What each alternative costs, measured:

- **Raise the margin** — refuses both, one right repair with one wrong.
- **Require bigram support** — on 275 one-edit corruptions of common words, every accepted repair, 170 of 170, has
  zero bigram support on both sides, because a one-word utterance has no neighbours. That deletes the path.
- **Tighten the edit budget** — the wrong answer changes from عالي to الي at one edit; still a word he did not say.
- **Gate on the parse** — both الغي المنبه and عالي المنبه come back unknown from the command parser. No signal.

The direction it points at, and it is a measurement not a claim: `Pronounce` already holds the letters table that
folds ص to س and ق to ك, and the repair path never consults it. Whether that separates this pair is the next
measurement.

What could not be measured when this was written: the note says his 65 sentences did not exist in the repository.
They do now, at `data/his-correct.tsv`, and every number above reruns in minutes.

## 2. The split score gate: not needed to refuse damage, and it refuses the good splits too (14 December 2026)

A proposed gate would have split a token only when the split scored better than the word he said, with a margin of
-1.0 nats. Its author measured 6 of 6 damage cases refused and 3 of 3 legitimate splits kept. Qwen, reading the same
proposal against a later tree, reported it refuses every split, good ones included.

Run on the current tree (`SplitGateTest`, eleven assertions, no gate applied) the answer is 9 of 11, and the two
misses say what the gate was actually for:

- «قريبه من هنا» comes back unchanged. The test wants «قريب من هنا», which is the grammar-changing repair row 54c
  now refuses on purpose. The test's expectation is older than that decision, not a defect.
- «الفاتورةكام» comes back unchanged. That is a legitimate split lost to the floor of 50: «الفاتوره» counts 44.

So the count gate at 50 plus the clitic guard already refuses every damage case in that set. The only thing a score
gate could still buy is the recovery of glued pairs like «الفاتورةكام», and on that side the evidence is
contradictory and the reported behaviour is that it refuses them as well. It does not ship, the floor stays at 50,
and the one legitimate split we lose is named here rather than quietly absorbed.

## 3. Four instruments that lied in two nights (13 to 14 December 2026)

A measurement is only worth the instrument that produced it, and in two nights four of ours were wrong in ways that
looked clean. They are written down together because they are the same lesson, and because the fourth is the one
most likely to be repeated.

1. **A stale compiled copy.** A probe of the corrector ran against classes compiled from an earlier tree and reported
   words being split that the current code leaves alone. The reading was confident, the numbers were precise, and
   the tree it measured did not exist any more. Fixed by compiling from the current sources in the same command that
   runs the probe.
2. **A harness handing back the launcher.** The device job pressed back, then took its screenshot, so the "result
   screen" and the "confirm screen" were the same file: the phone's home screen, twice. Anyone who did not open the
   image would have believed both screens had been captured. Fixed by photographing before any back press, saving a
   hierarchy dump per screen, and failing the run when two frames are byte-identical.
3. **A word list the app never loaded.** `assets/untrusted.tsv` sat in the tree, was loaded by every test that
   exercised it, and was never loaded by the app: `Untrusted.load` had no caller in `src/`. Every repair the list
   exists to enable was inert in the build on his phone while the suite was green. Fixed by loading it where the
   engine is loaded, and by a test that names the call site.
4. **A suite that printed its verdict before it finished.** `test/run.sh` wrote `SUITE: PASS` and then ran five more
   tests after that line, including the one holding his 65 sentences. A failure in any of them could not fail the
   suite. This is the worst of the four, because every row closed on the strength of those words. Found by a new test
   that failed while the suite said PASS in the same output. Fixed by moving all 156 run lines before the verdict.

5. **A measurement the app was never asked for.** Every device run that asked for a measurement with
   `am start --es measure ...` produced an empty `measure.txt`, and the later safelog capture produced an empty
   `safelog.txt`, while the job printed the file and moved on. The cause was not the instrument: Home is already in
   front when adb starts it, so the intent arrives at `onNewIntent`, and only `onCreate` called `measureIfAsked`.
   A number that was never taken is indistinguishable from a number that could not be taken, and that is exactly the
   reading row 48 was closed on. Fixed by asking for the measurement from both entry points, and by
   `test/MeasureWiringTest` which fails if either path stops calling it. It took three more runs to find the whole
   fault, and each one looked the same from outside: the hook was only on `onCreate`; then the app opens on
   `ElderActivity`, so the hook was on the wrong activity; then `am start` of a Home that sits below Elder in the
   same task only brought the task forward and delivered nothing, which `--activity-clear-top` fixed; and the capture
   itself hid all three, because it filtered logcat by tag and sent `am start`'s own answer to `/dev/null`. The app
   now says `asked mode=` on entry and `failed mode=` on a throw, and the job prints what adb answered. The first run
   with all of that in place produced five answered gestures at p50 46ms.

The rule that comes out of it: an instrument has to be able to fail loudly, and the thing it measures has to be the
thing that ships. A test that loads its own fixture, a probe built from a stale tree, a screenshot taken at the wrong
moment, and a verdict printed too early are all the same failure - the reading looked clean.
