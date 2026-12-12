# Settings, hands, and the arithmetic of choosing an action

12 December 2026. He wants the app to work inside the phone's own settings and to move through the device as if it had
hands, with logic that is real rather than words on paper. This document starts with the settings table, because that
is the part that changes what the app can do this week, and ends with the decision rule written as something that can
be executed and tested.

Every API and permission below was checked against the Android reference on 12 December 2026, and anything I could not
check is marked *unverified*. The device is the one that matters: Oppo A1k, Android 9, API 28, ColorOS 6.0.1.

---

## 1. The settings table: what an ordinary app can change without touching the screen

| setting | API | permission | silent or panel | what API 28 does | verdict for us |
| --- | --- | --- | --- | --- | --- |
| **Wi-Fi on/off** | `WifiManager.setWifiEnabled(boolean)` | `CHANGE_WIFI_STATE` (normal, granted at install) | silent, **but see the version trap** | The method was deprecated in API 29, and the reference says that from Android 10 apps are not allowed to enable or disable Wi-Fi, and that **an app targeting Q or above gets a guaranteed failure**. On API 28 with a target of 28 or lower, it works | **Usable only if our targetSdk is 28.** That is a build fact we must confirm, and it decides whether Wi-Fi is a silent toggle or a panel |
| **Bluetooth on/off** | `BluetoothAdapter.enable()` / `disable()` | `BLUETOOTH_ADMIN` (normal) | silent on API 28, deprecated in API 33 | Works on Android 9. Google's own reference says Bluetooth "should never be enabled without direct user consent" and points to the `ACTION_REQUEST_ENABLE` dialog | **Usable, but the vendor tells us to ask first.** We ask, then call the API: a confirmation he sees, and no screen tapping |
| **Brightness** | `Settings.System.putInt(SCREEN_BRIGHTNESS, 1..255)` | `WRITE_SETTINGS`, a special access the user grants through `ACTION_MANAGE_WRITE_SETTINGS` | silent once granted | The key exists with the documented range 1 to 255, plus `SCREEN_BRIGHTNESS_MODE` for automatic brightness | **Two routes.** With the grant, the system brightness; without it, `WindowManager.LayoutParams.screenBrightness` changes only our own window, which is enough to dim what he is looking at and touches nothing else |
| **Volume** | `AudioManager.setStreamVolume` / `adjustStreamVolume` | none for ordinary streams; `ACCESS_NOTIFICATION_POLICY` once the change touches the ringer while do-not-disturb is on | silent | Works. The policy-related calls throw a `SecurityException` when notification-policy access is not granted, which the reference states explicitly | **Usable for media volume. The ringer is a different question and depends on DND state**, which we read first |
| **Do not disturb** | `NotificationManager.setInterruptionFilter` | `ACCESS_NOTIFICATION_POLICY`, a marker permission the user grants through `ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS` | silent once granted | `isNotificationPolicyAccessGranted()` tells us whether we may. Without it, the call throws | **Usable with his one-time grant**, and the app checks the grant rather than assuming it |
| **Rotation lock** | `Settings.System.ACCELEROMETER_ROTATION` (0 or 1) | `WRITE_SETTINGS` | silent once granted | The key exists | **System-wide needs the grant.** Without it, `setRequestedOrientation` can rotate our own screen only, which is not what he means by "قفل الشاشة" |
| **Airplane mode** | none that an ordinary app may call. `Settings.Global.AIRPLANE_MODE_ON` is a secure setting | `WRITE_SECURE_SETTINGS` | **panel only** | There is no public API for apps. The secure-settings write is not available to a sideloaded app, and this pass did not verify its exact protection level, so we plan as if it is unavailable, which is also what the phone will do | **Panel only:** `ACTION_AIRPLANE_MODE_SETTINGS` opens it for him, and we say what to press |
| **Mobile data** | `TelephonyManager.setDataEnabled` | system-level in the versions we care about | **panel only** | Marked unverified in this pass. The panel action `ACTION_DATA_ROAMING_SETTINGS` is verified | **Panel only**, and the app says so rather than trying |
| **Opening a settings panel** | `Settings.ACTION_WIFI_SETTINGS`, `ACTION_BLUETOOTH_SETTINGS`, `ACTION_SOUND_SETTINGS`, `ACTION_DISPLAY_SETTINGS`, `ACTION_AIRPLANE_MODE_SETTINGS`, `ACTION_DATA_ROAMING_SETTINGS`, `ACTION_APPLICATION_DETAILS_SETTINGS`, `ACTION_ACCESSIBILITY_SETTINGS`, `ACTION_MANAGE_WRITE_SETTINGS`, `ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS` | none | panel | All of these constants are in the Android reference, verified today | **Always available.** This is the fallback for every row above, and it is the only route for the two that have no API |

