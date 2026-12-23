# Scope: sending a voice note

Written 23 December 2026, before any code, on main's instruction: «ابعت سجل صوت لبابا» is the capability that fits the
person this app is for — someone who does not type, sending a message the way he actually talks. This is a scope, not
a plan to start building. The last section says what has to be true before it is worth building at all.

## What he says

| sentence | what it means | what the app must do |
| --- | --- | --- |
| «ابعت سجل صوت لبابا» | record now, send it to بابا | start recording, then the confirm-and-send flow below |
| «سجل صوت وابعته لبابا» | the same, in his other word order | the same |
| «ابعت فويس لماما» | a voice note to ماما | the same |
| «سجل صوت» | record, but he did not say who to | record, then ask who |
| «ابعت صوتي لماما» | ambiguous: his voice, or his opinion | ask once: «تسجيل صوتي ولا رسالة؟» |

Two rules from the rest of the app carry over unchanged: a message never leaves without the plan screen naming the
person and what will be sent, and a send that cannot be proven says so instead of claiming it left.

## The flow, and where each step can fail

1. **Record.** The app already has a microphone path (`Recorder`, 16 kHz mono PCM16, for the on-device engine), but
   WhatsApp does not take raw PCM: it takes an encoded file (OGG/Opus or AAC/M4A). So this step is new code: record
   through `MediaRecorder` (or encode the PCM), write to a file in the app's own cache, and stop on a limit.
   **Fails as:** no permission, another app holding the microphone, a recording of zero bytes, a file the app cannot
   read back.
2. **Confirm.** «هبعت لـبابا تسجيل صوتي، ٧ ثواني. أبعته؟» — one yes, and the yes is explicit (the same `Yes.commit`
   rule as text messages: «تمام» is not a yes). **Fails as:** nothing; this step is ours.
3. **Attach.** WhatsApp's paperclip (or the mic-hold for a true voice note) — see the fork below.
4. **Send.** Tap send, then prove it left: the message appears in the chat with its own tick state. **Fails as:** the
   send button not found, the file rejected, the chat opened but the message still in the box.

## The fork that decides the whole scope

There are two different things called "a voice note", and they are not the same to the person receiving it:

- **(A) An audio file shared into WhatsApp.** `ACTION_SEND` with an `audio/*` Uri. WhatsApp opens its own contact
  picker, he picks بابا, and the file goes as an attachment — a playable audio message with a file name, not the
  round-mic voice note. **The picker is a screen the app cannot fill in for him**, which breaks the rule that the app
  names the person before anything leaves.
- **(B) A real WhatsApp voice note.** The app drives the chat screen: paperclip → «Audio» → pick the file → send, or
  the mic-hold in the composer. This is the thing he means when he says «سجل صوت», and it is the thing that shows up
  as a voice note. It is also the fragile one: the attach sheet, the file picker and the composer differ across
  WhatsApp versions and across Samsung/Xiaomi/Oppo builds of Android.

**(B) is the only one worth building for him**, and it is the one no simulator can settle. That is the honest finding
of this scope.

## What can be built and tested off the phone

- the reading: the sentence shapes above, and the ambiguity question;
- the confirmation line, in his words, with the person and the length in it;
- the limits: a maximum length (60 seconds, matching what WhatsApp itself allows as a voice note), a minimum (under
  about half a second is a mis-tap, not a message), and the sentence for each;
- the file rules: written inside the app's cache, one file per recording, deleted after a confirmed send and after a
  refusal, never left behind on a failed send;
- the refusal paths: no permission, microphone busy, zero bytes, too long, too short;
- the "I could not prove it left" wording, which must never claim the message was sent.

All of that is pure and belongs in the suite with the same both-ends discipline as the rest: a real recording is a
send, a tap that recorded nothing is a question, and a refusal sends nothing.

## What needs his phone, and cannot be measured here

1. **The attach sheet.** Where the paperclip is, what it is called, and whether «Audio» or «Document» is the entry that
   accepts an OGG file in his WhatsApp version.
2. **The voice-note tab** in the attach sheet, and whether it exists in his version at all.
3. **The composer's mic button** and whether holding it is drivable from the app.
4. **The file picker**: whether it opens the app's own cache file directly, and what it calls the file on screen.
5. **The send proof**: which screen state means the voice note actually left (a sent bubble with a tick), and whether
   that state is readable from the app on his phone.

These are the checks that belong in `docs/DEVICE-CHECKS.md` as section ٥ before the build, not after it. If (1), (3)
and (5) cannot be answered from his phone, the capability cannot be driven reliably and the honest product is the
refusal it already gives.

## Staging, if main says go

- **Stage 1 (buildable now, testable off the phone):** reading, confirmation, recording, limits, file lifetime, and
  the refusal paths. At the end of stage 1 the app can record a voice note and say «سجلت ٧ ثواني. مش قادر أبعتها لوحدي
  من غير ما أشوف شاشة واتساب عندك» — useful on its own, and true.
- **Stage 2 (needs his phone):** the attach flow, driven and proven, with the device checks answered first.
- Nothing in stage 1 pretends to be stage 2. A voice note that claims to have been sent and did not is worse than no
  voice note at all.

## What this scope does not cover

Photo, location, contact card and link sends stay as the honest "I can't do that" answers. One capability built well
beats five half-paths, and this is the one that changes what the app is for.
