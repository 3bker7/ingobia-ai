# Two brains, one set of hands

The owner's rule, 12 December 2026, in his words:

> الاولوية بيستخدم موديل الي احنا مدربية لو عايز بقا يستخدم api زي Gemini بيتحول العقل الى جميني بعيد ال
> موديل انجوبيا بتاعنا بس بياخد نفس القدرات الحركية ف تليفون

Read as four checkable sentences:

1. The default brain is our own trained model, on the phone, with no network.
2. A cloud brain (Gemini or another API) is an option, and our model stays installed when it is on.
3. Whichever brain answers, the phone's hands are the same: the same commands, the same actions, the same
   code path. A cloud brain may not reach an action the local one cannot, and may not skip a confirmation.
4. Turning it back, or losing the network, returns to the local brain with nothing to set up again.
5. The app says which brain answered.

This file records what the code does today against each of those, so the gap cannot be lost between rows.

## Where the brain is chosen

`Route.pick(switchedOn, keySaved, online)` returns `Route.LOCAL` or `Route.CLOUD`. It is the only place the
choice is made, and it needs all three facts: his switch, a saved key, and a live network. Any one of them
missing means local. `test/CloudOffTest` holds the truth table.

## Where each brain's answer goes

Local brain: `BrainRun.ask` → `Brain` (our model through `TrainedPath`) → `Plan` of `Action`s →
`PlanRun`. One step that `Brain.needsConfirm(verb)` says is harmless runs directly; anything else goes to the
`PlanRun.show` confirmation screen, and `ConfirmPlan` is what calls `PlanRun.run`.

Cloud brain: `RouteAsk` → `RoutePlan` (a list of `RoutePlan.Step`: a view id, a role, a cell, and what the
screen is expected to show) → the `ConfirmRoute` screen → `svc.tapIn(...)` → `RouteTap` / `RouteGate`.

Shared, and this is the part that already satisfies sentence 3 for commands:

- The confirmation is decided by the verb alone. `Brain.needsConfirm` takes one argument, a verb, and cannot
  see which brain produced it.
- There is one executor per kind of action. `PlanRun.run` is called from exactly two places, `ConfirmPlan`
  (his press) and `BrainRun` (a single step that needs no confirmation). `tapIn` is called from exactly one
  place, `ConfirmRoute`, after his press.
- `Route.line(path, provider)` puts «فهمت محلي» or «فهمت بالموديل (اسم المزوّد)» on the screen, so sentence 5
  is already true, in his language, on both paths.

## The gap, stated plainly

The two brains do not produce the same *kind* of action. The local brain produces commands (`Action`:
CALL, OPEN, STATUS, SEND, PUBLISH_POST, SEARCH, ASK, SAY). Only the cloud brain produces a tap route, so
with no model and no key the app cannot plan taps inside an app at all: `RouteAsk` answers «مفيش موديل متظبط»
or «مفيش مفتاح».

So today a cloud brain does reach a hand the local brain cannot: tapping through a screen it has not walked
before. That is what sentence 3 forbids, and it is the defect to fix.

The pieces of the local answer are already in the tree and wired to nothing: `Navigate.next(AppMap, pkg,
signature, wanted, said)` decides the next tap from the map the app built (`MapBuild`, `Walk` are in use;
`Navigate`, `Paths`, `Registry` have no caller). Wiring them means the phone can plan a route it has walked
before with no model, and a model is needed only for a screen it has never seen.

Until that lands, the honest description of the app is: one set of hands for commands under either brain, and
tapping only with a model. The plan row says the same thing in his words.

## The fix, in pieces

What is already on the phone, so the local brain has something to plan from:

- `Compose` holds a flow the phone has run cleanly: a confirmed route, a proved result, nothing asked or
  corrected along the way. `ListeningService.statusResult` (ListeningService.java:869) records one as
  `{"OPEN com.whatsapp", "TAP status", "TYPE text", "TAP send"}`. It is written and never read back.
- `RouteState` holds, per package and goal, whether the route is PROPOSED, OBSERVED or CONFIRMED (three
  sessions, an app update drops it back), and `RouteState.mayAct(state, userConfirmed)` already says a route
  may act only with his press.
- `MapBuild` and `Walk` build and use a map of a screen's labels; `Navigate.next(map, pkg, signature, wanted,
  said)` decides the next tap from it. `Navigate`, `Paths` and `Registry` have no caller.

Slice 1, the one that closes the rule: when the brain is local (his switch off, no key, or no network) and the
goal's route is CONFIRMED with a recorded `Compose` skill, turn that skill into a `RoutePlan` by resolving each
label through `Navigate.next` over the map, and hand it to `ConfirmRoute`. Same confirmation screen, same
`tapIn`, same gate; the only change is who produced the steps. A goal the phone has never walked keeps
answering «مفيش موديل متظبط», which is honest: nothing has been learned to repeat.

Slice 2: when a step's label is not in the map, ask the cloud brain for that step only, and say on screen that
the step came from the model.

The test for slice 1, and the reason it is worth writing: with no model and no key, a CONFIRMED goal reaches
the confirmation screen, and a goal that was never walked still refuses in plain words. Today the first half
of that is false, which is the defect.

## What the first sitting at slice 1 found

Three blockers, each in a file, each small enough to fix on purpose rather than by widening something else.

1. A plan cannot yet carry a step the phone resolves itself. `RoutePlan.decode` refuses any step whose
   expectation is not "this id is there" or "this id is gone" (`RoutePlan.checkable`, RoutePlan.java:203), and
   `RoutePlan.parse` holds the same rule. A local step's promise is "the screen changed", which is not an id.
2. That promise cannot be checked as the code stands, because `Expect.check(Skel after)` (Expect.java:72) is
   given the screen after the tap and nothing else. `RouteRun.walk(plan, afterScreens)` has the same shape. So
   "the screen changed" needs `Expect` and `walk` to see the screen before the tap too.
3. The local planner has to run while it walks, not before. `Navigate.next(map, pkg, signature, wanted, said)`
   (Navigate.java:27) needs the signature of the screen in front, and that only exists at run time. So the
   local slice is not "build a RoutePlan, then run it": it is a walk loop that asks Navigate for one move at a
   time, taps through the same `tapIn` gate, and stops on the same refusal sentences.

What that changes about the plan: slice 1 is three pieces, in this order - teach `Expect` a "the screen changed"
promise and give `check` and `walk` the screen before the tap; let `RoutePlan` carry such a step; then the walk
loop over `Navigate.next`, wired where `RouteAsk` refuses today (ListeningService.java:1021), so the refusal
path consults the phone before it tells him there is no model.
