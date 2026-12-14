# Package for plan row 28: the full code review

The tree is 257 Java files and 40,071 lines under `src/`. No outside reader can hold that in a chat, so this review is
scoped by measurement rather than by taste: what the tree says about itself, and the two questions that have already
produced real defects in this project.

## What the tree measures

| what | count |
|---|---|
| files / lines under `src/` | 257 / 40,071 |
| tests in the suite | 9 programs, ~180 checks plus the per-test lines |
| public static methods never called outside their own file | 152 |
| ... of those, not called by any test either | 56 |
| `TODO` / `FIXME` | 0 |

The 152 are listed in `docs/code-review-dead-methods.txt`, one per line with the class, the method and how many tests
touch it. That list is the starting point, not the verdict: a method can be reached by reflection or by a callback, and
saying so is part of the review.

## The two questions this review is for

**1. Rules implemented twice.** This project has now been bitten twice by a rule that existed in two places: the safety
gate in `Touch` that the live path never called (plan row 120), and a word list that sat in the tree while the app
never loaded it. The question is which rules are stated in more than one place *today*, and which of the copies is the
one that runs. The three supplied files - `SafetyGate`, `RouteTap`, `TapAsk` - are the tap-decision surface, and the
review should say whether they overlap, and where.

**2. Names that lie.** A method whose name promises one thing and does another is how a green test stops meaning
anything. The review should name any it finds in the supplied files, with the line.

## What is supplied

`SafetyGate.java`, `RouteTap.java`, `TapAsk.java`, the dead-method list, and the two audit documents that already
describe the rest of the tree (`docs/SECURITY-AUDIT.md`, `docs/SECURITY-AUDIT-2.md`). Not the whole 40,000 lines: a
review that cannot finish is not a review.

## What is asked

Numbered findings. For each: the file and line, what it costs him (a wrong action, a wrong answer, or a maintenance
trap), and the smallest change. Where the supplied files are correct, one line saying so. Where this package's numbers
or claims do not match the code, say that plainly - the last review in this project was misled by a claim of mine, and
the correction was worth more than the finding.