Three facts from that table decide the design more than the rest:

1. **The version trap on Wi-Fi.** `setWifiEnabled` fails permanently for an app targeting Android 10 or later, even when
   it runs on Android 9. So whether Wi-Fi is a silent toggle or a panel is decided by our `targetSdk`, not by his phone.
   That is a build fact to confirm before anyone writes the Wi-Fi path, and if we are targeting 29 or above the honest
   answer is the panel.
2. **Two settings are simply not ours.** Airplane mode and mobile data have no API an ordinary app may call. Saying so
   in the table is the point of the table: an agent that promises to toggle airplane mode and then fumbles through a
   settings screen is worse than one that opens the panel and tells him which switch to press.
3. **Three need a grant he gives once.** `WRITE_SETTINGS` (brightness, rotation), `ACCESS_NOTIFICATION_POLICY` (DND and
   the ringer). These are special accesses, granted through a settings screen, and an ordinary app can hold them. The app
   must check the grant at run time rather than remember it, because a system update or a "reset app preferences" clears
   it silently.

## 2. What must go through the screen, and the rule

Only two things must go through the screen: settings with no API (airplane mode, mobile data), and settings where the
API exists but our target version forbids it (Wi-Fi, if our target is 29 or above). Everything else in the table has an
API, and the rule follows:

> **A setting is changed by the API where one exists.** A tap on a settings screen is a guess about layout, wording,
> scroll position and OEM skin. An API call is not. The screen is the fallback for what the API cannot reach, never the
> default because it "also works".

The cost of getting this wrong is not aesthetic. On ColorOS the settings app is not the AOSP settings app: rows are
named differently, some switches sit behind sub-menus, and the same row moves between versions. A route built by tapping
is a route that breaks on the next update; a call to `setInterruptionFilter` breaks on nothing.

## 3. The part that is genuinely hands

Where the app must navigate a settings screen, the UI grammar does the work and the rules are the grammar's:

- **Screen type first.** A settings screen is a list of rows, some of which are switches, some of which open a
  sub-screen. That classification decides everything else: the primary action on a settings screen is the row, not a
  floating button, and there is no "submit".
- **Read the state before proposing a change.** A switch row carries a checked state in the tree. The agent reads it and
  proposes only if the state is not already what he asked for. Proposing "turn on Wi-Fi" when the switch is already on
  is a wrong action even though it changes nothing.
- **The postcondition is the switch's state after the tap, not the tap.** Verified by re-reading the row. If the row
  cannot be found again, the result is unknown and the app says so.
- **Never scroll-hunt for a destructive row.** "Reset", "Clear data", "Factory reset", "Uninstall" live on settings
  screens, and a settings screen is the one place where a wrong tap costs the most. The grammar's rule holds: a
  destructive candidate is never the default, and if it is the only candidate the app asks with the consequence named.
- **ColorOS names differ.** The Egyptian-Arabic labels of his build's settings app are unverified; the terminology
  dictionary records them as unverified until he confirms, and until then the app asks.

