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
