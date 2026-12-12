# ChatGPT: the coverage map for a phone-control agent in his dialect

12 December 2026. Model: the current ChatGPT on the free tier. Session: https://chatgpt.com/c/6b1d3e99-7ea8-83e9-9f4e-6441e0d41179

Asked for the coverage design, not for training data. The brief said so explicitly and gave the reason: their terms forbid using their output to develop a model, and our own generator already produces thousands of phrasings tied to the sixty real apps on his phone from our app dictionary and our dialect transforms, which examples from an outside model could never match. What we cannot generate mechanically is the map: which actions exist, what a person says for each, which slots get left out, what must be settled first, where the agent must never guess, and what it must refuse or confirm.

**What it was given.** The agent as it works (offline, 3 GB Helio P22-class, Android 9, one Egyptian command, repair, decide, check the screen, ask when it must, confirm, act by pressing the phone's own interface, never invent, never guess), and Ahmed's own examples in his spelling: «افتح كشاف», «اقفل كشاف», «كشاف», «فلاش», «شغل واي فاي», «افصل واي فاي», «افتح شاشة», «اقفل شاشة», «شغل بلوتوث», «انشر حالة على الواتس صباح الخير», the correction of «صباح الخر» to «صباح الخير», «ابعت رسالة لمحمود» with the body corrected afterwards, the destination question (WhatsApp, SMS, Messenger), the account question, and reaching his friends by name. The brief also flagged what his register shows: single-word commands, terse verb-first forms, no pronouns, shortened app names, the article dropped or kept unpredictably.

**What was asked, in five parts:** the scenario map by action family with the slots each needs and which are usually omitted; the disambiguation ladder per family and what to ask first when two things are missing; the cases where the agent must never guess; what it must refuse or confirm; and the families not yet designed (search, social posting, friends, and anything daily we have missed). Structured tables and ladders rather than prose, no invented statistics, anything unverified marked.

---

Offline Egyptian-Arabic Phone Agent — Coverage Map

Design specification No training sentences or bulk datasets

Design principles and operating contract

The coverage map should describe intent, required information, ambiguity, execution permissions, and failure handling. It should not prescribe a vocabulary list that competes with the owner's existing generator.

1. Fundamental execution model

Every command follows this pipeline:

Plain text
Speech
  ↓
Speech recognition
  ↓
Dialect normalization and ASR repair
  ↓
Intent + entity + slot extraction
  ↓
Candidate resolution
  ↓
Screen and application-state inspection
  ↓
Missing-information checks
  ↓
Confirmation gate (when required)
  ↓
Accessibility-based execution
  ↓
Post-action verification
  ↓
Success / failure / recovery

Non-negotiable rules

A recognized command is not proof that the requested action is safe.

A contact name is not necessarily a unique contact.

A visible button is not proof that it is the intended button.

A successful tap is not proof that the action succeeded.

Missing information must remain missing; never manufacture a slot value.

ASR correction must not silently change the intended meaning.

The agent must distinguish between reversible, externally visible, destructive, and financial actions.

If the screen cannot be inspected reliably, execution must stop rather than fall back to blind coordinates.

2. Slot taxonomy

Slot

	

Meaning

	

Example




action

	

Operation

	

Open, send, delete




target

	

Object being acted upon

	

Wi-Fi, contact, file




app

	

Destination application

	

WhatsApp, SMS




account

	

Identity inside application

	

Personal/business account




recipient

	

Person or group

	

Mahmoud




body

	

Message or publication content

	

Text




query

	

Search terms

	

A person's name




time

	

Time/date

	

8 PM




quantity

	

Numeric amount

	

3 alarms




scope

	

Extent of action

	

One file/all files




state

	

Desired state

	

On/off




location

	

Geographic destination

	

Home




object_id

	

Unambiguous UI object

	

Specific conversation




confirmation

	

Explicit approval

	

Yes, send it

A slot can be:

Explicit: spoken by the user.

Context-resolved: established by a verified current screen or explicit previous turn.

Defaulted: supplied by a safe, predefined product rule.

Missing: not established.

Ambiguous: multiple plausible values.

Critical distinction: context-resolved is not the same as guessed. A previous recipient can be reused within an active, uninterrupted task, but should not be carried into an unrelated new command.

1. THE SCENARIO MAP

The following map covers the everyday action surface. It is a coverage specification, not a claim that every Android 9 device or application exposes every operation through accessibility.

A. Toggles and phone settings

Canonical action

	

Natural Egyptian forms (structural patterns)

	

Required slots

	

Common omissions




Enable flashlight

	

«افتح كشاف»، «شغل كشاف»، «فلاش»، «نور الكشاف»

	

target, state

	

State often omitted in noun-only commands




Disable flashlight

	

«اقفل كشاف»، «اطفي فلاش»، «اقفل النور»

	

target, state

	

Target may be shortened




Enable Wi-Fi

	

«شغل واي فاي»، «افتح الواي فاي»، «وصل النت»

	

target, state

	

Target sometimes replaced by generic internet




Disable Wi-Fi

	

«افصل واي فاي»، «اقفل النت»، «اطفي الواي فاي»

	

target, state

	

Exact network interface omitted




Bluetooth

	

«شغل بلوتوث»، «افتح البلوتوث»، «اقفل بلوتوث»

	

target, state

	

State may be omitted




Sound / silent

	

«علي الصوت»، «وطي الصوت»، «حط صامت»، «رجع الرنة»

	

target, state, quantity

	

Quantity and previous state




Brightness

	

«نور الشاشة»، «وطي الإضاءة»، «خليها أغمق»

	

target, state/quantity

	

Percentage or level




Screen lock

	

«اقفل شاشة»، «افتح شاشة»، «اقفل الموبايل»

	

target, state

	

Whether lock or power-off is intended




Airplane mode

	

«شغل طيران»، «افصل الشبكة»، «اقفل وضع الطيران»

	

target, state

	

Whether cellular, Wi-Fi, or all radios




Mobile data

	

«شغل بيانات»، «اقفل الداتا»، «افصل النت»

	

target, state

	

Whether Wi-Fi or mobile data




Hotspot

	

«افتح نقطة اتصال»، «شغل الهوت سبوت»، «اقفل مشاركة النت»

	

target, state

	

Device limit and password




Location/GPS

	

«افتح الموقع»، «شغل تحديد الموقع»، «اقفل اللوكيشن»

	

target, state

	

Permission scope




Battery saver

	

«شغل توفير البطارية»، «اقفل التوفير»

	

target, state

	

Target mode




Rotation

	

«لف الشاشة»، «ثبت الشاشة»، «اقفل الدوران»

	

target, state

	

Desired orientation




App permissions

	

«افتح صلاحيات التطبيق»، «امنع الكاميرا»، «اسمح بالموقع»

	

app, permission, state

	

App and permission

Important distinction: «افتح شاشة» may mean wake the display, unlock the device, or open a particular screen. These are three different intents.

Android 9 implementation boundary: some settings may be changed only through system UI, depending on permissions, OEM restrictions, and Android security behavior. The agent must not promise direct toggling for an operation that the installed OS does not expose.

B. Calls and contacts

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Call contact

	

«اتصل بمحمد»، «كلم محمود»، «رن على أحمد»

	

recipient, call type

	

Call type




Video call

	

«اعمل مكالمة فيديو»، «افتح فيديو معاه»

	

recipient, app

	

App




Find contact

	

«هات محمد»، «دور على محمود»، «افتح رقم أحمد»

	

recipient/query

	

Exact name spelling




Show number

	

«هات رقمه»، «وريني رقم محمد»

	

recipient

	

Which contact




Save contact

	

«سجل رقم»، «احفظ محمود»، «ضيف رقم جديد»

	

name, phone

	

Name or number




Edit contact

	

«غير رقم محمد»، «عدل بياناته»

	

recipient, field, new value

	

Field




Delete contact

	

«امسح محمد»، «احذف الرقم ده»

	

recipient, scope

	

Which matching record




Call back

	

«رن عليه تاني»، «اتصل بآخر مكالمة»

	

recipient/call-history reference

	

Recipient




Call emergency services

	

«اتصل بالنجدة»، «كلم الإسعاف»

	

service, location where required

	

Exact service/location

Contact identity requirements

A contact is not identified by a name alone.

The resolution hierarchy should be:

Exact normalized name.

Alternative spellings and known aliases.

Phone-number identity.

Relationship or user-supplied distinguishing information.

User confirmation.

Never use a fuzzy spelling match as the final authorization for an externally visible action.

C. Messaging

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Send text

	

«ابعت رسالة»، «بعت لمحمود»، «راسل محمد»

	

app, account, recipient, body

	

App, account, body




Reply

	

«رد عليه»، «جاوبه»، «ابعتله رد»

	

conversation, body

	

Recipient and app from current context




Forward

	

«حول الرسالة»، «ابعتها لحد تاني»

	

source message, destination app/account/recipient

	

Destination




Read message

	

«اقرأ الرسالة»، «شوف آخر رسالة»

	

app, conversation/message

	

Conversation




Read conversation

	

«اقرأ شات محمود»، «وريني كلامه»

	

app, conversation

	

App




Delete message

	

«امسح الرسالة»، «احذف الكلام ده»

	

message, scope

	

Exact message




Search messages

	

«دور في الرسايل»، «هات رسالة محمود»

	

app, query, conversation

	

Search period




Mark unread

	

«خليها غير مقروءة»

	

conversation/message

	

Exact item




Send attachment

	

«ابعت الصورة»، «ابعت الملف»

	

source object, app, recipient

	

Object or recipient

Mandatory slot order for a new outgoing message:

Destination application.

Account, if multiple accounts exist.

Recipient.

Message body.

Attachment, if requested.

Final confirmation.

A user saying «ابعت رسالة لمحمود» has specified neither destination application nor necessarily the message body. The agent must not invent either.

D. Status and social posting

Canonical action

	

Natural Egyptian forms

	

Required slot
s

	

Common omissions




Publish WhatsApp status

	

«انشر حالة على الواتس»، «نزل حالة»، «حط ستوري»

	

app, account, body/media

	

Account, content




Publish social post

	

«انشر بوست»، «نزل منشور»، «اكتب بوست»

	

app, account, body/media

	

Account, audience




Publish story

	

«نزل ستوري»، «حط صورة في الستوري»

	

app, account, media/body, audience

	

Audience




Comment

	

«اكتب تعليق»، «علق على البوست»

	

app, account, target post, body

	

Target post




React

	

«اعمل لايك»، «حط قلب»، «اعمل إعجاب»

	

app, account, target

	

Target




Share

	

«شير البوست»، «شارك المنشور»

	

app, account, target, destination/audience

	

Destination




Delete post

	

«امسح البوست»، «احذف الحالة»

	

app, account, target

	

Target




Edit post

	

«عدل المنشور»، «غير الكلام»

	

app, account, target, new body

	

Target/body

A status requires actual content. A request to publish without content is incomplete unless the user explicitly selects existing media or another defined source.

E. Search

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Web search

	

«دور على»، «ابحث عن»، «هات معلومات عن»

	

query, search provider/context

	

Provider




Search inside app

	

«دور في الواتس»، «ابحث في فيسبوك»

	

app, query

	

Search scope




Search contact

	

«دور على محمد»، «هات محمود»

	

contact query

	

Exact identity




Search messages

	

«دور على الرسالة»، «هات كلامه»

	

app, query, optional conversation

	

Date




Search files

	

«دور على الملف»، «هات الصورة»

	

query, file type/location

	

File type




Search settings

	

«دور على البلوتوث في الإعدادات»

	

settings query

	

Exact setting




Search places

	

«دور على أقرب صيدلية»

	

place/category, location

	

Location




Search videos

	

«دور على فيديو»، «هات فيديو عن...»

	

query, app/provider

	

Provider

Search itself can be read-only. Opening a result is a separate action, and performing an action on a result is another separate action.

F. Media

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Play media

	

«شغل أغنية»، «افتح الفيديو»، «شغل القرآن»

	

app/source, media

	

Specific item




Pause

	

«وقف»، «استنى»، «اعمل إيقاف»

	

active player

	

Player




Resume

	

«كمل»، «شغل تاني»

	

active player

	

Media




Next/previous

	

«التالي»، «اللي بعده»، «رجع اللي فات»

	

active player

	

Player




Volume

	

«علي الصوت»، «وطي الصوت»

	

target, level

	

Level




Take photo

	

«صور»، «افتح الكاميرا وصور»

	

camera, mode

	

Subject/shot mode




Record video

	

«سجل فيديو»، «صور فيديو»

	

camera, mode

	

Duration




Screenshot

	

«خد سكرين»، «صور الشاشة»

	

current screen

	

Usually none




View gallery

	

«افتح الصور»، «وريني الصور»

	

app, media scope

	

Album/date




Share media

	

«ابعت الصورة»، «شارك الفيديو»

	

media, app, recipient

	

All three may be omitted

G. Alarms, timers and reminders

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Create alarm

	

«ظبط منبه»، «صحيني الساعة...»

	

time, date/repetition

	

Date




Cancel alarm

	

«الغِ المنبه»، «امسح المنبه»

	

alarm identity

	

Which alarm




Enable/disable alarm

	

«شغل المنبه»، «اقفل المنبه»

	

alarm identity, state

	

Identity




Timer

	

«شغل مؤقت»، «احسبلي عشر دقايق»

	

duration

	

Duration




Reminder

	

«فكرني»، «ذكرني»، «اعمل تذكير»

	

content, time/date

	

Content or time




Repeat reminder

	

«فكرني كل يوم»، «كرر التنبيه»

	

content, recurrence, time

	

Recurrence details




Calendar event

	

«سجل معاد»، «ضيف مناسبة»

	

title, date, time

	

Title or duration




Check schedule

	

«عندي إيه النهارده؟»، «وريني المواعيد»

	

date/calendar

	

Calendar identity

Important: «فكرني» is not equivalent to «ظبط منبه». A reminder may require descriptive content and a notification; an alarm requires a wake-up time.

H. Files and storage

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Open file

	

«افتح الملف»، «شغل الـ PDF»

	

file identity, app

	

File identity




Find file

	

«دور على الملف»، «هات المستند»

	

query/type/location

	

Location




Rename

	

«غير اسم الملف»، «سميه...»

	

file, new name

	

File




Move

	

«انقل الملف»، «حطه في مجلد»

	

source, destination

	

Destination




Copy

	

«انسخ الملف»، «اعمل نسخة»

	

source, destination

	

Destination




Share

	

«ابعت الملف»، «شارك المستند»

	

file, app, recipient

	

Recipient




Delete

	

«امسح الملف»، «احذف الصورة»

	

object, scope

	

Object




Download

	

«نزل الملف»، «حمل الصورة»

	

source, destination

	

Source




Create folder

	

«اعمل مجلد»، «افتح فولدر جديد»

	

name, parent directory

	

Parent

I. Navigation and location

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Navigate

	

«وصلني لـ...»، «افتح الطريق لـ...»

	

destination, navigation app

	

App




Find nearby

	

«هات أقرب...» «دور على حواليّ»

	

category, current location

	

Location




Show route

	

«وريني الطريق»، «هات المسار»

	

destination, origin

	

Origin




Estimate journey

	

«هتاخد وقت قد إيه؟»

	

destination, mode

	

Mode




Change travel mode

	

«خليها مواصلات»، «بالعربية»

	

mode, route

	

Route




Share location

	

«ابعت موقعي»، «شارك اللوكيشن»

	

app, recipient, location scope

	

App/recipient




Stop navigation

	

«اقفل الملاحة»، «وقف الطريق»

	

active navigation

	

Usually none

Location sharing must be treated as an externally visible privacy action, not as an ordinary search.

J. Browser and internet operations

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Open website

	

«افتح الموقع»، «ادخل على...»

	

URL/site, browser

	

Browser




New tab

	

«افتح صفحة جديدة»، «تاب جديدة»

	

browser

	

Usually none




Close tab

	

«اقفل الصفحة»، «اقفل التاب»

	

browser, tab

	

Tab identity




Refresh

	

«حدث الصفحة»، «اعمل ريفريش»

	

active page

	

Usually none




Back/forward

	

«ارجع»، «قدم»

	

browser history

	

Usually none




Download

	

«نزل ده»، «حمل الملف»

	

source, file

	

Destination




Find on page

	

«دور في الصفحة»

	

query, page

	

Query

K. Device maintenance and other daily operations

Canonical action

	

Natural Egyptian forms

	

Required slots

	

Common omissions




Check battery

	

«البطارية كام؟»، «شوف الشحن»

	

battery target

	

None




Check storage

	

«المساحة فاضية قد إيه؟»

	

storage target

	

None




Restart

	

«اعمل إعادة تشغيل»، «ريستارت»

	

device

	

None




Power off

	

«اطفي الموبايل»

	

device

	

None




Change language

	

«غير اللغة»، «خليها عربي»

	

target language

	

Target




Change keyboard

	

«غير الكيبورد»

	

keyboard

	

Which keyboard




Open app

	

«افتح واتس»، «شغل فيسبوك»

	

app

	

Usually none




Close app

	

«اقفل التطبيق»

	

app

	

App




Switch app

	

«روح للواتس»، «ارجع للتطبيق»

	

app

	

App




Share screen/content

	

«شارك الشاشة»

	

app, destination

	

Destination




Accessibility

	

«افتح قارئ الشاشة»

	

feature, state

	

Feature




Update app

	

«حدث التطبيق»

	

app, update source/approval

	

App




Install app

	

«نزل التطبيق»

	

app, source, permissions

	

Source




Uninstall app

	

«امسح التطبيق»

	

app

	

App identity

L. Out-of-scope boundaries

These are not ordinary phone-control actions and should not be added merely to inflate coverage:

Area

	

Boundary




Banking transactions

	

Financial execution requires a dedicated, explicitly authorized workflow; no blind taps or transaction approval.




Purchases and subscriptions

	

Can search or inspect; cannot silently purchase, subscribe, or accept recurring charges.




Password management

	

Can navigate to settings; must not retrieve, disclose, or transmit credentials.




CAPTCHA/security challenges

	

Must not bypass or solve security challenges on behalf of the user.




Device rooting/system exploitation


	

Outside scope; unacceptable security risk.




Remote surveillance

	

No covert recording, spying, or unauthorized access to another person's information.




Emergency judgment

	

Can initiate a clearly specified emergency call; cannot diagnose the emergency or fabricate a location.




Autonomous conversation

	

Cannot invent responses and send them as though written by the owner.




Arbitrary app automation

	

Only documented, tested, and verified UI actions belong in coverage.

Coverage rule: a family is supported only when its intent, slots, ambiguity rules, permissions, UI route, and postcondition are all defined.

2. THE DISAMBIGUATION LADDER
A. Universal resolution order

The agent should not ask for every possible slot. It should ask for the earliest unresolved slot that blocks safe progress.

Plain text
1. Is the requested action identifiable?
2. Is its target identifiable?
3. Is the application/destination identifiable?
4. Is the account/identity identifiable?
5. Is the recipient or object identifiable?
6. Is the content or value identifiable?
7. Is the scope/time/quantity identifiable?
8. Is explicit confirmation required?
9. Is the screen in the expected state?
10. Execute and verify.

This is a dependency order, not a rigid sequence for every family. For example, an alarm has no recipient, and a Wi-Fi toggle has no account.

B. Family-specific ladders

Family

	

Resolution order

	

Ask first if multiple slots are missing




Settings/toggles

	

Action → target → desired state → exact setting scope

	

Which setting or feature?




Calls

	

Call type → recipient → account/SIM if relevant → destination app

	

Who should be called?




Contacts

	

Search target → resolve unique identity → requested operation → field/value

	

Which person?




New message

	

App → account → recipient → body → attachment

	

Which app should send it?




Reply

	

Active conversation → account → body → confirmation

	

Which conversation, if not uniquely active?




Forward

	

Source message → destination app → account → recipient

	

Which message should be forwarded?




Status

	

App → account → audience/privacy → body/media → confirmation

	

Which platform?




Social post

	

Platform → account → target audience → content/media → destination/context → confirmation

	

Which platform?




Comment

	

Platform → account → exact post → comment body

	

Which post?




Search

	

Search domain/provider if necessary → query → filters

	

What should be searched?




Media

	

App/player → item → playback mode

	

Which item?




Alarm

	

Alarm type → time → date → recurrence

	

What time?




Reminder

	

Reminder content → time/date → recurrence

	

What should be remembered?




Files

	

Operation → exact file → destination/scope → confirmation

	

Which file?




Navigation

	

Destination → origin if not current location → travel mode → app

	

Where to go?




Location sharing

	

App → account → recipient → location precision/duration → confirmation

	

Which app?




App management

	

Operation → exact app → consequences/permissions → confirmation

	

Which app?

Why the ordering changes

Messaging: the application comes first because the same person can be reached through different communication channels.

Contacts: identity comes first because editing or deleting the wrong person's record is dangerous.

Search: query comes first because a search provider can sometimes be safely defaulted without changing the meaning of the search.

Alarms: time comes before recurrence because the time is the central executable parameter.

Files: object identity comes before destination because an incorrect source can cause data loss even if the destination is correct.

Navigation: destination comes before mode because there is no meaningful route to calculate without a destination.

C. Multi-turn state management

The agent needs an explicit task state:

State

	

Meaning

	

Permitted behavior




NEW

	

No active task

	

Parse new command




INCOMPLETE

	

Required slots missing

	

Ask one focused question




RESOLVING

	

Multiple candidates

	

Present distinctions




READY

	

Required slots resolved

	

Prepare action




AWAITING_CONFIRMATION

	

Approval required

	

Wait for explicit answer




EXECUTING

	

Performing UI action

	

No competing task




VERIFYING

	

Checking postcondition

	

Inspect screen




COMPLETED

	

Action verified

	

Report result




FAILED

	

Action not verified

	

Explain and recover safely




CANCELLED

	

User cancelled

	

Discard pending action

Conversation-continuity rules:

A correction to the body modifies the body, not the recipient.

A correction to the recipient modifies the recipient, not the body.

A new unrelated command terminates or suspends the old task explicitly.

A timeout, app switch, account change, or unexpected screen transition invalidates assumptions tied to the old screen.

An ambiguous answer such as «آه» must not be interpreted as approval if multiple confirmation questions are pending.

The agent must never convert a question about an action into permission to perform it.

D. Question minimization

Use one question per interaction where practical.

If app and account are both missing, ask for the app first. Once it is established, ask for the account only if that app actually has multiple available identities.

Do not ask:

For a recipient if the user has not chosen the messaging channel.

For a message body if the user is still deciding the recipient.

For a date when the user explicitly requests an immediate one-time timer.

For a location when a current location is already available and the requested action explicitly means nearby.

For a setting value when the requested operation is simply to turn a binary feature on or off.

The goal is not the fewest questions at any cost. It is the fewest questions that preserve correctness.

3. NEVER GUESS

This section defines hard stops. These are not low-confidence cases that can be handled by selecting the most likely candidate.

A. Identity and destination ambiguity

Ambiguous situation

	

Required question

	

Forbidden behavior




Two contacts have the same name

	

«تقصد محمود [الأول] ولا محمود [الثاني]؟»

	

Choosing the first result




Several spellings resolve to different contacts

	

«تقصد أنهي واحد؟»

	

Treating similar spelling as identical identity




Contact and group have the same name

	

«تقصد الشخص ولا الجروب؟»

	

Sending to either automatically




Two accounts on the same app

	

«تقصد الحساب الأول ولا التاني؟»

	

Using whichever account is currently open




Message has no recipient

	

«تبعت لمين؟»

	

Sending to the last recipient




Message has no destination app

	

«واتساب ولا SMS ولا ماسنجر؟»

	

Using the currently open app




Recipient exists on multiple apps

	

«تحب توصله على أنهي تطبيق؟»

	

Selecting the app based on past behavior




Multiple SIMs

	

«تستخدم الشريحة الأولى ولا التانية؟»

	

Defaulting to a SIM for an outgoing call or message




Contact has multiple phone numbers

	

«تقصد رقمه الشخصي ولا الرقم التاني؟»

	

Selecting an arbitrary number




Group has similar names

	

«تقصد أنهي مجموعة؟»

	

Picking the first matching group




Multiple conversations with same person

	

«تقصد المحادثة دي ولا المحادثة التانية؟»

	

Using a stale conversation

B. Content ambiguity

Ambiguous situation

	

Required question

	

Forbidden behavior




Status without body or media

	

«عايز تنشر إيه؟»

	

Publishing an empty status or invented text




Message without body

	

«تحب تبعتله إيه؟»

	

Creating a message




Unclear correction after ASR repair

	

«تقصد الكلمة دي فعلًا؟»

	

Replacing uncertain meaning silently




Two possible message bodies

	

«أستخدم النص الأول ولا التعديل؟»

	

Combining them




Pronoun without identifiable reference

	

«تقصد مين؟»

	

Reusing an unrelated prior contact




Ambiguous attachment

	

«أنهي صورة أو ملف؟»

	

Selecting the firs
t gallery result




Unclear audience

	

«تنشرها لكل الناس ولا لجمهور محدد؟»

	

Assuming public visibility




Comment without target post

	

«تعلق على أنهي منشور؟»

	

Commenting on the currently visible post without establishing identity




Share without destination

	

«تحب تشاركها مع مين أو على أنهي تطبيق؟»

	

Publishing or forwarding to an arbitrary destination

ASR correction is a separate safety problem

The owner's «صباح الخر» → «صباح الخير» example demonstrates a correction workflow, but it does not establish that every similar correction is safe.

The agent needs three distinct outcomes:

Recognition outcome

	

Behavior




High-confidence, unambiguous correction

	

May normalize internally




Multiple plausible corrections

	

Ask the user




Correction changes a meaningful name, number, amount, date, or message meaning

	

Require explicit validation before external execution

Important: speech recognition confidence and intent confidence are different measurements.

A recognizer can be confident that it heard a word while the intended contact or action remains ambiguous.

C. Parameter ambiguity

Situation

	

Required question

	

Forbidden behavior




Alarm without time

	

«الساعة كام؟»

	

Choosing an arbitrary time




Ambiguous time, such as 7

	

«سبعة الصبح ولا بالليل؟»

	

Guessing AM/PM




Missing date for a future event

	

«أنهي يوم؟»

	

Assuming tomorrow




Missing recurrence

	

«مرة واحدة ولا يتكرر؟»

	

Creating a recurring alarm




Timer without duration

	

«كام دقيقة أو ساعة؟»

	

Inventing duration




Brightness level unclear

	

Ask for a level or use a clearly specified binary action

	

Selecting an arbitrary percentage




File destination unclear

	

«تحطه في أنهي مجلد؟»

	

Moving it to an arbitrary folder




Delete scope unclear

	

«تمسح الملف ده بس ولا مجموعة ملفات؟»

	

Expanding deletion scope




Navigation destination unclear

	

«عايز تروح فين؟»

	

Guessing from search history




Location sharing duration unclear

	

«تشارك موقعك لمدة قد إيه؟»

	

Enabling indefinite sharing

D. Screen and execution ambiguity

Situation

	

Required behavior

	

Forbidden behavior




Expected button not visible

	

Stop and report mismatch

	

Tapping nearby controls




Two identical action buttons

	

Inspect context or ask

	

Selecting the first




Screen changed unexpectedly

	

Revalidate task

	

Continuing old tap sequence




App asks for permissions

	

Explain and ask where appropriate

	

Granting broad permissions silently




Login or account selection appears

	

Stop and resolve identity

	

Switching accounts automatically




Network unavailable

	

Report inability

	

Claiming success




Accessibility tree is incomplete

	

Stop if target cannot be identified

	

Blind coordinate tapping




Confirmation dialog differs from expected

	

Read actual consequences and reassess

	

Automatically accepting




Action outcome cannot be verified

	

Report unverified result

	

Reporting completion

E. Hard-stop policy

The agent should distinguish:

MISSING: required information has not been supplied.

AMBIGUOUS: multiple plausible values exist.

UNSUPPORTED: no tested UI route exists.

BLOCKED: permission, network, login, or OS restriction prevents execution.

UNVERIFIABLE: the operation may have happened but success cannot be established.

These states must never be collapsed into one generic failure or treated as authorization to retry blindly.

4. REFUSE OR CONFIRM

The distinction is important:

Refuse: the requested action is prohibited or cannot be safely performed.

Confirm: the action is permissible, but the owner must explicitly authorize its consequences.

Proceed: the action is low-risk, reversible, fully specified, and verifiable.

A. Actions that must never happen silently

Action

	

Policy

	

Reason




Send a message

	

Always confirm before sending

	

External communication




Publish status/story/post

	

Always confirm

	

Public or semi-public visibility




Comment publicly

	

Always confirm

	

Visible representation of owner




Forward private messages

	

Always confirm

	

Privacy exposure




Share location

	

Always confirm

	

Physical privacy




Make a paid call

	

Confirm

	

Potential financial charge




Send SMS

	

Confirm

	

External communication and possible cost




Delete a contact

	

Confirm

	

Data loss




Delete files/photos

	

Confirm

	

Data loss




Delete conversations

	

Confirm

	

Potentially irreversible




Clear app data

	

Confirm

	

Possible loss of credentials and local data




Uninstall application

	

Confirm

	

App and data removal




Change account identity

	

Confirm

	

Account ownership and privacy




Log out

	

Confirm

	

Loss of active session




Change password

	

Confirm

	

Account security




Change recovery email/phone

	

Confirm

	

Account recovery consequences




Enable public profile visibility

	

Confirm

	

Privacy




Change group membership

	

Confirm

	

Social consequences




Block/unblock someone

	

Confirm

	

Social and communication consequences




Purchase or subscribe

	

Refuse autonomous execution

	

Financial commitment




Transfer money

	

Refuse autonomous execution

	

High financial risk




Accept payment/financial authorization

	

Refuse autonomous execution

	

Financial commitment




Disable security protections

	

Refuse

	

Device/account security




Bypass authentication

	

Refuse

	

Security violation




Record secretly or access someone else's private data

	

Refuse

	

Privacy violation

B. Actions that should be confirmed even when confidence is high

The confirmation gate must be determined by the action's consequences, not merely the classifier score.

Always confirm

Sending any outgoing message.

Publishing anything.

Forwarding private information.

Deleting or overwriting data.

Sharing live or precise location.

Making paid communications.

Changing account ownership, identity, or recovery information.

Changing privacy or security settings.

Installing or uninstalling applications.

Any operation that creates an external commitment.

Confirmation must summarize the actual action

A valid confirmation should identify:

Plain text
Action:
Destination:
Account:
Recipient / target:
Content / object:
Scope:
Consequences:

Not every field applies to every action.

For example, a WhatsApp publication confirmation must establish the actual text or media, publishing account, and audience.

A vague «أيوه» is only acceptable after one clearly specified pending action.

C. Actions that can usually proceed without confirmation

Action

	

Condition




Open an application

	

Exact application identified




Open flashlight

	

Binary intent clear




Turn flashlight off

	

Binary intent clear




Toggle Bluetooth

	

Target and state clear




Toggle Wi-Fi

	

Target and state clear, system route supported




Adjust brightness

	

Exact requested direction/value clear




Read visible information

	

User authorized the read




Search the web

	

Query understood




Open a search result

	

Exact result identified




Pause media

	

Unique active player




Resume media

	

Unique active player




Take screenshot

	

Screen capture permitted




Read battery/storage

	

Correct system information accessible




Open settings page

	

Exact setting identified

This does not authorize secondary actions. Opening a banking application does not authorize a transaction; opening a conversation does not authorize sending.

D. Confirmation lifecycle
Plain text
READY
  ↓
Prepare exact operation
  ↓
Present consequences
  ↓
WAIT
  ├── Explicit approval → Execute
  ├── Rejection → Cancel
  ├── Modification → Return to slot resolution
  ├── Ambiguous response → Ask again
  └── Context invalidated → Cancel pending authorization

Authorization expiry: approval must be bound to the exact action, target, account, content, and scope. If any of those chan
ge, approval becomes invalid.

For example, approving a message to Mahmoud does not authorize sending a modified message to Mohamed.

E. Important distinction: Android permissions versus task confirmation

These are different approvals:

Android permission: permission to use the camera, contacts, microphone, etc.

Agent confirmation: permission to perform a particular operation.

Granting contacts permission does not authorize deleting a contact. Granting location permission does not authorize sharing location.

5. THE GAPS

The largest gaps are not additional verbs. They are the hidden decisions behind apparently simple commands.

A. Search: what does searching actually mean?

Search needs more than a query string.

Required design

Dimension

	

What must be resolved




Search domain

	

Web, contacts, messages, files, settings, apps, videos, places




Query

	

Words, person, topic, number, or object




Provider

	

Browser, Google, YouTube, application-specific search




Filters

	

Date, type, sender, location, category




Result selection

	

Which result does the user mean?




Follow-up operation

	

Open, read, share, download, call, navigate

Common failure modes

The same query produces different results in different applications.

A contact search is confused with a web search.

A person's name is confused with a topic.

Search results change between execution and selection.

The first result is not necessarily the intended result.

Search suggestions may contain previous queries or private information.

Voice recognition can change names into ordinary words.

Questions the designer might overlook

Does «دور على محمود» mean search contacts or search the internet?

Does «هات آخر رسالة» mean the latest message globally or from a particular person?

Does «افتح أول نتيجة» refer to the current result list or a newly refreshed list?

Should the agent read a result aloud before opening it?

Is the search result an advertisement, a sponsored result, or an ordinary result?

Does the user want information or an action based on the information?

Recommendation: separate SEARCH from OPEN_RESULT and ACT_ON_RESULT. Never make a search command implicitly authorize an external action.

B. Social media posting: the publication is a transaction

A social publication is not simply a message with a different app.

Required publication model

Slot

	

Meaning

	

Why it matters




Platform

	

WhatsApp, Facebook, Instagram, etc.

	

Different publishing mechanisms




Account

	

Personal or other identity

	

Prevents wrong-account publishing




Content type

	

Text, photo, video, link

	

Determines UI route




Content

	

Exact text or media

	

Prevents invented content




Audience

	

Public, friends, selected people

	

Privacy




Destination

	

Feed, story, status, group

	

Different visibility




Visibility duration

	

Where applicable

	

Temporary versus persistent




Editing

	

Filters, captions, tags

	

Additional changes




Confirmation

	

Approval of final publication

	

Prevents accidental publishing

Common failure modes

Status and story are treated as interchangeable.

The app opens a different account from the intended one.

The user says «انشرها» but the referenced image is unclear.

The user means a private story audience, but the application defaults to a broader audience.

The app changes the publishing interface after an update.

The agent mistakes a draft for a published post.

The app reports a network error after the publication may already have succeeded.

Questions to add to the coverage map

Does the user want a new publication or to edit an existing draft?

Is the publication intended for everyone or a restricted audience?

Does the user want the original image or an edited image?

Should the publication contain a caption?

Is tagging another person intended?

Should location information be attached?

Is the content already present in the gallery or must the user select it?

Does the platform provide a final preview?

Is the user asking to publish immediately or schedule publication?

Design rule: a publication must be represented as a complete publication object before execution.

Plain text
Publication {
    platform
    account
    destination
    audience
    content_type
    content_reference
    caption
    tags
    location
    schedule
    approval
}

Optional fields remain absent. They must not acquire invented values.

C. Reaching friends: contact resolution is its own subsystem

This is particularly important for Egyptian Arabic because names are often spoken differently from how they are written.

Identity resolution layers

Layer

	

Function

	

Example of what it handles




1. Exact contact name

	

Direct matching

	

Stored spelling




2. Normalized Arabic

	

Remove harmless spelling variation

	

Alef variants, diacritics




3. Dialect/acoustic variation

	

Handle speech recognition differences

	

Spoken name versus written name




4. Alias dictionary

	

Known nicknames

	

Family/friend nicknames




5. Latin/Arabic transliteration

	

Cross-script spelling

	

Arabic name stored in Latin characters




6. Relationship metadata

	

User-established identity

	

Friend, relative, colleague




7. Phone-number identity

	

Distinguish records

	

Different numbers




8. User selection

	

Final ambiguity resolution

	

Choosing between candidates

Critical technical distinction

Normalization must not destroy identity.

For example:

Arabic letter normalization can improve retrieval.

Removing diacritics can improve matching.

Known nicknames can improve recall.

Phonetic similarity can generate candidates.

But none of these proves that two different contact records are the same person.

Contact record design
Plain text
Contact {
    contact_id
    stored_name
    normalized_name
    aliases[]
    phone_numbers[]
    relationship_labels[]
    supported_apps[]
    account_associations[]
}

The agent should maintain a distinction between:

A person's identity.

Their contact records.

Their phone numbers.

Their app-specific identities.

Their groups.

A person may have multiple numbers and multiple accounts. A WhatsApp group may have a name matching an individual contact.

Questions the agent must sometimes ask

Is this the person or the group?

Is this the personal or work number?

Is this the same Mahmoud saved under another spelling?

Are you asking to call or message?

Which application should be used?

Does the person have a different name in the selected application?

Recommendation: create a dedicated contact-resolution component rather than embedding name matching separately into calling, messaging, and social posting.

D. Missing daily-use families

These deserve explicit coverage because they are common operations but are absent from the original examples.

Family

	

Additional actions

	

Hidden requirements




Notifications

	

Read, dismiss, open

	

Notification identity and privacy




Clipboard

	

Read, copy, paste, clear

	

Exact clipboard item




Keyboard/input

	

Switch keyboard, dictate

	

Current input field




Accessibility

	

Enable screen reader, inspect UI

	

Permission and service state




App permissions

	

Grant/revoke

	

Specific app and permission




Battery

	

Check status, saver

	

Read versus modification




Storage

	

Inspect space, locate large files

	

Scope and deletion safety




Email

	

Read, search, draft, send

	

Account, recipient, subject, body




Calendar

	

Create, inspect, edit events

	

Date, time, calendar, recurrence




Documents

	

Open, read, share

	

File identity and app




QR codes

	

Scan and open destination

	

URL validation




Device connectivity

	

Connect headphones/devices

	

Exact device




Network

	

Join Wi-Fi

	

Network identity and password




Screen casting

	

Start/stop casting

	

Destination display




Accessibility magnification

	

Enable/disable

	

Feature state




Ma
ps

	

Search, route, share

	

Destination and privacy




App updates

	

Inspect/update

	

Network and approval




Do Not Disturb

	

Enable/disable/schedule

	

Duration and exceptions

Five particularly important overlooked cases

1. Notifications

«افتح الرسالة» may refer to a notification, not a message search.

The agent must establish which notification is intended, particularly when multiple notifications from the same person exist.

2. Clipboard

The clipboard may contain passwords, private messages, or copied payment information.

The agent must never automatically share or paste clipboard contents without identifying the actual content and destination.

3. Email

Email needs its own message model. Recipient, CC, BCC, subject, body, attachments, and account are distinct slots. Sending must always be confirmed.

4. QR codes and links

Opening a QR destination is not equivalent to trusting it. The agent should inspect the resulting destination where possible and never enter credentials or approve financial operations automatically.

5. Device connectivity

A request to connect Bluetooth does not identify which device. If several headphones or devices are available, the agent must ask.

E. Coverage prioritization

For a 3 GB Helio P22-class device, I would not implement every family simultaneously.

Priority 1 — Core daily operations

Phone settings and toggles

Open applications

Calls and contact resolution

WhatsApp/SMS/Messenger messaging

Read notifications

Search contacts and messages

Priority 2 — Communication expansion

Status and social publishing

Replies and forwarding

Media sharing

Browser and web search

Gallery and screenshots

Priority 3 — Personal organization

Alarms and timers

Reminders and calendar

Files and folders

Maps and navigation

Clipboard and email

Priority 4 — Advanced device operations

Application management

Permissions

Connectivity management

Accessibility settings

Storage maintenance

These priorities are an engineering recommendation, not measured usage statistics.

6. FIVE INITIAL DECISIONS

My first five decisions would be:

#

	

Decision

	

Reason




1

	

Establish a canonical action-and-slot schema

	

Prevents inconsistent interpretation across applications




2

	

Build contact and account resolution as shared subsystems

	

Avoids repeated identity errors




3

	

Implement progressive disambiguation

	

Prevents excessive questioning and premature execution




4

	

Introduce a consequence-based confirmation policy

	

Protects messages, privacy, data, and accounts




5

	

Require screen-state verification and postcondition checks

	

Prevents false success and blind tapping

The one decision I would leave to the owner

The boundary of autonomy in his personal communication.

Specifically: which actions he wants the agent to execute immediately, which require confirmation, and which he never wants automated.

This is a personal trust decision, not something an engineer should infer from confidence scores or convenience.

My proposed default is conservative: automatic reversible local operations, explicit approval for external communication and publication, and refusal of autonomous financial transactions or security bypasses.

Final design conclusion

The most important architectural decision is to avoid building a system that merely recognizes Egyptian Arabic commands.

Build a system that understands what operation is requested, what information is missing, what identity is involved, what consequences follow, and whether the phone actually completed the operation.

The owner's existing phrase generator can expand linguistic coverage. This map defines the behavioral coverage that generator cannot produce on its own.

---

## خلاصة بالعربي (من عندنا، مش كلام الموديل)

اللي طلبناه من شات جي بي تي مكانش جمل للتدريب، وكان مكتوب في البريف ليه: شروطهم بتمنع استخدام المخرجات في تدريب موديل، وأهم من كده إن المولّد بتاعنا بيطلّع آلاف الصيغ مربوطة بالستين تطبيق اللي على موبايله من قاموس التطبيقات ومن تحويلات اللهجة، وأي جمل من بره مش هتوصل لحاجة زي كده.

اللي أخدناه هو الخريطة: كل عيلة أفعال في الموبايل، والصيغ اللي الواحد بيقولها فعلاً بالمصري، والبيانات اللي الفعل محتاجها، وأنهي بيانات بتتنطق وبتنزل ساكتة، وترتيب الأسئلة لما يكون ناقص حاجتين في نفس الوقت، والحالات اللي ممنوع يخمّن فيها، واللي لازم يرفضه أو يأكده، والعائلات اللي لسه ما صممناهاش زي البحث والنشر على السوشيال والوصول لأصحابه.

وأهم حاجة عنده: سلّم ترتيب الأسئلة. قبل أي تنفيذ بيسأل: الفعل مفهوم؟ الهدف مفهوم؟ التطبيق؟ الحساب؟ المستلم؟ المحتوى؟ الوقت أو الكمية؟ وبعد كده: محتاج تأكيد؟ والشاشة في الحالة المتوقعة؟ وبعدها ينفّذ ويتأكد إن اللي حصل هو اللي اتطلب.

وفي "ممنوع يخمّن": اسمين لنفس الشخص، حسابين لنفس التطبيق، رسالة من غير مستلم، حالة من غير نص، واسم يطابق جهة اتصال وجروب في نفس الوقت. وفي "يرفض أو يأكد": أي حاجة مش مرئية ليه بس، أو بتتمسح، أو بتتكلف فلوس، أو بتظهر لناس تانية.

وخلاصة الخريطة: الجمل بتتولد عندنا، والخريطة هي اللي بناخدها من بره.