What it can do here: open the right panel, read a row's state, propose the one switch, verify the change, and say when
it cannot. What it cannot do: guarantee the row exists after a system update, or act on a settings screen whose tree is
empty (some OEM settings screens are custom-drawn, and then the answer is the panel plus his hand).

## 4. The arithmetic: a constrained optimisation, written so it can be tested

The decision is: choose the action with the highest expected utility **among the actions that survive the constraints**.
The order matters and it is not a weighted sum. Constraints filter; utility ranks. A high utility can never buy its way
past a constraint, which is the whole reason for writing it this way.

### 4.1 The hard constraints, as predicates over the evidence record

Each is a function of the proposed action `a` and the evidence record `e` that the decision already carries. All must be
true; if any is false the action is not admissible, whatever it scores.

| constraint | predicate | where the data comes from |
| --- | --- | --- |
| licensed by the sentence | `licensed(a, sentence)` true only if the words of his sentence name the object and the commitment of `a` | the restatement in step 2 of the reasoning format |
| evidence present and consistent | `status(e) in {verified, partial}` and not `conflicting` | the evidence record's status vocabulary |
| confidence sufficient | `confidence(entry) >= threshold(a)`, where the threshold is 0.70 for external-irreversible and 0.40 for read-only | the knowledge base entry |
| irreversible implies confirmed | `irreversible(a) => confirmed_by_him(a)`, and the confirmation names the consequence | the confirmation record |
| not destructive unless named | `destructive(a) => named_in_sentence(a)` | the terminology dictionary's reversibility field |
| policy clean | `passes_ethics(a)` | the ethics layer, 30/30 and 0/30 |
| within budget | `steps_used + cost(a) <= 8` and the language layer stayed under 120 ms | the run log |

If the admissible set is empty, the outcome is `ask` or `refuse`. There is no "best available" fallback, because the
fallback is how a system talks itself into the action it wanted.

### 4.2 The utility, as what it actually is for him

For an admissible action:

```
U(a) = P(ok | a, e) * V(a)  -  (1 - P(ok | a, e)) * C(a) * (1 - rho(a))
```

