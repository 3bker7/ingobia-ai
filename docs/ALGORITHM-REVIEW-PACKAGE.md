# Package for plan row 29: the algorithm review

`docs/ALGORITHM.md` is the pipeline from the words he says to the action on the screen: every decision point, its
inputs, its threshold, what stops it, and the state carried between steps. It was written against `9b00dc0` (5.41) and
says so in its first paragraph. The tree has moved a long way since, and that is the first thing this review has to
deal with.

## What changed after the document was written

Every one of these is a behaviour change on the path the document describes, and each has a plan row:

- **The tap decision moved.** `Touch.decide` used to describe the gate; nothing called it. The rules now run in
  `RouteTap.decide`: the app in front, a money app (`MONEY_APP`), and a screen that moved since the step before
  (`MOVING_SCREEN`), each with a sentence. Row 120.
- **The tap matcher asks instead of guessing.** When the exact label is not on screen and the rules propose exactly one
  control, the app offers it as a choice and taps only on his press; more than one, it asks which. `TapAsk`. Row 95.
- **The corrector's reach is labelled, not assumed.** `Mistake` names the kind of a (heard, meant) pair and says
  whether it is in reach, needs grammar, needs another tool, or must not be touched. Row 54.
- **A word he said is never changed into one he did not.** The 65 sentences in `data/his-correct.tsv` come back exactly
  as said, asserted by `test/HisCorrectTest`. Rows 109-118.
- **The trail masks what it stores**, a name he actually has and any phone number (`LogMask.trail`, `NameBook`), and
  `SafeLog` keeps only codes, ids and small numbers. Rows 25, 27.
- **The measurement instrument works**, so numbers quoted in the document can be reproduced on a device: five answered
  gestures at p50 46ms, `canPerformGestures=true`.

## What the review is asked

1. **Where the document and the code disagree**, with the line in each. The document is the thing a builder implements
   to and a reviewer checks against, so a stale paragraph is a defect of the same weight as a wrong rule.
2. **Where a documented decision is wrong on its own terms**: a threshold with no evidence behind it, a stop that can
   never fire, a state variable that two steps write, a decision made on one read where the rule says two.
3. **The order of the stops.** If two refusals can both apply to one utterance, which one speaks to him, and is that
   the one that tells him the most useful thing?

Answer with numbered findings: the file and line for the code, the paragraph for the document, what it costs him, and
the smallest change. Where the document is right and the code matches, one line saying so. Where a claim in this
package does not hold, say that plainly - a previous review in this project was misled by a claim of mine, and the
correction was worth more than the finding.
