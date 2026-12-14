# Package for plan row 26: the full technical audit

Row 26 is the gate's first review. The audit installments already exist for the parts that have been done
(`docs/SECURITY-AUDIT.md` installments 1 and 2), and what a full technical audit adds is the part that has not been
looked at by an outside eye: **robustness** - every swallowed exception, what it does when it fires, and whether a
failure can reach him looking like a success.

## What the tree measures right now

| what | count |
|---|---|
| Java files under `src/` | 257 |
| lines under `src/` | 40,071 |
| `catch (Throwable ...)` | 490 |
| `catch (Exception ...)` | 4 |
| of those, swallowed with no record at all (`ignored`) | 250, across 63 files |
| `TODO` / `FIXME` | 0 |

The swallow points are not spread evenly. The eight files that hold most of them:

| file | swallowed catches |
|---|---|
| `WhatsAppStatusService.java` | 60 |
| `ListeningService.java` | 27 |
| `Live.java` | 12 |
| `Home.java` | 12 |
| `VoskPack.java` | 10 |
| `Media.java` | 7 |
| `MainActivity.java` | 7 |
| `ConfirmRoute.java` | 7 |

## The question this review is asked to answer

Not "are there swallowed exceptions" - there are 250 and they were written on purpose, because an accessibility
service that throws on a screen it did not expect must not take the phone down with it. The question is which of them
sit on a path where the failure changes the answer he is given:

- a tap that did not happen, reported as a tap that did (`WhatsAppStatusService.tapInBody`, `Live.tap`);
- a send that did not leave, reported as sent (`sendMessage` and its proof that the box is empty);
- a capture that read nothing, reported as a reading (`CaptureService.capture`, `ScreenText`);
- a permission or service that is not there, treated as "nothing to do" instead of "tell him".

For each of those, the review should say whether the swallow is fail-open (the failure becomes a silent success or a
silent no-op) or fail-closed (the failure stops the action and says so), and name the smallest change that turns an
open one into a closed one.

## What is supplied with this package

The whole of the small safety classes - `Touch`, `SafetyGate`, `RouteTap`, `Guards`, `Live` - and the safety-path
functions of `WhatsAppStatusService` (`tapInBody`, `click`, `sendMessage` and the proof after it). Not the whole
2,000-line service: it is mostly WhatsApp screen handling that the earlier installments already covered, and pasting
it whole would bury the part this review is for.

## What is already known and should not be re-litigated

- The gesture capability is declared again, after the four steps the first audit required, and a point tap goes
  through `RouteTap.decide` before it is dispatched (`docs/SECURITY-AUDIT-2.md`).
- The machine record keeps only codes, ids and small numbers now (`SafeLog.fact`).
- The trail masks a name he actually has, and a phone number (`LogMask.trail`, `NameBook`).
- The export provider checks canonical containment.
