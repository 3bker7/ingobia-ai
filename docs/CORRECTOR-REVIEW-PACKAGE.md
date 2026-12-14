# Package for plan row 30: the corrector review

The text corrector is the part of the app that decides whether what it heard is what he said. Its whole risk is in one
sentence: changing a word he said into a word he did not.

## What is measured today

| measurement | number | where |
|---|---|---|
| his own 65 sentences, returned exactly as said | 65 of 65, zero damaged, asserted by a test | `data/his-correct.tsv`, `test/HisCorrectTest.java` |
| the external Arabic site against us, on 40 sentences in his register | site 30 of 40 as he meant them, ours 8 of 40; sentences with no damage: site 35, ours 32 | `docs/EXTERNAL-COMPARE-2026-12-14.md` |
| the kinds of mistake and whether we can reach them | 12 kinds; in reach 4 of 23 cases fixed, out of reach 0 of 9 (asserted) | `docs/…`, `test/MistakeTest.java`, plan row 54 |
| the score that decides a repair | one edit-distance gain of 2.30 nats, identical for a right repair and a wrong one | `docs/NEGATIVE-RESULTS.md` §1, plan row 117 |
| the split gate | not shipped: the count bar of 50 plus the pronoun guard already refuse every damage case in the set | `docs/NEGATIVE-RESULTS.md` §2 |

## What the corrector is allowed to do, in the tree

- `TextEngine.correct` is the pipeline; `Normalize` folds the text first; `Repair`, `Split` and `Protect` are the three
  repair kinds that ship, and `Untrusted` is the list of words that must never be touched.
- The lexicon and bigram tables are the shipped `assets/`, not a downloaded model.
- Nothing in the corrector calls a network.

## What this review is asked

1. **The damage cases.** `docs/NEGATIVE-RESULTS.md` and the external comparison both name sentences where a right word
   became a wrong one (مصروف into مصر وف, خمسين into خمس ين, الغي into عالي). Some are fixed; the question is whether the
   class is closed or whether those were individual patches. Name any remaining path in `TextEngine`, `Repair`, `Split`
   or `Protect` where a word the corpus knows can still be replaced.
2. **The thresholds.** `MIN_GAIN = 2.0`, `MIN_REWRITE_COUNT = 50`, `HOT_MIN_COUNT = 20`, `AFFIX_STEM`, the edit budget.
   For each: is it justified by a measurement in the tree, or is it a number someone chose? A threshold with no evidence
   behind it is a decision nobody can review.
3. **What it refuses that it should not.** The measured cost of the cautious settings: the kinds we do not reach and the
   legal repairs the score refuses. Which of those would a person notice as the app being deaf?

Answer with numbered findings: the file and line, what it costs him, and the smallest change. Where a claim in this
package does not hold against the code, say so plainly - two reviews in this project have been misled by a claim of
mine, and both corrections were worth more than the findings.
