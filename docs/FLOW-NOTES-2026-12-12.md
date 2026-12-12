# Flow notes from video sources: what was observed, what was rejected, and what is still empty

Dated 2026-12-12. Seventh document in the family. This is the notes pipeline, not a data pipeline: facts about a
user interface, written in our own words, with the source named, marked unverified, with no taps and no
transcripts.

The line stays where it was drawn: **LICENCE-OR-NO-DATA**. No audio kept, no transcript made, no text copied from
a video or a description. What we record is what the screen does, which is not owned by whoever filmed it; their
words, their script and their audio are, and none of those are used.

## What was actually watched

Two Arabic videos on the WhatsApp status flow, both opened and sampled frame by frame today:

| source | channel | published | length | what it actually contains |
| --- | --- | --- | --- | --- |
| «كيفية نشر فيديو أو صورة في حالة الواتساب 2027» — youtube.com/watch?v=Lin3arS4C_M | Yass Tech (6.49k subs) | about 3 weeks before 12 Dec 2026 | 0:19 | A static graphic with a stock phone image and a caption that changes per step. **No screen recording.** The only usable content is the phone image itself |
| «كيفية نشر فيديو على حالة الواتساب» — youtube.com/watch?v=4hU4Sf5ewHk | كيف تاك (82.4k subs) | about 2 years before 12 Dec 2026 | 0:25 | A presenter on camera with a phone mockup beside her. The mockup does show a real WhatsApp screen for a few seconds |

**That is the finding of this pass, and it is worth writing down before the notes:** the Arabic material on this
subject is largely narration over mockups or static graphics. A twenty-second narrated clip cannot establish a
multi-screen sequence, and a note built from one would be a paraphrase of the presenter's script rather than a
description of the screen. Per the rule, those are dropped rather than paraphrased.

## The notes that survived

**Note 1 — WhatsApp, the tab structure of the home screen.**
*Source:* the mockup visible in the second video above, at about 18 seconds.
*What is visible:* three bottom tabs in Arabic — الدردشات (chats), المستجدات (updates), المكالمات (calls) — with
the updates tab second, and the app bar carrying search and a camera control.
*App version:* not visible in the frame. *Date of observation:* 12 December 2026.
*State:* NOTE, unverified, no taps. *What it licenses:* the claim that the updates surface is a bottom tab
labelled المستجدات, which is what our app dictionary needs in order to name it.
*What it does not license:* any claim about the order of screens after that, or about a build newer than the
one in the frame.

**Note 2 — WhatsApp, the entry row for a status.**
*Source:* the stock phone image in the first video above, at about 3 seconds, corroborated by the mockup in the
second video.
*What is visible:* the top row of the updates surface is a status entry for the owner of the phone, labelled in
English in both frames ("My status", with a line inviting a tap to add), with a camera affordance.
*App version:* not visible. *Date of observation:* 12 December 2026.
*State:* NOTE, unverified, no taps. *What it licenses:* that the first row of the updates surface is the entry
point for posting, and that it is the first row rather than a button in the app bar.
*What it does not license:* whether the Arabic build labels it «حالتي» or something else — both frames are
English builds, so the Arabic label is unobserved and must not be filled in.

## What cannot go into the route format, and why that is correct

The template file holds routes as plans with seven keys per step, and a step with no id and no "must disappear"
condition is refused outright (that is S5 in the audit). A shape — roles and reasons only, no ids, no
expectations — therefore **cannot be a plan**, and it must not be forced into one.

So the shape layer is stored as notes keyed to (package, goal), with roles and reasons, marked unverified. The
explorer converts a note into a candidate plan on the device, and the plan becomes a route only after a run in
which every expectation was met. That ordering is the whole safety story: a note is a hypothesis, a plan is a
proposal, a route is knowledge earned on the phone.

Shape rows, in the form the template file can hold them (source column included; no taps; state NOTE):

| package | goal | step | role only | why (his sentence) | source | state |
| --- | --- | --- | --- | --- | --- | --- |
| com.whatsapp | post a status | 1 | NAVIGATION, bottom tab labelled المستجدات | «انشر حالة» | video 4hU4Sf5ewHk, mockup at 18s, 12 Dec 2026 | NOTE, unverified |
| com.whatsapp | post a status | 2 | BUTTON, first row of the updates surface, camera affordance | «انشر حالة» | videos Lin3arS4C_M at 3s and 4hU4Sf5ewHk | NOTE, unverified |
| com.whatsapp | post a status | 3 | UNKNOWN — the picker surface was never shown | «انشر حالة» | none | empty |

