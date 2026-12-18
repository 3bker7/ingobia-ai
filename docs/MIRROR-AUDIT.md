# Does the mirror say what the app says? (audit, 18 December)

The owner's question: the numbers he reads come from the mirror (`test/ShippedPath.java`), so a shape the mirror reads
differently from the app makes the number a lie in either direction. This is the audit he asked for, done once, with no
fixes in it.

## What was compared

Every row of the blind fifty (50) was read through the mirror, and each mirror answer was traced to the code path that
produced it. For each path, the app's own line that answers the same sentence was read in `ListeningService.java`. The
counts are rows of the fifty per shape; the held-out set (1,124 rows) uses the same code paths.

## The table

| mirror answer | rows of 50 | the app's line that answers | verdict |
| --- | --- | --- | --- |
| STATE | 6 | `ListeningService:1025-1031` - `StateQ.which` then `CapabilityRun.phoneState`, said back | **same** - the app answers from the phone |
| CANNOT | 4 | `ListeningService:985-987` - `Cannot.sentence`, said | **same** |
| TORCH | 1 | `CapabilityRun` through `Runner.open` (the switch is the phone's) | **same** |
| OPEN | 5 | `Runner.open` (dictionary, then installed apps, then «مش لاقي تطبيق اسمه …») | **same**, except a name the phone cannot place, where the app speaks and the mirror says NOTHING (the two rows «افتح الحساب»/«افتح التلاجات», already named) |
| SEND | 3 | the WhatsApp path, recipient resolved from his contacts | **same** |
| CALL | 3 | the call path | **same** |
| ALARM / REMIND / SEARCH | 3 | `Assist.decide`, `IntentRoute` | **same** |
| ASK | 22 | five different lines: `Target.mustAsk` (717), `Target.cancelOnly` (711), the shape branch (863-885), `Ambiguity` (732), the model's ASK (1161) | **not verified per row** - five sources of one label |
| NOTHING | 3 | no line found that answers these three | **suspected divergence** - see below |

## The one systematic doubt, stated plainly

The app has fallbacks that always speak: `Understanding.ASK` and `Understanding.CANNOT` at `ListeningService:1161` and
`:1181-1183`, said through `Notice.result` and `Speak.say`. The mirror returns NOTHING where it finds no command, and
nothing in the mirror reads those fallbacks. So **every NOTHING in the mirror is a candidate for "the app speaks and the
mirror says silence"**: 3 rows of the fifty (A01، A03، A07) and 46 rows of the held-out set.

That is the direction that matters most, because it is the direction that made tonight's numbers look better than the
app: silence counted as an answer where the phone says something.

## What is not in this audit

- The 22 ASK rows are not split by source. Splitting them needs the mirror to name its branch on every return, and that
  instrumentation was written and thrown away in this run because it reported one branch for every row (the tagging was
  wrong), and a wrong audit is worse than none.
- The three NOTHING rows are not proven divergent. Proving it needs the phone: the fallback speaks, but whether these
  three sentences reach it depends on the model on the device.

## The number to hold on to

Nothing in this audit changed a line of code. The published number stays **981 right / 143 asked / 0 wrong on 1,124
rows**, and the audit's own finding is that the asked column may be understating by up to 46 rows of the held-out set -
the ones the app answers and the mirror calls silence.

## The correction (owner's order, 18 December): the mirror reads the app's answer, one path for all

The owner's order: «المِرور يقرا الرد اللي التطبيق بيردّه فعلًا لكل سطر، بما فيهم الردود الاحتياطية… مسار واحد للكل، مش
تصليح شكل شكل». Five lines in the mirror now return what the app says instead of silence:

1. talk (`Talk.declarative`) - the app goes on to its fallbacks, so ASK, not NOTHING;
2. the shape branch (a choice, a condition, two requests) - the app says the shape back, so ASK (a condition that asks
   the app to watch the world is still CANNOT);
3. the model's own ASK / CANNOT - the mirror returned NOTHING for both, it now returns the model's word;
4. an app name the phone cannot place - the app says «مش لاقي تطبيق اسمه …», so CANNOT, not NOTHING;
5. the end of the path - the app's brain answers «مش فاهم — قول تاني بطريقة تانية» when nothing else fits (Brain:84),
   so ASK, not NOTHING.

**No line of app code changed in this step.** Two test predicates changed with it, and both now ask the question they
always meant: did any part of the request get done (`EndToEndTest`).

## The numbers, before and after the correction, side by side

| what | before (wrong ruler) | after (reads the app) | moved? |
| --- | --- | --- | --- |
| full path, 1,124 rows - right | 981 | 981 | no |
| full path - asked | 143 | 143 | no |
| full path - wrong | 0 | 0 | no |
| blind fifty - rows the app "does nothing" on | 3 | 0 | **the label changed, not the app** |
| blind fifty - rows the app asks about | 22 | 25 | same three rows, relabelled |

**What this means, in one line:** the size of the asked column never depended on this. What was wrong was the label
inside it - three rows of the fifty (and 46 of the held-out set) were counted as the app saying nothing when the app
answers with a question. So the silence figures I reported earlier tonight were a property of the ruler, not of the app,
and the app's real behaviour did not improve by one row.

**What is still not measured:** whether the app ever truly stays silent. The correction says the mirror now reports the
app's answer where the code path is known; it does not prove that no path in `ListeningService` ends without saying
anything. That needs the phone, and it is the next honest question.

## Still missing (recorded, not worked on today, as ordered)

The 22 (now 25) ASK rows are not split by source. Five different lines produce that one label: `Target.mustAsk` (717),
`Target.cancelOnly` (711), the shape branch (863-885), `Ambiguity` (732) and the model's ASK (1161). Splitting them needs
the mirror to name its branch on every return; the first attempt at that instrumentation was wrong (it named one branch
for every row) and was thrown away rather than reported.

## The abandonment number, and what it is not (18 December)

Asked for one number from the real path: how many requests land on the first try, how many need a question, how many are
left. **There are no real sessions.** The counter (`Attempts`) is fed by `ListeningService` and saved on the phone
(`AttemptsFile`), and Ahmed has not used the build yet - so the counter is empty and any figure from it today is zero,
not a measurement.

The nearest number is from the held-out set, single turn per row:

| | rows of 1,124 | share |
| --- | --- | --- |
| lands on the first turn | 981 | 87.3% |
| needs another turn | 143 | 12.7% |
| - of those, a question he can answer | 129 | 11.5% |
| - of those, refused out loud (will never land) | 12 | 1.1% |
| - of those, answered by the phone | 2 | 0.2% |

**This is a path number, not a product number.** It is one sentence per row with no dialogue, so "arrives after the
question" is not measured at all; only the 12 refusals are certainly abandoned. Do not quote it as abandonment.
