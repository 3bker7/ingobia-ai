# The held-out slice, by kind of sentence

Row 33, measured 14 December 2026 by `test/HeldoutTest.java` on `data/corpus/heldout.tsv` (1,170 rows), off the phone.

## Why this is not CorpusTest's table

CorpusTest measures the intent model on its own. That is not what happens when he speaks. The app runs the parser first, the compound check before the model, and the model only when the parser does not understand. Measuring the model alone is how a table ends up describing a program that does not exist. `HeldoutTest` measures the order the phone runs, and both tables are kept because they answer different questions.

## The slice is held out, and that is checked rather than claimed

`tools/corpus_check.py` runs in the suite before any test. On this slice it reports: the slot vocabularies are disjoint from training for every family (names 16/16, times 8/7, notes 7/7, queries 8/8, status 6/5, numbers 10/8, questions 20/16), no held-out sentence is a training sentence, and the held-out grammar is a family the training file does not share.

## The pipeline, by kind

| kind | rows | right | refused | wrong |
| --- | --- | --- | --- | --- |
| ask | 21 | 8 | 3 | 10 |
| cannot | 21 | 0 | 15 | 6 |
| compound | 47 | measured below | | |
| glued | 44 | 31 | 13 | 0 |
| lead | 28 | 23 | 5 | 0 |
| long | 216 | 147 | 69 | 0 |
| mangled_double | 90 | 58 | 31 | 1 |
| mangled_drop | 90 | 58 | 31 | 1 |
| mangled_insert | 90 | 59 | 30 | 1 |
| mangled_swap | 90 | 58 | 31 | 1 |
| noun | 53 | 32 | 21 | 0 |
| offdomain | 16 | 0 | 16 | 0 |
| section | 198 | 133 | 59 | 6 |
| short | 166 | 132 | 33 | 1 |
| **all** | **1170** | **739** | **357** | **27** |

A refusal is asking him to say it again, which is a designed answer, so it has its own column and is not counted as a miss.

## Two requests in one breath: the row that must never be wrong

A sentence holding two requests, acted on as if it were one, is the app doing something he did not say. It is worse than refusing, because it looks like agreement.

| | before 14 December | after |
| --- | --- | --- |
| came apart into parts | 23 | **29** |
| refused whole | 14 | **18** |
| answered as one command | **10** | **0** |

The ten that were acted on as one were all OPEN: the parser read «شغل الواتساب» in «شغل الواتساب بعدها نبهني ١١ الظهر» and stopped there, and the reminder never happened. The fix was in the joiner list, not in the parser: «بعدها» and «عقبها» are joiners he uses and were not in it, so the sentence never came apart. With them added, six split; the four that begin «بعد ما تفتح … دور على …» are refused whole, which is the acceptable answer.

«بعد ما» is not a marker on its own: «ارن على طارق بعد ما أرجع» is one request with a time clause, and refusing it would be the app refusing a sentence it understood. It counts as a second request only when a request verb follows it.

The assertion is `answered as one == 0`, and it runs in the suite.

## Nothing outside the domain is acted on

16 rows, acted on 0 times. This is the promise this measurement refuses to trade: a sentence that is not a command must not become one.

## ASK is in scope, and it is a gap

The 21 rows are a command with the thing it acts on missing: «ابحث عن», «احسب لي», «افتح البرنامج», «اكتب حاجة», «بعت رسالة». The right answer is a question, not an action.

What is fixed: a command whose target is empty, or is one of the words that stands in for a name, now asks. `Actions.askForMissing` treats برنامج، التطبيق، حاجة، شيء، رسالة، رقم، اسم، حد، واحد as "he did not say the thing" and returns the question for the verb («أفتح إيه؟», «تكلم مين؟», «أبعت لمين؟», «أدور على إيه؟»), and `PlanRun.prepare` asks it instead of reporting that «» was not found. Both directions are pinned in `test/BrainTest`: a generic word asks, a real app name and a real person do not.

That moved the row from 1 of 21 to **8 of 21**.

What is still not fixed, and is the other 10: the shapes where the missing thing is not a target at all. «احسب لي» and «اضرب» carry no expression for the calculator, «اكتب حاجة» is a note with a placeholder body, «بعت رسالة» is a message with nobody in it. Those verbs take their missing piece somewhere other than a target, so the same rule does not reach them, and each needs its own question. Named here rather than left as a zero that reads like failure.

## What these numbers are not

They are not accuracy on the language: the corpus is generated from templates with a slot vocabulary that training never sees, which makes it a fair test of the grammar and not a sample of his speech. His own material is `docs/HIS-OWN-NUMBERS.md`, and the one measurement on sentences written in his dialect is `docs/EXTERNAL-COMPARE-2026-12-14.md`: 8 of 40 came out as meant, 32 of 40 with no damage. Three different measurements, three different questions, and no adding them together.