## Counts, as asked

* **Flows that gained a shape this way: 1, and only partly.** WhatsApp status: two of its steps have an observed
  role and label surface, the third is empty because no frame showed the picker.
* **Flows still empty: 4.**
  * Facebook post from the phone — the Arabic results I sampled were about paid ads, not the basic post flow.
  * Sending a photo to a contact on WhatsApp — no frame showed the attachment sheet or the send preview.
  * Adding a note (Samsung Notes) — the results were vendor support pages and text articles, no video with a
    visible screen sequence.
  * The remainder of the status flow itself (choosing the photo, the preview, the audience control, the final
    send), which no sampled frame showed.
* **Sources rejected: 2 videos, and about a dozen search results.** Rejected for one of two reasons, both
  recorded: narrated mockup with no screen sequence, or a topic that was advertising rather than the flow.

## What would actually fill the empty flows

1. **His own phone.** A screen recording he makes himself is the cleanest source there is: his build, his Arabic
   labels, his version, and his own consent. One recording per flow is worth more than ten videos, and it is the
   only source that also tells us the labels his phone actually uses.
2. **The vendors' own documentation.** WhatsApp's help centre and Samsung's support pages describe the flow
   steps in text, are dated, and are published by the party that owns the interface. Reading them and writing our
   own description of the screen is a cleaner route than any video, and it is the next pass I would run if he
   wants these filled without waiting for a recording.
3. **Our own explorer.** On a device, the explorer can walk the flow itself and record the roles and signatures,
   which produces a candidate plan rather than a note. That is the intended path; the notes only save it from
   searching blind.

## Second pass — the vendors' own documentation

Read today. These are published by whoever owns the interface, which makes them the cleanest source short of his
own recordings. Descriptions below are ours; nothing is quoted.

### WhatsApp, posting a status — **shape gained, 4 steps**

*Source:* WhatsApp Help Center, "How to create and share a status", Android version, fetched 12 December 2026.
The page shows no publication or update date.

| # | what the person does | role it implies | why (his sentence) |
| --- | --- | --- | --- |
| 1 | opens the Updates surface from the bottom tabs | NAVIGATION, tab labelled المستجدات | «انشر حالة» |
| 2 | taps the compose control: a pencil for a text status, a camera for a photo or video | BUTTON, two entry points that lead to different surfaces | «انشر حالة» |
| 3 | writes or picks the content, with optional font, colour, sticker and caption controls on that surface | FIELD, plus optional BUTTONs that the task does not require | «انشر حالة صلي على النبي» |
| 4 | sends it to the status audience | BUTTON, the one that makes it visible, and the point where the task ends | «انشر حالة» |

*Not in the source:* the Arabic labels on his build (the page is the English build), whether the audience
control is on the compose screen or behind a menu on current versions, and what the confirmation after posting
looks like. The task ends at step 4 — the audience sheet is the last thing he touches, and nothing after it is
part of his ask.

### WhatsApp, sending a photo to a contact — **shape gained, 4 steps**

*Source:* WhatsApp Help Center, "How to send media, contacts, or location", Android version, fetched
12 December 2026. No date shown on the page.

| # | what the person does | role it implies | why (his sentence) |
| --- | --- | --- | --- |
| 1 | opens the chat with the person | NAVIGATION, the chat row or the search result | «ابعت صورة لسمر» |
| 2 | taps the attach control in the chat bar, which opens a sheet of choices | BUTTON, then a list of options where the one needed is the gallery | «ابعت صورة» |
| 3 | picks the photo from the gallery, where a long press selects several | the gallery surface, a scrollable grid of images | «ابعت صورة» |
| 4 | confirms on the preview screen, which carries a caption field and the send control | BUTTON, the send control, and the point where the task ends | «ابعت صورة» |

*Not in the source:* the Arabic label of the attach control on his build, whether the sheet lists the gallery
first, and whether his build shows the AI-image entry the page describes. Nothing after the send control is part
of his ask.

### Samsung Notes, adding a note — **shape gained, 3 steps**

*Source:* Samsung Gulf support, Arabic page on using Samsung Notes, page states its last update as July 2024,
fetched 12 December 2026.

