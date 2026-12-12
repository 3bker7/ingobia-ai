# The terminology dictionary: what an Arabic button actually commits

12 December 2026. He named the gap himself and he was right: «ارفع» can mean upload, post, share or send depending on
the app, and an agent that maps the word to an action will do the wrong thing confidently. This document records what
each common Arabic control word does, what it costs, whether it can be undone, where it was seen, and the failure it
prevents. It ends with the rule that makes it a rule rather than a list.

## How a mapping is recorded

Every entry carries seven fields, and an entry missing any of them is not usable:

| field | why it is there |
| --- | --- |
| the term, as it appears on the screen | the only thing the agent can actually read |
| the action it commits | what changes in the world if it is pressed |
| the cost | what he loses if it was not what he meant |
| reversibility | yes, no, or depends and on what |
| the app and the screen it was seen on | a word without a screen is not evidence |
| the English word the same app uses | lets us compare across apps and across languages |
| the source | vendor page, his recording, or model-sourced and unverified |

## What is verified today, from the vendor's own Arabic pages

Read on 12 December 2026. These four are the only entries in this document that come from a source that owns the
interface.

| term | action it commits | cost | reversible | app / screen | English word | source |
| --- | --- | --- | --- | --- | --- | --- |
| إرسال | sends the message or the status being composed | the message leaves him; a status becomes visible to its audience | no, once sent | WhatsApp, the send control of a composer; the icon is a paper plane and its Arabic help text names it «إرسال» | Send | WhatsApp help centre, Arabic pages for status and for sending media |
| مشاركة | shares existing content, or opens the share target list | content goes to another app or another audience | depends: the copy already delivered cannot be recalled | WhatsApp, «مشاركة حالة نصية» in the help page for text statuses | Share | same pages |
| حفظ | stores the thing being edited | nothing is lost; the opposite of discarding | yes, it can be edited again | Samsung Notes, where the page says the Back control saves the note («انقر فوق الزر رجوع لحفظها») and offers «حفظ كملف» | Save | Samsung Gulf support, Arabic page on Samsung Notes, page dated July 2024 |
| حذف | deletes the item it is attached to | the item is gone from that view | depends: some apps have a trash, some delete immediately, and the vendor page does not say which | Samsung Notes, the delete flow for selected notes | Delete | same page |

The Samsung entry matters beyond the word: on that app, **Back saves**. On most apps Back discards. That single fact is
the reason a route cannot be built from a label alone, and it is why «حفظ» and the Back control have to be recorded
separately even though they do the same thing there.

## What is model-sourced and unverified

The rest of the list came from asking ChatGPT on 12 December 2026 to describe each term. It is useful as a set of
hypotheses to test and useless as a mapping, because a model describing an app's Arabic label is recalling, not
reading. Every row below is marked unverified and, per the rule at the end, the app asks rather than acting on it.

| term | action it commits | cost | reversible | typical apps | English word | status |
| --- | --- | --- | --- | --- | --- | --- |
| ارفع | moves a file or media to a server, or attaches it, or publishes it, depending on the screen | data, storage, and possibly public visibility | depends: an uploaded file can be removed, a delivered copy cannot | Drive, WhatsApp, Instagram, Facebook | Upload | unverified, and ambiguous across at least three of those |
| انشر | makes content visible to an audience | privacy and reputation, permanently once copied | depends: deleting the post does not delete the copies | Facebook, Instagram, X | Post / Publish | unverified |
| شير | passes existing content to another person or audience | wrong recipient is the common failure | depends: delivered copies cannot be recalled | Facebook, Instagram, WhatsApp | Share | unverified |
| علّق | adds a public or semi-public reply | it is visible to others and notifiable | depends: deletion is usually possible, notifications are not undone | Facebook, Instagram, YouTube | Comment | unverified |
| تخطي | skips a step or an optional setup | the skipped thing may not come back | depends: onboarding steps are often one-way | Android setup, Google apps | Skip | unverified |
| تأكيد | confirms whatever the previous screen proposed | the consequence of the previous step, which may be a deletion or a payment | depends entirely on what it confirms | Android, banking apps | Confirm | unverified, and dangerous precisely because it inherits its meaning |
| إلغاء | abandons the operation in progress | unsaved work | yes for the cancel itself; the abandoned work is gone | Android, WhatsApp | Cancel | unverified |
| تم | finishes a flow, or applies pending changes, or merely closes a screen | may commit edits that looked like a dismissal | depends: the three meanings have different answers | Android, photo editors, settings | Done | unverified, and this is the term our own probes already refused as a send synonym |
| موافق | accepts a request, a permission, or a dialog | may grant access or authorise an operation | permissions can be revoked; a transaction may not | Android, Google apps | OK / Allow | unverified |
| أرشفة | moves an item out of the main view without deleting it | it becomes hard to find | usually yes | Gmail, WhatsApp | Archive | unverified |
| تثبيت | pins something to the top, or installs software | priority change, or storage and permissions | yes for a pin, yes for an uninstall | WhatsApp, Android | Pin / Install | unverified, and the two meanings are nothing alike |
| إبلاغ | sends a report about content or a person to the platform | may trigger moderation against a real person | usually no undo | Facebook, WhatsApp, YouTube | Report | unverified |

