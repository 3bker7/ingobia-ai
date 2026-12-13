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
