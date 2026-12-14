# Technical audit — plan row 26: robustness, by an outside reader

Outside reader: DeepSeek, in the session already used on this project, 14 December 2026, given
`docs/TECH-AUDIT-PACKAGE.md` and the source of `Touch`, `SafetyGate`, `RouteTap`, `Guards`, `Live` and the tap path of
`WhatsAppStatusService`. The page accepted about 40,000 characters, so the tail of the supplied tap-path excerpt may
not have reached it; that is noted rather than hidden.

Everything below the line is the reader's own text, kept as it came so the reasoning can be checked. The verification
is ours, after it.

## What we checked before believing any of it

The reader's two most serious findings are about `Touch.decide` and `Touch.decidePoint`: that a screen marked complete
can be incomplete (its #9), and that a caller passing `before == null` skips the settle check on an irreversible tap
(its #16). Both are true of the code as written: `Touch.java:51` and `:58` guard the MOVING check with `before != null`,
and `Screen.complete` is a field the caller fills.

**And neither is on his path today, because nothing in `src/` calls `Touch.decide` or `Touch.decidePoint` at all.**
A search of the whole source tree finds them only in `test/TouchTest.java`. The live tap path goes through
`RouteTap.decide` and `SafetyGate.refuseConfirmed` instead.

That is a finding of ours, not the reader's, and it is the same shape as the word list that was never loaded: a safety
gate that is documented, tested, and not wired. Row 26 is not closed on the strength of a review of code nothing runs.
The two findings stay open, and the question they raise is now the row's question: is `Touch.decide` meant to be the
gate on the live path, and if so where was it meant to be called?

---

Plan row 26 — robustness audit: swallowed exceptions on the user-visible success path

Numbered findings. "Line" is the line in the supplied source; where the supplied snippet is truncated at Trail.add(...) I say so and reason from what is shown.

1. tapInBody — byId lookup swallow

File/line: WhatsAppStatusService.java, tapInBody, try { byId = root.findAccessibilityNodeInfosByViewId(full); } catch (Throwable ignored) { }
Class: fail-open, weakly. The swallow itself sets byId = null, idHits = 0. That does not silently succeed: it routes to Reading.decide(..., idHits=0, lastTapFailed) and then the full-tree walk, and if that finds nothing the method returns false with TAP_ABSENT. So the swallow is on the cheap path only, and failure of the cheap read degrades to the walk — not to success.
What it does to the user: nothing false. Worst case is a slower step and a logged READ code.
Smallest change: none required for correctness; if you want the fact recorded, change to catch (Throwable t) { SafeLog.add("READ", "ID_LOOKUP_THREW"); }. Not a robustness fix.
Verdict: correct as written (fail to the recovery path, not to success).

2. tapInBody — role/cell fallback walk: swallowed getBoundsInScreen, getClassName, getChild

File/line: WhatsAppStatusService.java, tapInBody, in the role != null && cell != null block: n.getBoundsInScreen(r);, n.getClassName()..., n.getChild(i) — all un-try'd in the supplied snippet, but the surrounding method is inside the try/finally of tapIn, and the block has no per-call swallow. However the block itself is guarded by guard++ < 4000 and has no catch — an exception here would propagate out of tapInBody, be caught by tapIn's finally only (finally does not swallow), and surface as an uncaught throw from tapIn's caller. That is not a swallow, so it is out of scope for this row, but note: it is fail-closed by accident (exception escapes) rather than by design.
What it does to the user: a crash risk, not a false success.
Smallest change: none for this audit row; flag for a separate "uncaught throw on the tap path" item.

3. tapInBody — getBoundsInScreen swallow before the point-tap fallback

File/line: WhatsAppStatusService.java, tapInBody: try { target.getBoundsInScreen(r); } catch (Throwable ignored) { } immediately before if (r.width() > 0 && r.height() > 0).
Class: fail-closed, correctly. If bounds cannot be read, r stays the zero Rect, r.width() > 0 is false, the point tap is skipped, done stays false, and the caller logs TAP_POINT_FAILED / trail "الإيماءة مااتنفذتش". The failure becomes a reported non-tap, not a tap.
What it does to the user: he is told the gesture did not run.
Smallest change: none.
Verdict: correct as written. This is the model for the others.

4. tapInBody — click(target) result is trusted, but click() has its own swallow

File/line: WhatsAppStatusService.java, click(AccessibilityNodeInfo n): the final try { return n.performAction(ACTION_CLICK); } catch (Throwable t) { return false; }.
Class: fail-closed. A throw returns false, tapInBody sees !done, falls to the point tap, which itself returns only Touch.RAN.
What it does to the user: the node click is reported as not-done, which is the truth.
Smallest change: none.
Verdict: correct as written. (The loop above it, cur.isClickable() && cur.performAction(...), does not catch — a throw there escapes to tapIn's caller; see #2. Same category, not a swallow.)

5. tapPoint — the latch await swallow

File/line: WhatsAppStatusService.java, tapPoint: try { Live.tap(...); latch.await(GESTURE_TIMEOUT_MS + 500L, ...); } catch (Throwable ignored) { } then return result[0] == Touch.RAN;
Class: fail-closed by construction, but on a knife edge. result is initialised to Touch.REFUSED. If Live.tap throws before calling done, or await throws, result[0] stays REFUSED and the method returns false. It cannot return true on a swallow.
What it does to the user: a non-tap is reported as a non-tap.
Smallest change: none for the boolean. For honesty, log the swallow: catch (Throwable t) { SafeLog.add("ROUTE", "TAP_POINT_THREW"); } — but that is observability, not a correctness fix.
Verdict: correct as written. The initial value REFUSED is what makes it safe; do not "simplify" it to RAN or to a bare boolean.

6. Live.tap — the catch (Throwable t) { sent = false; } around dispatchGesture

File/line: Live.java, tap, around svc.dispatchGesture(...).
Class: fail-closed. sent = false → settle(..., REFUSED). The only way the callback returns RAN is onCompleted from the system.
What it does to the user: a refused dispatch is reported refused.
Smallest change: none.
Verdict: correct as written.

7. Live.tap — the timeout race vs. the callback

File/line: Live.java, tap: settled[] + settle() under synchronized.
Class: fail-closed. First writer wins; a late onCompleted after TIMEOUT is dropped, and a TIMEOUT after RAN is dropped. Silence becomes TIMEOUT, never RAN.
What it does to the user: a gesture the system did not confirm is reported as not-run.
Smallest change: none.
Verdict: correct as written. This is the "silence is not agreement" rule the class comment claims, and the code holds it.

8. Live.click — getRootInActiveWindow swallow and the findAccessibilityNodeInfosByViewId swallow

File/line: Live.java, click: catch (Throwable t) { return Touch.NO_SCREEN; } and the outer catch (Throwable t) { return Touch.NO_TARGET; }.
Class: fail-closed. Both return non-success codes; neither returns Touch.OK. Touch.OK is returned only when performAction(ACTION_CLICK) itself returned true.
What it does to the user: not-clicked is reported not-clicked.
Smallest change: none.
Verdict: correct as written.

9. Live.read — getRootInActiveWindow / getChildCount / getChild / recycle swallows

File/line: Live.java, read: catch (Throwable t) { return null; } on root; catch (Throwable ignored) { } on getChildCount; catch (Throwable ignored) { } on getChild; catch (Throwable ignored) { } on recycle.
Class: fail-closed, but with one soft spot. Root failure returns null → callers must treat null as "no screen". getChildCount swallow leaves kids = 0, so the walk silently stops descending that branch without setting complete = false. That is a real hole: a read that hit a throwing node returns a tree that looks complete but is not.
What it does to the user: a caller that trusts Screen.complete may conclude "the button is not there" from a branch that was never walked. That is exactly the class the Live comment says it exists to prevent.
Smallest change: in the getChildCount catch, set complete = false; before continuing. Same for the getChild catch — a child that cannot be fetched is an un-walked branch, so complete = false;. recycle swallows are fine as-is (they cannot change the answer).
Verdict: the getChildCount/getChild swallows are fail-open on the complete flag and should be closed; the recycle swallows are correct.

10. Live.node — the per-property swallows (getBoundsInScreen, isClickable, isEditable, isVisibleToUser, isEnabled, isPassword)

File/line: Live.java, node: six catch (Throwable ignored) { } blocks, each leaving the local at its default (Rect zero, false, false, …).
Class: fail-closed for the booleans, fail-open for visible. clickable/editable/enabled/password defaulting to false is conservative: the gate refuses. But visible defaults to false, and Touch.decide checks if (!target.visible) return NOT_VISIBLE; — so a node whose isVisibleToUser() throws is treated as not-visible and the tap is refused. That is fail-closed. Good.
What it does to the user: a property that cannot be read makes the gate refuse, with a sentence, not succeed.
Smallest change: none for correctness.
Verdict: correct as written. The conservative defaults are the safety.

11. Live.node — str() swallow

File/line: Live.java, str: catch (Throwable t) { return ""; }.
Class: fail-open, softly. A node whose text cannot be read becomes a node with empty label/desc/id. SafetyGate.risk treats words.length() == 0 && id.length() == 0 as R2 ("an unidentified control"), and RouteTap.decide requires a NAV role and runs refuseConfirmed, which returns RISK_R2 — so an unreadable node is refused, not tapped. For the explorer path, risk returns R2 and refuse returns RISK_R2. So the empty-string degrade is caught downstream.
What it does to the user: an unreadable control is refused with a sentence.
Smallest change: none.
Verdict: correct as written because the downstream gate treats blank as R2. Do not relax that R2 rule.

12. WhatsAppStatusService.tapIn — the finally { once.done(ok, ...) } around a tapInBody that can throw

File/line: WhatsAppStatusService.java, tapIn: boolean ok = false; try { ok = tapInBody(...); } finally { once.done(ok, ok ? "اتداس" : "ماداسش", ...); }
Class: fail-closed. If tapInBody throws, finally runs with ok = false, journals "ماداسش", and the exception then propagates. The journal never records a tap that did not happen.
What it does to the user: the tap is journalled as not-done, then the throw surfaces (see #2 — that is a separate crash concern, not a false success).
Smallest change: none for the journaling semantics.
Verdict: correct as written for the "did it happen" question.

13. tapInBody — Budget.live().allows(...) refusal returns false without a spoken sentence

File/line: WhatsAppStatusService.java, tapInBody: if (!Budget.live().allows(...)) { SafeLog.add("ROUTE","TAP_BUDGET"); Trail.add(...); return false; }
Class: fail-closed (returns false), but silent to the user: it logs and trails, and the caller tapIn returns false, but nothing in this branch calls Notice.result/Speak.say. Contrast tapIn's own TAP_NOLOG branch, which does speak.
What it does to the user: a budget-exhausted tap stops with a trail line but no sentence he hears. The gate's own rule (Touch.said: "a silent stop is not allowed") is violated on this path.
Smallest change: in this branch, before return false, do String said = Budget.live().refusal(Touch.TAP); Notice.result(said); Speak.say(this, said); (the refusal(...) string is already fetched for the trail).
Verdict: fail-closed but user-silent — close it with the sentence.

14. tapInBody — TAP_NO_SCREEN / TAP_ABSENT / TAP_REFUSED returns

File/line: WhatsAppStatusService.java, tapInBody: if (root == null) { ... return false; }, if (target == null) { ... return false; }, if (why.length() > 0) { ... return false; }
Class: fail-closed — returns false, journals, trails. The TAP_REFUSED branch writes the code to the trail.
What it does to the user: the caller gets false; whether he hears a sentence depends on the caller of tapIn, which is not in the supplied package. The gate's Touch.said/RouteTap.refused strings exist for exactly these codes and are not invoked here.
Smallest change: at each of these three returns, emit the sentence (Touch.said(...) for NO_SCREEN/NO_TARGET, RouteTap.refused(why) for the refusal) via Notice.result + Speak.say, matching the TAP_NOLOG branch. That is the smallest change that makes the "silent stop is not allowed" rule true on the real tap path.
Verdict: fail-closed on the boolean, user-silent on the sentence — close the sentence.

15. tapInBody — done = tapPoint(...) then SafeLog/Trail on done

File/line: WhatsAppStatusService.java, tapInBody, after the point tap.
Class: fail-closed. done is exactly tapPoint's Touch.RAN test; the log code is TAP_POINT vs TAP_POINT_FAILED and the trail says "مااتنفذتش". No path here turns a failed gesture into true.
What it does to the user: the log and trail agree with the gesture result.
Smallest change: none.
Verdict: correct as written.

16. Touch.decide / decidePoint — the before == null bypass of settledWith

File/line: Touch.java, decide: if (before != null && !now.settledWith(before)) return MOVING; (twice) and decidePoint's if (under == null) { if (!now.complete) return INCOMPLETE_SCREEN; ... }.
Class: fail-open by omission. A caller that passes before == null skips the settle check entirely. The gate's contract is "two reads", but the code lets one read stand in for two. decidePoint with under == null and now.complete returns OK (or NEEDS_CONFIRM) — a point over nothing on a complete screen is allowed to proceed to Live.tap, which will dispatch at the point and report RAN/CANCELLED/TIMEOUT honestly. So the dispatch result is honest, but the decision was made on one read.
What it does to the user: on a moving screen where the caller did not supply a prior read, the gate can approve a tap that a two-read gate would have refused as MOVING. The gesture result is still honest; the approval is weaker than documented.
Smallest change: at the call site, never pass before == null on the irreversible kinds (TAP, TAP_POINT, LONG_PRESS); or, if you want the gate to enforce it, add if (before == null && irreversible) return MOVING; at the top of decide/decidePoint. The latter is the smallest change that makes the documented two-read rule true in the gate itself.
Verdict: fail-open by omission — close at the gate.

17. SafetyGate.context — the flag-fill swallows nothing, but the flags are the only guard for R2/R3

File/line: SafetyGate.java, context.
Class: not a swallow; recorded here because risk() and refuse() depend on inConfirm/dismissable/destructiveContext being set. context is pure and has no catch. If a caller never calls context, all four flags stay false and the four R2/R3 rules never fire — the exact regression the class comment says was just fixed.
What it does to the user: a node that should be R3 becomes R1 and may be pressed.
Smallest change: not a swallow fix; the audit point is that context must be called on every node before refuse/risk. Confirm the call site (not in the package) does so; if not, that is the open failure.
Verdict: flag as a call-site obligation, not a swallow. The swallow audit cannot close it; it needs a grep of the callers.

18. RouteTap.decide — n == null and role null handling

File/line: RouteTap.java, decide: if (n == null) return "NO_NODE";, String r = role == null ? "" : role.trim();.
Class: fail-closed. Null node refuses; null role becomes "", which fails the NAV_ROLES loop and returns NOT_NAVIGATION.
What it does to the user: refused with RouteTap.refused's sentence.
Smallest change: none.
Verdict: correct as written.

19. Guards.mayAct / whyNot

File/line: Guards.java.
Class: no swallow; pure boolean. mayAct requires all three false; whyNot returns a stable code.
Verdict: correct as written; no exception path.

20. Touch.said — default branch

File/line: Touch.java, said: final return "مش هعملها";.
Class: fail-closed. An unknown reason code yields a generic stop sentence, never an empty string (which would mean "OK" to a caller that checks length() == 0). This is the right default.
Verdict: correct as written.

Summary table
#	Site	Class	User-visible effect	Smallest fix
1	tapInBody byId swallow	fail-closed (falls to walk)	none false	none
2	tapInBody role/cell walk (no catch)	uncaught throw	crash risk, not false success	out of scope
3	tapInBody bounds swallow before point tap	fail-closed	reports not-run	none
4	click() final swallow	fail-closed	reports not-run	none
5	tapPoint latch swallow	fail-closed (REFUSED init)	reports not-run	none
6	Live.tap dispatch swallow	fail-closed	reports refused	none
7	Live.tap timeout race	fail-closed	silence → TIMEOUT	none
8	Live.click root/lookup swallows	fail-closed	reports not-clicked	none
9	Live.read getChildCount/getChild swallows	fail-open on complete	a partial read looks complete	set complete = false in both catches
10	Live.node property swallows	fail-closed	unreadable prop → refuse	none
11	Live.node str() swallow	fail-open softly, caught by R2	unreadable → refused	none (keep R2 rule)
12	tapIn finally journal	fail-closed	journals "not done"	none
13	tapInBody budget refusal	fail-closed, user-silent	stops with no sentence	speak Budget.refusal
14	tapInBody NO_SCREEN/ABSENT/REFUSED	fail-closed, user-silent	returns false, no sentence	speak Touch.said/RouteTap.refused
15	tapInBody point-tap result	fail-closed	log/trail agree	none
16	Touch.decide/decidePoint before == null	fail-open by omission	one-read approval	if (before == null && irreversible) return MOVING;
17	SafetyGate.context call site	call-site obligation	flags may stay false	confirm context is called per node
18	RouteTap null node/role	fail-closed	refused	none
19	Guards	pure, no swallow	none	none
20	Touch.said default	fail-closed	generic stop sentence	none

The three findings that are genuinely open and on the user-visible path: #9 (complete flag lies on a partial read), #16 (before == null skips the settle check on irreversible taps), and #13/#14 (fail-closed booleans that stop without a sentence, against the gate's own "a silent stop is not allowed" rule). #9 and #16 are the ones where a failure can still reach him looking like an answer; #13/#14 are honesty-of-stop, not false success, but the gate's contract says they are defects too.
---
Numbered findings. "Line" is the line in the supplied source; where the supplied snippet is truncated at Trail.add(...) I say so and reason from what is shown.
---
File/line: WhatsAppStatusService.java, tapInBody, try { byId = root.findAccessibilityNodeInfosByViewId(full); } catch (Throwable ignored) { }
Class: fail-open, weakly. The swallow itself sets byId = null, idHits = 0. That does not silently succeed: it routes to Reading.decide(..., idHits=0, lastTapFailed) and then the full-tree walk, and if that finds nothing the method returns false with TAP_ABSENT. So the swallow is on the cheap path only, and failure of the cheap read degrades to the walk — not to success.
What it does to the user: nothing false. Worst case is a slower step and a logged READ code.
Smallest change: none required for correctness; if you want the fact recorded, change to catch (Throwable t) { SafeLog.add("READ", "ID_LOOKUP_THREW"); }. Not a robustness fix.
Verdict: correct as written (fail to the recovery path, not to success).
---
File/line: WhatsAppStatusService.java, tapInBody, in the role != null && cell != null block: n.getBoundsInScreen(r);, n.getClassName()..., n.getChild(i) — all un-try'd in the supplied snippet, but the surrounding method is inside the try/finally of tapIn, and the block has no per-call swallow. However the block itself is guarded by guard++ < 4000 and has no catch — an exception here would propagate out of tapInBody, be caught by tapIn's finally only (finally does not swallow), and surface as an uncaught throw from tapIn's caller. That is not a swallow, so it is out of scope for this row, but note: it is fail-closed by accident (exception escapes) rather than by design.
What it does to the user: a crash risk, not a false success.
Smallest change: none for this audit row; flag for a separate "uncaught throw on the tap path" item.
---
File/line: WhatsAppStatusService.java, tapInBody: try { target.getBoundsInScreen(r); } catch (Throwable ignored) { } immediately before if (r.width() > 0 && r.height() > 0).
Class: fail-closed, correctly. If bounds cannot be read, r stays the zero Rect, r.width() > 0 is false, the point tap is skipped, done stays false, and the caller logs TAP_POINT_FAILED / trail "الإيماءة مااتنفذتش". The failure becomes a reported non-tap, not a tap.
What it does to the user: he is told the gesture did not run.
Smallest change: none.
Verdict: correct as written. This is the model for the others.
---
File/line: WhatsAppStatusService.java, click(AccessibilityNodeInfo n): the final try { return n.performAction(ACTION_CLICK); } catch (Throwable t) { return false; }.
Class: fail-closed. A throw returns false, tapInBody sees !done, falls to the point tap, which itself returns only Touch.RAN.
What it does to the user: the node click is reported as not-done, which is the truth.
Smallest change: none.
Verdict: correct as written. (The loop above it, cur.isClickable() && cur.performAction(...), does not catch — a throw there escapes to tapIn's caller; see #2. Same category, not a swallow.)
---
File/line: WhatsAppStatusService.java, tapPoint: try { Live.tap(...); latch.await(GESTURE_TIMEOUT_MS + 500L, ...); } catch (Throwable ignored) { } then return result[0] == Touch.RAN;
Class: fail-closed by construction, but on a knife edge. result is initialised to Touch.REFUSED. If Live.tap throws before calling done, or await throws, result[0] stays REFUSED and the method returns false. It cannot return true on a swallow.
What it does to the user: a non-tap is reported as a non-tap.
Smallest change: none for the boolean. For honesty, log the swallow: catch (Throwable t) { SafeLog.add("ROUTE", "TAP_POINT_THREW"); } — but that is observability, not a correctness fix.
Verdict: correct as written. The initial value REFUSED is what makes it safe; do not "simplify" it to RAN or to a bare boolean.
---
File/line: Live.java, tap, around svc.dispatchGesture(...).
Class: fail-closed. sent = false → settle(..., REFUSED). The only way the callback returns RAN is onCompleted from the system.
What it does to the user: a refused dispatch is reported refused.
Smallest change: none.
Verdict: correct as written.
---
File/line: Live.java, tap: settled[] + settle() under synchronized.
Class: fail-closed. First writer wins; a late onCompleted after TIMEOUT is dropped, and a TIMEOUT after RAN is dropped. Silence becomes TIMEOUT, never RAN.
What it does to the user: a gesture the system did not confirm is reported as not-run.
Smallest change: none.
Verdict: correct as written. This is the "silence is not agreement" rule the class comment claims, and the code holds it.
---
File/line: Live.java, click: catch (Throwable t) { return Touch.NO_SCREEN; } and the outer catch (Throwable t) { return Touch.NO_TARGET; }.
Class: fail-closed. Both return non-success codes; neither returns Touch.OK. Touch.OK is returned only when performAction(ACTION_CLICK) itself returned true.
What it does to the user: not-clicked is reported not-clicked.
Smallest change: none.
Verdict: correct as written.
---
File/line: Live.java, read: catch (Throwable t) { return null; } on root; catch (Throwable ignored) { } on getChildCount; catch (Throwable ignored) { } on getChild; catch (Throwable ignored) { } on recycle.
Class: fail-closed, but with one soft spot. Root failure returns null → callers must treat null as "no screen". getChildCount swallow leaves kids = 0, so the walk silently stops descending that branch without setting complete = false. That is a real hole: a read that hit a throwing node returns a tree that looks complete but is not.
What it does to the user: a caller that trusts Screen.complete may conclude "the button is not there" from a branch that was never walked. That is exactly the class the Live comment says it exists to prevent.
Smallest change: in the getChildCount catch, set complete = false; before continuing. Same for the getChild catch — a child that cannot be fetched is an un-walked branch, so complete = false;. recycle swallows are fine as-is (they cannot change the answer).
Verdict: the getChildCount/getChild swallows are fail-open on the complete flag and should be closed; the recycle swallows are correct.
---
File/line: Live.java, node: six catch (Throwable ignored) { } blocks, each leaving the local at its default (Rect zero, false, false, …).
Class: fail-closed for the booleans, fail-open for visible. clickable/editable/enabled/password defaulting to false is conservative: the gate refuses. But visible defaults to false, and Touch.decide checks if (!target.visible) return NOT_VISIBLE; — so a node whose isVisibleToUser() throws is treated as not-visible and the tap is refused. That is fail-closed. Good.
What it does to the user: a property that cannot be read makes the gate refuse, with a sentence, not succeed.
Smallest change: none for correctness.
Verdict: correct as written. The conservative defaults are the safety.
---
File/line: Live.java, str: catch (Throwable t) { return ""; }.
Class: fail-open, softly. A node whose text cannot be read becomes a node with empty label/desc/id. SafetyGate.risk treats words.length() == 0 && id.length() == 0 as R2 ("an unidentified control"), and RouteTap.decide requires a NAV role and runs refuseConfirmed, which returns RISK_R2 — so an unreadable node is refused, not tapped. For the explorer path, risk returns R2 and refuse returns RISK_R2. So the empty-string degrade is caught downstream.
What it does to the user: an unreadable control is refused with a sentence.
Smallest change: none.
Verdict: correct as written because the downstream gate treats blank as R2. Do not relax that R2 rule.
---
File/line: WhatsAppStatusService.java, tapIn: boolean ok = false; try { ok = tapInBody(...); } finally { once.done(ok, ok ? "اتداس" : "ماداسش", ...); }
Class: fail-closed. If tapInBody throws, finally runs with ok = false, journals "ماداسش", and the exception then propagates. The journal never records a tap that did not happen.
What it does to the user: the tap is journalled as not-done, then the throw surfaces (see #2 — that is a separate crash concern, not a false success).
Smallest change: none for the journaling semantics.
Verdict: correct as written for the "did it happen" question.
---
File/line: WhatsAppStatusService.java, tapInBody: if (!Budget.live().allows(...)) { SafeLog.add("ROUTE","TAP_BUDGET"); Trail.add(...); return false; }
Class: fail-closed (returns false), but silent to the user: it logs and trails, and the caller tapIn returns false, but nothing in this branch calls Notice.result/Speak.say. Contrast tapIn's own TAP_NOLOG branch, which does speak.
What it does to the user: a budget-exhausted tap stops with a trail line but no sentence he hears. The gate's own rule (Touch.said: "a silent stop is not allowed") is violated on this path.
Smallest change: in this branch, before return false, do String said = Budget.live().refusal(Touch.TAP); Notice.result(said); Speak.say(this, said); (the refusal(...) string is already fetched for the trail).
Verdict: fail-closed but user-silent — close it with the sentence.
---
File/line: WhatsAppStatusService.java, tapInBody: if (root == null) { ... return false; }, if (target == null) { ... return false; }, if (why.length() > 0) { ... return false; }
Class: fail-closed — returns false, journals, trails. The TAP_REFUSED branch writes the code to the trail.
What it does to the user: the caller gets false; whether he hears a sentence depends on the caller of tapIn, which is not in the supplied package. The gate's Touch.said/RouteTap.refused strings exist for exactly these codes and are not invoked here.
Smallest change: at each of these three returns, emit the sentence (Touch.said(...) for NO_SCREEN/NO_TARGET, RouteTap.refused(why) for the refusal) via Notice.result + Speak.say, matching the TAP_NOLOG branch. That is the smallest change that makes the "silent stop is not allowed" rule true on the real tap path.
Verdict: fail-closed on the boolean, user-silent on the sentence — close the sentence.
---
File/line: WhatsAppStatusService.java, tapInBody, after the point tap.
Class: fail-closed. done is exactly tapPoint's Touch.RAN test; the log code is TAP_POINT vs TAP_POINT_FAILED and the trail says "مااتنفذتش". No path here turns a failed gesture into true.
What it does to the user: the log and trail agree with the gesture result.
Smallest change: none.
Verdict: correct as written.
---
File/line: Touch.java, decide: if (before != null && !now.settledWith(before)) return MOVING; (twice) and decidePoint's if (under == null) { if (!now.complete) return INCOMPLETE_SCREEN; ... }.
Class: fail-open by omission. A caller that passes before == null skips the settle check entirely. The gate's contract is "two reads", but the code lets one read stand in for two. decidePoint with under == null and now.complete returns OK (or NEEDS_CONFIRM) — a point over nothing on a complete screen is allowed to proceed to Live.tap, which will dispatch at the point and report RAN/CANCELLED/TIMEOUT honestly. So the dispatch result is honest, but the decision was made on one read.
What it does to the user: on a moving screen where the caller did not supply a prior read, the gate can approve a tap that a two-read gate would have refused as MOVING. The gesture result is still honest; the approval is weaker than documented.
Smallest change: at the call site, never pass before == null on the irreversible kinds (TAP, TAP_POINT, LONG_PRESS); or, if you want the gate to enforce it, add if (before == null && irreversible) return MOVING; at the top of decide/decidePoint. The latter is the smallest change that makes the documented two-read rule true in the gate itself.
Verdict: fail-open by omission — close at the gate.
---
File/line: SafetyGate.java, context.
Class: not a swallow; recorded here because risk() and refuse() depend on inConfirm/dismissable/destructiveContext being set. context is pure and has no catch. If a caller never calls context, all four flags stay false and the four R2/R3 rules never fire — the exact regression the class comment says was just fixed.
What it does to the user: a node that should be R3 becomes R1 and may be pressed.
Smallest change: not a swallow fix; the audit point is that context must be called on every node before refuse/risk. Confirm the call site (not in the package) does so; if not, that is the open failure.
Verdict: flag as a call-site obligation, not a swallow. The swallow audit cannot close it; it needs a grep of the callers.
---
File/line: RouteTap.java, decide: if (n == null) return "NO_NODE";, String r = role == null ? "" : role.trim();.
Class: fail-closed. Null node refuses; null role becomes "", which fails the NAV_ROLES loop and returns NOT_NAVIGATION.
What it does to the user: refused with RouteTap.refused's sentence.
Smallest change: none.
Verdict: correct as written.
---
File/line: Guards.java.
Class: no swallow; pure boolean. mayAct requires all three false; whyNot returns a stable code.
Verdict: correct as written; no exception path.
---
File/line: Touch.java, said: final return "مش هعملها";.
Class: fail-closed. An unknown reason code yields a generic stop sentence, never an empty string (which would mean "OK" to a caller that checks length() == 0). This is the right default.
Verdict: correct as written.
---
The three findings that are genuinely open and on the user-visible path: #9 (complete flag lies on a partial read), #16 (before == null skips the settle check on irreversible taps), and #13/#14 (fail-closed booleans that stop without a sentence, against the gate's own "a silent stop is not allowed" rule). #9 and #16 are the ones where a failure can still reach him looking like an answer; #13/#14 are honesty-of-stop, not false success, but the gate's contract says they are defects too.