| # | what the person does | role it implies | why (his sentence) |
| --- | --- | --- | --- |
| 1 | opens the notes app and taps the create control | BUTTON, the add control on the list screen | «ضيف ملاحظة» |
| 2 | writes the note on the composer surface, where the input mode can be switched | FIELD, the text area | «ضيف ملاحظة» |
| 3 | leaves the composer, which is what saves it | NAVIGATION, back; and on this app back is the save, not a discard — the single most important fact in this note | «ضيف ملاحظة» |

*Not in the source:* whether his Samsung build asks to confirm before discarding when the note is empty, and the
Arabic labels. Step 3 is also the riskiest step in any note flow: on some apps back discards, here it saves, and
that difference must be verified on the device before any route exists.

### Facebook, posting from the phone — **still empty**

Facebook's own help centre could not be read: the pages return nothing without a signed-in session, and the
search results for it are third-party articles, which are not the owner of the interface. So this flow stays
**not in the sources**, and it is the one flow where his recording is the only clean source we have.

### Counts after the second pass

* Flows with a shape: **3 of 4** — WhatsApp status (4 steps), WhatsApp photo to a contact (4 steps), Samsung
  Notes (3 steps). All marked NOTE, unverified, no taps.
* Flows still empty: **1** — Facebook post, because the vendor's documentation is behind a login and the videos
  sampled were about advertising.
* Every flow still lacks: the Arabic labels on his build, and one device run. The first is what his recording
  gives us; the second is what the explorer gives us.

## The recording protocol: what to do with his four recordings

Short enough to send as one instruction, and in this order:

1. **What to record.** Four separate recordings, one per flow, each starting on the home screen and ending back
   on the home screen: post a WhatsApp status, send a photo to a contact, post on Facebook, add a note. One take
   each, normal speed, no talking needed.
2. **How to send it.** As a *document*, not as a chat video — WhatsApp re-encodes video and the labels go soft.
   Name each file with the flow.
3. **What we extract.** Only the screen sequence: each distinct screen, the Arabic label of every control the
   recording touches, and the app version if it appears. No message text, no contact names, no content of the
   note. If a frame shows a contact or a message, it is not written down.
4. **Where it lands.** One note per flow in this file, with source = "his recording, date", state NOTE,
   unverified, no taps. The shape rows follow the format already used above.
5. **How it becomes a plan.** The explorer converts the note into a candidate plan of roles and labels, on the
   device. A plan is a proposal: it has no way to write anything. It becomes a route only after a run in which
   every expectation was met.
6. **What to delete.** The recording itself is deleted once the notes are written, unless he wants to keep it.

That is the whole protocol: record once, extract labels and screens, write a note, let the explorer propose, and
let a verified run make it knowledge.

## Caveats

Two videos sampled, at the timestamps named, on 12 December 2026. Both are English-build screenshots, so no
Arabic label is claimed anywhere in this document. No transcript was made, no audio kept, no text copied. Every
note here is unverified until it runs on his phone.

## خلاصة بالعربي

بصّينا على فيديوهات عربية لطريقة نشر حالة واتساب، والنتيجة إن أغلبها كلام على صورة ثابتة أو موك أب، مش تصوير
شاشة حقيقي. فما خدناش منها غير حاجتين شفناهم بعنينا: إن «المستجدات» تاب تحت في واتساب، وإن أول سطر جوه المستجدات
هو اللي بننشر منه. والباقي سايبينه فاضي بدل ما نألّفه.

وبعد كده رحنا لصفحات المساعدة الرسمية بتاعة الشركات نفسها، ودي أنضف من الفيديوهات لأنها من اللي مالك البرنامج.
منها طلع شكل تلات مسارات: نشر حالة واتساب (٤ خطوات)، وإرسال صورة لشخص (٤ خطوات)، وإضافة ملاحظة على سامسونج
(٣ خطوات، وأهم حاجة فيها إن زرار الرجوع بيحفظ مش بيلغي).

وفاضل حاجة واحدة ملهاش مصدر: بوست فيسبوك، لأن صفحة مساعدتهم مش بتفتح من غير حساب، والفيديوهات اللي لقيناها
كانت عن الإعلانات الممولة مش عن البوست العادي. فاللي هيملاها تسجيل من تليفونه هو.