## Where the same word means different things

The ambiguity table, kept as hypotheses until each is seen on a screen. «ارفع» is the one he named and it is worse than
it looks: it covers at least three different commitments.

| term | in one app | in another | the distinction that decides the action |
| --- | --- | --- | --- |
| ارفع | Drive: uploads a file to storage | Facebook: uploads a photo as part of making a post | uploading is not publishing; one is private storage, the other an audience |
| ارفع | WhatsApp: attaches media into a chat | Instagram: uploads media to create a post or story | one delivers to a person, the other publishes to an audience |
| انشر | Facebook: publishes to a chosen audience | Instagram: publishes a post, reel or story | different formats and audience defaults |
| شير | WhatsApp: forwards content into a chat | Facebook: shares a post to a timeline or group | direct delivery versus audience distribution |
| حفظ | Instagram: saves a post to a private collection | Drive: stores a file | bookmarking versus storing |
| تم | settings: closes an editing flow | a photo editor: applies the edits | dismissing versus committing |
| تثبيت | WhatsApp: pins a chat | Android: installs an app | priority versus software installation |
| حذف | Gmail: moves to Trash | Drive: moves to Trash | neither is necessarily permanent, and the difference is where it goes |

## The rule, and the verification that makes it a rule

1. **A term is never mapped by itself.** The mapping is (term + the screen it sits on + what his sentence asked for).
   «حفظ» on a note editor with unsaved text is Save; «حفظ» in a share sheet is Save to Files. Same word, different
   action, and the screen is what tells them apart.
2. **A term whose meaning differs between two apps in his installed list is flagged**, and the flag travels with the
   mapping. The agent does not pick the meaning it saw last; it says which app it is in and what it is about to commit.
3. **Every mapping carries where it was seen.** A vendor page, his own recording, or a model's answer. The third is not
   evidence and never becomes a stored mapping on its own.
4. **An unverified mapping makes the app ask.** Not refuse: ask, with the consequence named. «الشاشة فيها زر مكتوب عليه
   ارفع، هل أرفع الصورة على فيسبوك؟» is a question he can answer; «هل أضغط ارفع؟» is not.
5. **A destructive term is never the default candidate**, and a term that inherits its meaning (تأكيد، تم) is treated as
   destructive until the screen proves what it confirms.

**How an entry gets verified.** He performs the action once, on his phone, with the screen captured before and after;
the note records the term, the app, the screen signature, what changed, and whether it could be undone. Three apps per
term is the target, because one app teaches a word and two apps teach a rule. Until then the entry stays unverified and
the app asks.

**What this prevents, concretely.** A tap on «ارفع» that publishes a photo he meant to store. A tap on «تم» that
commits an edit he meant to dismiss. A tap on «حذف» that empties a folder because the app has no trash. Three wrong
actions, each of which an elderly user cannot undo and cannot explain afterwards.

## What is still missing

- The Arabic labels of Facebook, Instagram and YouTube, which have no vendor page we can read without a signed-in
  session. His recordings are the clean source.
- Whether ColorOS renames any of the system-level terms on his A1k. The system permission buttons in particular are
  drawn by the skin and may not match the standard Android wording.
- Every reversibility answer marked "depends", which needs the trash question answered per app rather than assumed.

## خلاصة بالعربي

الكلمة لوحدها مش معناها الفعل. «ارفع» ممكن تكون ارفع ملف، أو انشر، أو ابعت، أو شير، حسب التطبيق والشاشة.

١- سجلنا لكل كلمة سبع حاجات: الكلمة زي ما هي مكتوبة، والفعل اللي بتعمله، وتكلفتها عليه، وهل ينفع ترجع، والتطبيق
والشاشة اللي شفناها فيها، والكلمة الإنجليزية اللي نفس التطبيق بيستخدمها، ومصدر المعلومة.

٢- اللي متأكدين منه من مصدر بيخص التطبيق نفسه أربع كلمات بس: «إرسال» في واتساب (والأيقونة طيارة ورقية)،
«مشاركة» في واتساب، و«حفظ» و«حذف» في سامسونج نوتس من صفحة سامسونج العربية. والباقي كله من موديل ومتعلم عليه
«غير متحقق».

٣- حاجة مهمة طلعت من سامسونج: زر «رجوع» هناك بيحفظ مش بيرمي. يعني نفس الكلمة ونفس الزر بيعملوا حاجة مختلفة في
تطبيق تاني، ودي بالظبط سبب إننا مش بنبني مسار من كلمة.

٤- القاعدة: الكلمة ما بتترجمش لوحدها أبداً، لازم مع الشاشة ومع اللي جمله طلبته. والكلمة اللي معناها بيختلف بين
تطبيقين في تليفونه بتتعلم عليها علامة. وكل معلومة معاها مصدرها. واللي مصدره مش واضح، التطبيق بيسأل ويقول النتيجة
مش اسم الزر.

٥- ودي بتمنع تلات غلطات: «ارفع» تنشر صورة كان قصده يخزنها، و«تم» تعتمد تعديل كان قصده يقفله، و«حذف» تمسح حاجة
مفيش سلة مهملات ترجعها.
