# Route knowledge: how a posting route is represented, and why the gate still decides

Grounded in the shipped code at 5.35 (commit 4fad10e): RoutePlan.java, RouteGate.java, SafetyGate.java,
RouteTap.java, RouteSession.java.

## What a route is
A route is a JSON plan for one app package, at most 8 steps (RoutePlan.MAX_STEPS). Each step carries exactly
seven allowed keys and nothing else:
  tap_id, tap_role, tap_cell        what to press (an id tail, or a role plus a cell, never both empty)
  expect_id, expect_role, expect_gone  what the screen must show after the press
  why                               his sentence, the human reason for the step
The parser refuses the whole plan for any key outside those seven, and for the six that would ask the app to
trust a model's word: learn, remember, save_route, state, trust, auto_run. A plan is a proposal object: it has
no method that writes route state, so a model's answer cannot teach the app anything by itself.

## Where the knowledge lives
Two stores, both structural, both on the device:
  1. The explored map: package + screen signature -> the nodes seen on that screen (id tail, role, cell,
     label). This is what a plan's tap_id is validated against.
  2. The learned routes: a route is recorded only after a run in which every expectation was met, keyed by
     (package, start screen signature, goal). A failed or cancelled run records nothing.
Neither store holds message text, contact names or post content. The log the owner reads is the masked form
(LogMask.java), which is also the only form that may leave the phone for training.

## How the model proposes without acting
utterance -> (model) intent + package -> (app) the route store or the explorer proposes a plan
-> RoutePlan.parse refuses a malformed plan -> SafetyGate.refuse(expectedPkg, foregroundPkg, systemWindow,
node) on the exact node about to be pressed -> his confirmation screen, which prints his sentence and under it
the human label and id of the target -> his press -> RouteTap presses once.
A CONFIRMED route still asks on every walk, and the session token is real, so three times in one sitting is not
three sessions.

## Why the gate is not optional
The model is a 98 KB linear classifier. It cannot see the screen, cannot know which package is in front, and
has no notion of a destructive node. Everything that makes a press safe lives in the gate, the package check,
the navigation allowlist and his press. The model narrows what to propose; it never widens what may be pressed.

## How his own routes become training data without leaking his content
  - Only masked log lines are exported (names, numbers and bodies already masked by LogMask).
  - The route side trains on structure: package, screen signature, node id tails, roles, and whether the
    expectation was met. No text of any post, message or contact.
  - The language side trains on the masked utterance plus the intent the app acted on, and only when he has
    not opted out. A refusal trains nothing.
  - The export is a file he can inspect and delete, and it never leaves the phone except as a bundle he
    chooses to share.
