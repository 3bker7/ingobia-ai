# Four ideas from route-learning research, and what we take from each

13 December 2026. The research is clear about the headline: every project that learns routes needs a large model
at run time, and this app cannot carry one. What is worth taking is four ideas, written in our own code, with no
dependency taken from any of them.

Licences were checked, and they matter because a copy of the wrong file is a legal problem, not a style problem:
MobiAgent and AgentRR are Apache-2.0, OpenAdapt is MIT, AutoDroid and AppAgent are MIT, DroidBot is MIT, and
mobilerun-portal is AGPL, which is off limits even to copy from. Nothing here is imported, linked or vendored.
Only the ideas are taken.

## 1. A write-ahead log around a consequential action

The one that can hurt him. Android can kill the service between his press and the send. Today there is no answer:
the action is either lost, or done twice when the service comes back and he presses again.

Record the intent to act before acting, verify it after, and when the evidence is missing, stop and ask. A
consequential action gets a record with what was about to happen, the moment it started, and what was seen
afterwards. An action with a record and no evidence of completion is not retried silently; it is a question.

## 2. A better deterministic matcher

Five rules, each closing something the current matcher does worse:

1. Label precedence instead of joining text and description into one string, so a button's own words win.
2. Check actionability first, then match the label: a label on something that cannot be pressed is not a target.
3. Use the resource id as a stable second key, so a route survives an app update that moves things around.
4. One Arabic normalizer shared by speech and by the tree's labels, not two that drift apart.
5. Score, then refuse: on a tie, ask a two-option question instead of picking.

## 3. A staleness rule that does not lean on a confirmation count

Key a route by package, versionCode and the screen signature it was learned on. The signature is a normalized set
of actionable nodes with volatile text masked, compared by overlap rather than equality, so a clock or a counter
changing does not invalidate a route and a genuinely different screen does. Each step is verified by its own
evidence and asked about when unverified. Confidence is complete clean replays: down on any unverified step, zero
on a version change or a correction, and acting only at two clean runs, always with his press.

## 4. The recorded-route shape

A route as an action tree with a step machine that has four outcomes: matched intermediate, matched second-to-last,
matched last, no match. One mismatch abandons the route instead of drifting through the rest of it.

## What this is not

Not a dependency, not a vendored file, not a port. Four shapes written here, in this codebase's own idiom, each
with its own test when it is built.
