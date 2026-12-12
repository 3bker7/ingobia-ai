# How the app drives another app: two rules from Ahmed, 12 December 2026

Recorded from his words as relayed, before any of it is built. Nothing here is implemented yet beyond what the
note at the end of each rule says is already true.

## Rule 1: it emulates the device, at a person's pace

His comparison: he uses the phone like a person. Open, wait, scroll, read, tap. Not a burst of taps back to back,
and not a script hammering the screen as fast as the machine can go.

What that means in code:

- Every step is: look at the screen, decide the one thing this screen allows, act, then a short natural pause
  before the next look. Never two presses in one tick.
- The pause is deliberate and **named and configurable**, not whatever latency happens to fall out. It should read
  as a person using a phone: long enough to be a person, short enough not to be an artificial delay everywhere.
- It is the step-to-step pacing that is human, not a blanket slowdown. Nothing here is a reason to make the app
  slower than it needs to be.

Already true: the status and message flows act one step per tick, and the gap comes from `Pace.next` in
`Pace.java` rather than a hardcoded sleep. What is missing is a named, configurable step pace that is documented
as a human pace instead of an adaptive timeout.

## Rule 2: read a little when confident, read everything when lost

This one changes rule 1's reading half. He does not want the whole screen read before every tap while the app is
sure of the path. His comparison: he scrolls Facebook on autopilot and jumps between places in the same second.
The full read is what a person does when something looks wrong.

So the reading is confidence-gated, the same shape as the retrieval rings in the text engine:

1. **Confident on the path.** Move on the cheap signal: the node we expected, in the app we expected. No full tree
   read. Keep the human pace.
2. **A check fails** (the expected node is missing, the app in front is not the one expected, the screen does not
   match what the step expected). Stop. Read the whole screen. Re-plan from what is actually there.

What that means in code:

- The confidence condition is explicit and named, not implied by a code path. It is the thing that decides cheap
  look versus full read.
- The full read is the **recovery path**, never the default.
- This is the same idea as the declared budget applied to reading: the budget tracks declared steps, this tracks
  how much of the screen is read and why.

Already true: both flows read the active window on every tick and walk the tree to find their target. That is the
"read everything always" behaviour this rule replaces. Nothing of rule 2 is implemented yet.

## Where this will land

- `WhatsAppStatusService.step()` / `stepMessage()`: the per-tick reads, which are the hot path today.
- The explorer and the learned routes (`walkTick`): the same cheap-first shape, with the full read as recovery.
- `Pace.java`: the named step pace from rule 1, with the number in one place so it can be changed without
  hunting through the flows.
- A test that pins the gate: a confident step must not walk the tree, and a failed check must. That test is the
  thing that keeps rule 2 from quietly reverting to reading everything.