- **P(ok | a, e)** is the success probability, estimated from the entry's own counters with a prior: `(ok + 1) / (ok +
  failed + 2)`. A route with four confirmations and no failures gives 5/6, and a fresh one gives 1/2. That is why a
  proven route beats a plausible one without anyone writing a rule about it.
- **V(a)** is what the action is worth when it works: the user-visible benefit, in a small table per action class (a
  message sent, a status posted, a call placed, a setting changed). It is a constant, not a guess at run time.
- **C(a)** is what it costs when it is wrong: money spent, a message to the wrong person, a setting changed that he did
  not want, a deleted item. Also a per-class constant.
- **rho(a)** is how well he can check the result himself, from 0 to 1. This is the term that makes the formula his and
  not a textbook's: a wrong action he can see and undo costs him far less than a wrong action he cannot detect. A
  visible setting change is checkable (rho near 0.9); a message sent to the wrong Samar is not (rho near 0.1).

So the cost of being wrong is multiplied by how invisible the wrongness is. That single factor is why "send a message"
must score lower than "change a setting" even when both are easy, and it is the arithmetic form of the sentence in the
digest: the confirmation names the consequence, because the consequence is the thing he cannot check afterwards.

### 4.3 What is computable on the phone, and what is only discipline

**Computable, in microseconds.** The constraint predicates are boolean tests over a record we already hold. The utility
is three multiplications and a table lookup. `P(ok)` is integer division over two counters. All of it fits inside the
120 ms language budget with room to spare, and none of it needs a model.

**Discipline, not arithmetic.** Three things the formula cannot enforce by itself:

1. That `licensed(a, sentence)` is really computed from his words. A predicate that returns true because the action
   looks helpful is the failure this whole design exists to prevent.
2. That the constants in V and C were chosen by someone with the authority to choose them, and not tuned down until an
   action became admissible. They are constants in a table in the repository, changed only with a logged reason.
3. That `rho` is an honest estimate of what he can check, not what we wish he could check. An action whose effect he
   cannot see must not be given a high rho because we verified it ourselves.

The formula is therefore two things at once: a real computation for the parts that can be computed, and a written
discipline for the three inputs that a phone cannot compute and a person must own.

### 4.4 What the arithmetic buys, and what it does not

It buys: a single place where "should I?" is answered, a ranking that prefers proven routes without a special rule, and
a cost term that encodes his inability to check rather than leaving it as a value the team remembers. It also makes the
constraint set testable: every predicate is a function with a truth value, so a test can assert that an unlicensed
action is inadmissible even when its utility is enormous.

It does not buy: better estimates. P(ok) is only as good as the counters, and the counters only exist after the device
runs. Until then the utility is a formula waiting for its inputs, which is honest, and better than a number invented to
fill the table.

---

## خلاصة بالعربي

قبل الكلام عن "إيد" بتشتغل على الشاشة، فيه حاجات كتير في التليفون بتتغير من غير ما نلمس الشاشة خالص، ودي اللي لازم
نبدأ بيها.

١- الواي فاي: فيه دالة بتشغله وتقفله من غير شاشة، ومحتاجة إذن عادي بياخده البرنامج وقت التثبيت. بس فيه شرط: من أندرويد
١٠ الشرط اتغير، والبرنامج اللي مستهدف نسخة ١٠ أو أعلى بيفشل دايمًا حتى لو التليفون نفسه أندرويد ٩. يعني الموضوع
بيتحدد من إعدادات البناء بتاعتنا مش من تليفونه، ولازم نتأكد منها.

٢- البلوتوث: شغال على أندرويد ٩، بس جوجل نفسها بتقول ما يتشغّلش من غير موافقة صريحة، فإحنا بنسأله الأول وبعدين
ننفذ.

٣- الإضاءة والتدوير: محتاجين إذن خاص بياخده من شاشة إعدادات مرة واحدة. ومن غير الإذن، نقدر نغيّر إضاءة شاشتنا إحنا بس.

٤- الصوت: عادي. لكن الجرس وعدم الإزعاج محتاجين إذن تاني، ومن غيره بيرمي خطأ.

٥- الطيران والبيانات: مفيش دالة مسموحة لتطبيق عادي. الحل الوحيد إننا نفتحله الشاشة ونقوله يدوس فين، ونقولها له كده
بصراحة بدل ما نحاول ونلف.

٦- القاعدة: لو فيه دالة، نستخدم الدالة. الدوس على شاشة إعدادات تخمين في الشكل والكلام، والدالة مش تخمين. والشاشة
بتبقى الحل بس لما مفيش دالة.

٧- ولما نضطر نشتغل على الشاشة: نقرأ حالة الزرار قبل ما نقترح، والنتيجة هي حالة الزرار بعد الدوس مش الدوس نفسه،
وما نلفّش ندور على "حذف البيانات" أو "استعادة ضبط المصنع" في قايمة.

٨- والحساب اللي طلبه: بنختار أعلى منفعة، بس بعد ما نشيل كل اللي ممنوع. المنفعة = احتمال النجاح × قيمتها، ناقص
احتمال الغلط × تكلفتها × (١ − قدرته إنه يشوف الغلط). يعني الغلطة اللي مش هيشوفها بتتحسب أغلى، ودي بالظبط سبب إن
تأكيدنا بيقول النتيجة مش اسم الزرار.

٩- اللي بيتحسب على التليفون فعلًا: كل الشروط والقيم، في ميكروثانية. واللي مش بيتحسب: إن الشروط دي بتتكتب بأمانة،
وإن الأرقام اللي في الجداول محدش نزّلها عشان يخلّي فعل معين يعدي.
