# The mirror against the phone, action by action (19 December)

The owner's order, after Muse's S41: «رقم من ميرور مش بيمثل التليفون أسوأ من مفيش رقم». This is the audit of every action
that touches the phone: what the mirror claims, what the phone actually does, what the mirror can honestly claim, and
where the execution is tested instead.

| Action | What the mirror says | What the phone does | What the mirror can honestly say | Where execution is tested |
| --- | --- | --- | --- | --- |
| Open an app | `OPEN` for any name that is not a lookalike | opens it, or «مش لاقي تطبيق بالاسم ده» | `OPEN` only when the name is in its own table, `NOTHING` for a lookalike, **`PHONE`** for a name it has never heard of | `DEVICE_TESTS`: open واتساب / يوتيوب / كاميرا |
| A place inside an app | `OPEN` when the app after «في» is known | opens that app at that place | the same as an open, with the app after «في» doing the checking | `DEVICE_TESTS`: افتح البحث في التليجرام |
| A call | `CALL` when the target is a person's name, `ASK` otherwise | dials the contact, or asks «تكلم مين؟» when the name is nobody | **the reading**: it read a call to that name. Whether the name is a contact is the phone's | `DEVICE_TESTS`: كلم ماما (a real contact) |
| A message | `SEND` with the body, `ASK` with no body or no name | sends, or opens the chat | the reading, as above | `DEVICE_TESTS`: ابعت لماما إني وصلت |
| A screenshot | `SHOT` | Android 11+: the picture is saved; below it: «مش قادر» | the reading | `DEVICE_TESTS`: خد لقطة شاشة |
| Lock the screen | `LOCK` | locks with the admin permission, otherwise says where to turn it on | the reading | `DEVICE_TESTS`: اقفل الشاشة، الإذن، إلغاؤه |
| Undo | `CANCEL` | takes the last reminder back if there is one in five minutes, otherwise says there is nothing | the reading, and that the sentence asked to undo | `DEVICE_TESTS`: فكرني … ثم ارجع اللي عملته |
| A reminder / an alarm / a calendar entry | `REMIND` / `ALARM` / `CALENDAR` | sets it, or asks for the missing hour | the reading, and the question when something is missing | `DEVICE_TESTS`: تذكير متكرر يرن بعد إعادة التشغيل |

## What the number means, in one line

**The held-out number measures the reading, not the execution.** It says whether the app took the sentence for the right
request, and whether it asked when the request was incomplete. It does not say that an app opened, a message left, a
picture was saved, the screen locked, or a reminder rang - the phone is the only thing that can say those, and each one
has its own line in `DEVICE_TESTS`, listed and never counted as passed.

## Where the mirror was claiming an execution it could not know

- **An unknown app name** (S41): the mirror said `OPEN` for anything not a lookalike. Now: `KNOWN`, `NO`, `UNKNOWN`, and
  `UNKNOWN` is handed to the phone (`PHONE`), counted in its own column.
- **A place inside an app** read as one long app name: «افتح البحث في التليجرام» was handed to the phone before the fix.
  The app after «في» is the one the table checks, so it is an `OPEN` again.

## Where the mirror under-claims (the honest direction, and why it stays)

A call to a name the mirror does not know comes back `ASK`, while the phone may well find the contact and dial. The mirror
cannot know his contacts, so it does not claim the call happened; it says the reading was a call with a name it cannot
check. That is the same honesty as `PHONE`, in the other direction, and it is why the number is a floor on the reading,
never a promise about the phone.
