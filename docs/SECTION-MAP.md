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

---

# Second half, 23 December 2026: the map as data, before any path runs

Main's direction: build the per-app map the way the rest went — **the map first as data**, then the path spoken back
in his words before it runs, then the person as a target inside a section. First apps Instagram, Facebook and
WhatsApp until Ahmed says otherwise; the section vocabulary is the one already shipped (story, post, chat, comment,
reels, profile, search, …).

This is the shape. No code is written against it yet, and the one thing it needs a decision on is marked.

## The tension, named first

The first half of this file says a route per app is **learned, not written down**, because a hard-coded guess per app
is the thing that breaks when the app moves a button. Main's direction says the map is data. Both are right if the
word "map" is split:

| what | written or learned | why |
| --- | --- | --- |
| which sections exist at all | **written** (`assets/sections.tsv`, shipped) | a closed vocabulary is what keeps «ستوري» from meaning five things |
| what each app *calls* a section | **written** (`assets/app-sections.tsv`, new) | «الحالة» in WhatsApp is not «الستوري» in Instagram, and that is a fact about the apps, not a guess about a screen |
| which taps reach the section | **learned** (the route record, as designed above) | this is the part that moves between versions and vendors |
| who the person is | **resolved at run time** (`Targets`, shipped) | a name is the address book's, never a list written here |

So the data file holds **names and anchors**, never a tap sequence. If a row ever needs "tap the third button",
that row belongs in the learned record instead, and the file's own check should refuse it.

## The data file

`assets/app-sections.tsv`, one row per app and section:

```
pkg            section    arabic-words-in-this-app                  anchor            note
com.instagram  story      ستوري,الستوري,قصتك,القصص                 الحلقات           the ring row at the top of the home screen
com.instagram  profile    بروفايل,البروفايل,حسابي                   الملف الشخصي
com.whatsapp   status     الحالة,حالاتي,ستوري                       الحالات           WhatsApp calls a story a status
com.facebook   story      ستوري,القصص                              القصص
```

Rules the loader and its test must hold:

1. **A word in this file must also be in `sections.tsv` for that section**, or be a name that app alone uses — and
   if it is app-only, the row says so. A word that belongs to two sections in the same app is a defect, and the test
   fails on it, exactly as `Sections.clashes()` does for the vocabulary.
2. **No tap sequence, no coordinates, no resource ids.** The file is about names. The check fails a row that looks
   like a route.
3. **An app with no row is not an app with no sections**: it falls back to the vocabulary's own words, and the app
   says what it is looking for instead of guessing.

## The path, spoken back before it runs

«افتح ستوري عمر على الانستجرام» becomes, before anything moves:

> «هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟»

The line names the app, the section and the person, in his words, and it is a question. Two things it must never do:
say a path it is not sure of as if it were sure, and run before the yes.

## The person inside the section

A person is a target inside a section, not a second map: the section tells the app where it is going, `Targets` tells
it whose. One match confirms by name, several ask which, none says what it could not find and asks what he calls them
— the same rhythm the trade-name call already uses.

## The failure rule

**A wrong turn inside an app is worse than asking, because he cannot see the screen to tell.** So:

- a section that was never learned, or whose anchor is not on the screen, produces a sentence, not a press;
- a route whose signature no longer matches is refused and re-learned, never pressed through;
- a step that cannot be verified is asked about, not assumed.

## The decision this needs before code

The file above can be written for the three apps from public knowledge of their Arabic interfaces, and every row of
it is a claim about a screen **nobody here has seen on his phone**. Two ways to go:

1. **Write the three apps' rows now, from the vocabulary and what is publicly known**, and mark every row
   `unverified` until his phone confirms it. Fast, and the app can already speak the path back; the risk is that a
   written word is wrong for his version and the app confidently opens the wrong place.
2. **Write the vocabulary-level rows now (no app-specific names), and fill the app rows from his phone** with the
   same five-question discipline as section ٥ of `DEVICE-CHECKS.md`. Slower, and nothing in the file is a guess.

I recommend **2 for the names, 1 for the shape**: the file, the loader and the check land now with the vocabulary's
own words; the app-specific words arrive from his phone, one app at a time, as device checks. That keeps the rule
this file was written for — nothing recorded from a screen that was not seen.
