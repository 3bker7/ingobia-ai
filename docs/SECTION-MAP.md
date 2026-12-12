# The app-internal map: a section vocabulary, and how a section's place is learned

First half, 12 December 2026. What exists after this commit, and what does not.

## What exists

`assets/sections.tsv` and `Sections`: a closed vocabulary of the places inside an app — status, post, chat, comment,
search, profile, settings, notifications, feed, group, call, camera, reels, video, message — each with the Arabic
names he actually uses, the English ones, whether it is a place inside an app or the app itself, and a line saying
what it means.

The vocabulary is a table, not a guess in code. A word that belongs to two sections is a defect in the table and
`Sections.clashes()` says so; `SectionsTest` fails on it. A word that is not in the table resolves to nothing rather
than to the nearest thing.

## What does not exist yet

Where a section lives on a particular app's screen. That is learned, not written down per app, because a
hard-coded guess per app is exactly the thing that breaks when an app moves a button.

## The design for the learned part

1. **One record per app and section**: `pkg`, `section`, the route to it as a list of steps, the screen signature
   each step was observed on, the digest of the screen the section was found on, and when it was last confirmed.
2. **Learned by walking, not by being told**: the existing explorer already presses only what the safety gate
   allows and records what it saw. A walk that ends on a screen whose anchors match the section's own words (a
   composer for a status, a comment box under a post) is a success; anything else is not recorded.
3. **Confirmed before trusted**: a route is `OBSERVED` until it has run clean twice, then `CONFIRMED`. A route
   whose signature no longer matches on arrival is refused and re-learned, never pressed through.
4. **Reading is confidence-gated** (`Reading`): a known route moves on the id while the app in front is the one the
   route was learned for, and falls back to a full screen read the moment anything disagrees.
5. **A person is a target inside a section, not a separate map**: «ابعت لفلان ستوري» is the section plus the contact
   resolution that already exists (`Targets`), in that order, with the confirmation naming both.
6. **Nothing is stored from a screen that was not allowed**: passwords are dropped before anything is recorded, and
   a screen that could not be read is not a screen that was learned.

## The first test for the learned part, when it exists

A route recorded for one app must not be used for another; a route whose signature changed must be refused rather
than pressed; and a section that was never learned must produce a sentence, not a guess.
