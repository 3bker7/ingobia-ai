# Route candidates for Ingobia AI — every one UNVERIFIED

Prepared for Ahmed Nasr / Ingobia AI. Head reviewed: `36c99e0` (5.33, versionCode 65). Nothing in this file has run on a phone.

## How to read this

**The format.** A route is one JSON object: `pkg` plus at most 8 steps, each step carrying only the seven keys the parser accepts — `tap_id`, `tap_role`, `tap_cell`, `expect_id`, `expect_role`, `expect_gone`, `why`. Anything else is refused by `RoutePlan.parse` (`src/ai/ingobia/voice/RoutePlan.java:57-88`). A step needs either a `tap_id` or a `tap_role` with a `tap_cell` on the 6×10 grid, an expectation the phone can check, and a `why` of at most 120 characters. `RouteGate` also refuses a plan whose package is not the app in front, whose first target is not on the screen right now, or whose consecutive steps repeat the same target (`RouteGate.java:155-178`).

**The stopping rule, which is now part of every route.** A route ends exactly where the sentence ends, never one step further. «افتح واتساب وشات سمر» opens Samer's chat and stops; it does not type and it does not send. Each route below therefore carries three extra lines that are *not* part of the JSON: the sentence that ends the route, the number of the last step for that sentence, and the sentence the app says at that point.

**The four states a route can be in.**

| State | Means |
| --- | --- |
| UNVERIFIED | Produced by a model from a description or from memory. Nobody has seen the screen. Every route in this file is here. |
| PROPOSED | The package and the first target were checked against the screen in front at the moment it was proposed (`RouteGate`). |
| OBSERVED | The phone ran it once and every expectation was met (`RouteExec` returns `learnable=true`). Usable only behind a confirmation. |
| CONFIRMED | Three observations. Acts without a button. |

Only the app's own explorer can move a route from UNVERIFIED to OBSERVED, and only a run whose every expectation was met may be stored (`RouteExec.java:35-61`, `ConfirmRoute.java:141-145`). A model's plan that has never been run is a guess about what is on a screen, and a guess is the failure this app exists to prevent.

**What I checked, and with what.** I wrote a checker that mirrors `RoutePlan.parse` rule for rule (`/downloads/routes/check_plan.py`, results in `/downloads/routes/check_results.json`). "Shape ok" means the app's parser would accept the plan; it says nothing about whether the taps land anywhere real. Every expectation in these plans is a role only, which the parser accepts but which is satisfied by any node of that class already on the screen — so a step that did nothing can still count as landed (finding S5 of the audit). I mark that on every route.

---

## Part 1 — The app list

### 1.1 Egypt, by actual use

Source: Similarweb, "Top Apps Ranking — Most Popular Apps in Egypt", Android, **last updated 9 December 2026**, read today: https://www.similarweb.com/top-apps/google/egypt/top-free/ . Similarweb's usage rank is its own panel-based estimate, not a published MAU figure; it is the most current per-country ranking I could fetch, and it is a ranking, not a count.

"Dict" means the package name is in the app's own shipped dictionary (`assets/apps.json`), which is the list the app itself resolves names against. "Play" means I read the package id off a Google Play listing URL today. "Not verified" means I did not confirm it and you should not treat it as fact. "System" means a vendor app with no single public package — it differs per device and must be read on his phone.

| # | App | Package | How known | Lite / other version |
| --- | --- | --- | --- | --- |
| 1 | WhatsApp | com.whatsapp | dict | WhatsApp Business `com.whatsapp.w4b` (dict) |
| 2 | Google Chrome | com.android.chrome | dict | — |
| 3 | Google | com.google.android.googlequicksearchbox | dict | Google Go (not verified) |
| 4 | YouTube | com.google.android.youtube | dict | YouTube Go — discontinued, not verified |
| 5 | Facebook | com.facebook.katana | dict | Facebook Lite `com.facebook.lite` (dict) |
| 6 | Truecaller | com.truecaller | Play | — |
| 7 | Samsung One UI Home | — | system | launcher, Samsung only |
| 8 | Phone by Google | com.google.android.dialer | not verified | the device's own dialer is a different app |
| 9 | TikTok | com.zhiliaoapp.musically | dict | TikTok Lite (package not verified) |
| 10 | Telegram | org.telegram.messenger | dict | Telegram X (not verified) |
| 11 | Messenger | com.facebook.orca | dict | Messenger Lite — withdrawn by Meta, not verified |
| 12 | Instagram | com.instagram.android | dict | — |
| 13 | ChatGPT | com.openai.chatgpt | Play | — |
| 14 | Clock (Samsung) | — | system | — |
| 15 | OPPO Photos | — | system | ColorOS gallery |
| 16 | Google Messages | com.google.android.apps.messaging | not verified | — |
| 17 | Clock (ColorOS) | — | system | — |
| 18 | Snapchat | com.snapchat.android | Play | — |
| 19 | Google Play services | com.google.android.gms | not verified | — |
| 20 | Google Drive | com.google.android.apps.docs | dict | — |
| 21 | InstaPay | com.egyptianbanks.instapay | Play | — |
| 22 | Gmail | com.google.android.gm | dict | — |
| 23 | WhatsApp Business | com.whatsapp.w4b | dict | — |
| 24 | Ana Vodafone | com.emeint.android.myservices | Play | — |
| 25 | Google Maps | com.google.android.apps.maps | dict | — |
| 26 | Contacts (Google) | com.google.android.contacts | not verified | — |
| 27 | Lock Screen Magazine (HeyTap) | — | system | OPPO/Realme |
| 28 | Samsung Calculator | — | system | — |
| 29 | Google Photos | com.google.android.apps.photos | not verified | — |
| 30 | Global Search (HeyTap) | — | system | OPPO/Realme |

Below the cut, from the same table: Samsung Notes 31, Samsung My Files 32, Samsung Browser 33, Spotify 34 (`com.spotify.music`, dict), My etisalat 35 (`com.etisalat`, Play), Acrobat Reader 36, LinkedIn 37, Pinterest 38, WPS Office 39, Orange Max it 40 (`com.orange.mobinilandme`, Play), Clock (Google) 41, Lark Player 42, Samsung Calendar 43, X 44, **Facebook Lite 45** (`com.facebook.lite`, dict), My WE 46 (`com.ucare.we`, Play), Brave 47, My Files (ColorOS) 48, Google Calendar 49, Google Translate 50, **TikTok Lite 51**.

Two things worth saying plainly about this table. First, six of the top thirty are vendor apps (Samsung or ColorOS), which means the ranking is a mix of devices, not his phone. Second, ChatGPT is 13th in Egypt by usage, above Snapchat and Gmail's neighbours — an assistant that answers questions is not a niche here.

### 1.2 The Arab world

There is no published "top apps in the Arab world" ranking I could find that is current and checkable. So I built one from Similarweb's per-country usage rankings for the five largest Arab internet populations, all **read today, dated 9 December 2026**:

- Saudi Arabia https://www.similarweb.com/top-apps/google/saudi-arabia/top-free/
- UAE https://www.similarweb.com/top-apps/google/united-arab-emirates/top-free/
- Morocco https://www.similarweb.com/top-apps/google/morocco/top-free/
- Algeria https://www.similarweb.com/top-apps/google/algeria/top-free/
- Egypt (table above). Iraq's page did not return, so it is missing.

Ordered by how many of the five have it in the top 25, then by best rank. The numbers are the rank in each country, in the order above.

| # | App | SA | AE | MA | DZ | EG | Package | Variant |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | WhatsApp | 1 | 1 | 1 | 2 | 1 | com.whatsapp | WhatsApp Business |
| 2 | Facebook | 2 | 2 | 6 | 8 | 5 | com.facebook.katana | Facebook Lite |
| 3 | Instagram | 6 | 3 | 2 | 3 | 12 | com.instagram.android | — |
| 4 | YouTube | 3 | 5 | — | — | 4 | com.google.android.youtube | — |
| 5 | Google | 4 | 4 | — | — | 3 | com.google.android.googlequicksearchbox | Google Go |
| 6 | Chrome | 8 | 6 | — | — | 2 | com.android.chrome | — |
| 7 | TikTok | 9 | 11 | 8 | 7 | 9 | com.zhiliaoapp.musically | TikTok Lite (4th in Morocco and Algeria) |
| 8 | Messenger | 7 | 16 | 5 | 5 | 11 | com.facebook.orca | — |
| 9 | WhatsApp Business | 11 | 9 | 11 | 11 | 23 | com.whatsapp.w4b | — |
| 10 | Snapchat | 14 | 18 | 9 | 12 | 18 | com.snapchat.android | — |
| 11 | imo | 5 | 10 | — | — | — | com.imo.android.imoim | imo beta, `com.imo.android.imous` (separate listing) |
| 12 | Telegram | 19 | — | 16 | 16 | 10 | org.telegram.messenger | — |
| 13 | Facebook Lite | 21 | — | 5 | 11 | 45 | com.facebook.lite | — |
| 14 | ChatGPT | — | 22 | 7 | 1 | 13 | com.openai.chatgpt | — |
| 15 | Temu | — | 8 | — | — | — | com.einnovation.temu | — |
| 16 | botim | — | 14 | — | — | — | im.thebot.messenger | — |
| 17 | Truecaller | — | — | — | 19 | 6 | com.truecaller | — |
| 18 | Spotify | — | — | 12 | 15 | 34 | com.spotify.music | — |
| 19 | CapCut | — | — | 16 | 17 | — | com.lemon.lvoverseas | — |
| 20 | inDrive | — | — | 17 | — | — | sinet.startup.inDriver | — |

What the shape says: the Gulf is WhatsApp + Facebook + Instagram + imo, North Africa is WhatsApp + Instagram + Facebook Lite + TikTok Lite, and ChatGPT is 1st in Algeria and 7th in Morocco — higher than in Egypt. A voice assistant that can open and drive these is aimed at the right apps; the lite builds are not an afterthought in the Maghreb, they are the default.

### 1.3 Global, the ones that matter

Downloads for 2025, from Business of Apps "Most Popular Apps", **updated 24 March 2026**, sources Appfigures/AppMagic: https://www.businessofapps.com/data/most-popular-apps/

| # | App | 2025 downloads (m) | Package |
| --- | --- | --- | --- |
| 1 | ChatGPT | 770 | com.openai.chatgpt |
| 2 | TikTok | 644 | com.zhiliaoapp.musically |
| 3 | Instagram | 521 | com.instagram.android |
| 4 | Facebook | 431 | com.facebook.katana |
| 5 | WhatsApp | 405 | com.whatsapp |
| 6 | Temu | 363 | com.einnovation.temu |
| 7 | Google Gemini | 354 | com.google.android.apps.bard |
| 8 | CapCut | 334 | com.lemon.lvoverseas |
| 9 | Telegram | 297 | org.telegram.messenger |
| 10 | Snapchat | 275 | com.snapchat.android |
| 11 | Threads | 274 | not verified |
| 12 | WhatsApp Business | 247 | com.whatsapp.w4b |

Downloads are not use, and this table is downloads. For use, the most recent figure I have is Statista's February 2025 order by monthly active users — TikTok, WhatsApp, Instagram, YouTube, Facebook — quoted by ITP.net on 16 April 2025 (https://www.itp.net/edge/most-popular-apps-arab-internet-users-2025). I did not find a 2026 MAU table I could verify, so I am not inventing one.

---

## Part 2 — Route candidates, one section per app

Every plan below is Gemini's, asked in a fresh session on 12 December 2026 with no screenshot and no screen tree, then split per sentence and checked against `RoutePlan.parse`. Its own words are kept; where I judged a step wrong I say so. **All UNVERIFIED.**

### 2.1 Facebook — `com.facebook.katana`

**Route A — «انشر بوست على فيسبوك»** (post)

```json
{"pkg":"com.facebook.katana","steps":[
{"tap_id":"","tap_role":"field","tap_cell":"2,1","expect_id":"","expect_role":"field","why":"بيدوس على خانة الكتابة في فيسبوك عشان يفتح مكان كتابة البوست"},
{"tap_id":"","tap_role":"field","tap_cell":"2,3","expect_id":"","expect_role":"field","why":"بيدوس على مساحة النص عشان يبدأ كتابة البوست"},
{"tap_id":"","tap_role":"button","tap_cell":"5,0","expect_id":"","expect_role":"list","why":"بيدوس على زرار النشر عشان ينزل البوست ويرجع للخلاصة"}]}
```

- Ends at: step 3. Says there: «نشرت البوست على فيسبوك، تحب أعمل حاجة تانية؟»
- Parse: **shape ok**, 3 weak expectations. Gemini's basis: «معرفة عامة عن واجهة تطبيق فيسبوك التقليدية من غير شاشة أو شجرة عناصر قدامي.»
- Must be confirmed on the phone: that Facebook is on the feed and a composer entry is where it thinks.
- My judgement: step 1 is wrong in kind. The composer is opened by tapping the "what's on your mind" **button**, not a text field — there is no editable field on the feed. A `field` tap at 2,1 will find nothing editable and the step fails its expectation, so it stops rather than posting the wrong thing. Fix: `tap_role":"button"` with a real id from the phone.
- Step 3's expectation (`list`) is true on any feed: it cannot prove the post left.

**Route B — «اكتب تعليق على بوست»** (comment)

```json
{"pkg":"com.facebook.katana","steps":[
{"tap_id":"","tap_role":"group","tap_cell":"2,4","expect_id":"","expect_role":"list","why":"بيدوس على البوست عشان يفتحه ويشوف التعليقات"},
{"tap_id":"","tap_role":"field","tap_cell":"2,8","expect_id":"","expect_role":"field","why":"بيدوس على خانة التعليق عشان يكتب رد على البوست"}]}
```

- Ends at: step 2. Says there: «فتحت البوست ووقفت عند خانة التعليق، تحب أكتب تعليق؟»
- Gemini deleted its own send-comment step when given the stopping rule, and said so: «حذفت خطوة الضغط على زرار إرسال التعليق لأن المطلوب كان اكتب تعليق مش إرساله.» That is the rule applied correctly.
- Parse: **shape ok**, 2 weak expectations. Basis: general knowledge.
- My judgement: step 1 taps a `group` — which is most of the screen — at 2,4, and expects a `list`. On a feed both are true before the tap, so this step can "succeed" without opening anything, and then step 2 types into whatever field is on the feed (the composer), which would start a post instead of a comment. This is the one plan in the file that could plausibly put his words in the wrong place. It must not be trusted until a real post id or a real comment-box id is read off the screen.

### 2.2 Facebook Lite — `com.facebook.lite`

Same two routes, same steps and same judgement as 2.1, with `pkg` = `com.facebook.lite`. Gemini's basis: «معرفة عامة عن واجهة فيسبوك لايت وتوزيع أزراره الأساسية من غير فحص مباشر للشاشة.» Closings: post — «نزلت البوست في فيسبوك لايت، عايز حاجة تانية؟»; comment — «دخلت على البوست ووقفت على خانة التعليق، أكتب تعليق؟» Lite is a different UI from katana and nothing transfers between them; the identical cells are Gemini's assumption, not evidence.

### 2.3 The phone's notes app (ColorOS)

```json
{"pkg":"","steps":[
{"tap_id":"","tap_role":"button","tap_cell":"5,9","expect_id":"","expect_role":"field","why":"بيدوس على زرار إنشاء ملاحظة جديدة عشان يفتح صفحة الكتابة"},
{"tap_id":"","tap_role":"field","tap_cell":"2,3","expect_id":"","expect_role":"field","why":"بيدوس على مساحة كتابة الملاحظة عشان يبدأ يكتب"}]}
```

- Ends at: step 2. Says there: «فتحت ملاحظة جديدة ووقفت على الكتابة، تحب أكتب إيه؟»
- Parse: **REFUSED** — `pkg` is empty. Gemini does not know the package and refused to invent one: «اسم الحزمة محتاج يتقرأ من التليفون.»
- Must be confirmed: the package (ColorOS Notes is a vendor app; it is not in the shipped dictionary), then one screen capture of the list.
- My judgement: the shape is right for a notes app (new-note button bottom right, then the body). The cells are guesses. The second expectation (`field` after tapping a field) cannot distinguish "the editor opened" from "the field was already there".

### 2.4 The store app (Ingobia Merchants) — no plan

Gemini: `{"pkg":"","steps":[]}` — «معنديش شاشة أو شجرة عناصر لبرنامج Ingobia Merchants ومش هخترع ids.» Refused, correctly. Needed: the package from his phone and one capture of the items screen. I have no screen either, and I will not write steps for our own app from memory of its sections.

### 2.5 The expenses app (Ingobia) — no plan

Same refusal: «معنديش شاشة أو وصف تفصيلي لعناصر برنامج Ingobia للمصاريف ومش هخترع ids.» One thing I can add that Gemini could not know: this app is a web app in an Android wrapper, so its accessibility nodes are WebView content, not Android view ids. An id-based plan for it will not work at all; it needs role+cell or a real capture of what the WebView exposes.

### 2.6 Calls / the dialer — package unknown

```json
{"pkg":"","steps":[
{"tap_id":"","tap_role":"button","tap_cell":"5,9","expect_id":"","expect_role":"field","why":"بيدوس على زرار فتح لوحة الأرقام عشان يكتب رقم تليفون"},
{"tap_id":"","tap_role":"button","tap_cell":"0,6","expect_id":"","expect_role":"field","why":"بيدوس على رقم من لوحة الاتصال عشان يبدأ كتابة الرقم"}]}
```

- Ends at: step 2. Says there: «فتحت لوحة الاتصال وبدأت أكتب الرقم، أكمل؟»
- Parse: **REFUSED** — empty `pkg`.
- My judgement: this route should not exist. Dialling is already native and confirmed (`ACTION_CALL` behind `ConfirmCall`, with the number resolved from his contacts). A route that taps digits on a keypad is strictly more dangerous than what is shipped: it can dial a wrong number that no contact check ever saw. Keep the native path.

### 2.7 WhatsApp — `com.whatsapp`

```json
{"pkg":"com.whatsapp","steps":[
{"tap_id":"","tap_role":"button","tap_cell":"4,0","expect_id":"","expect_role":"field","why":"بيدوس على أيقونة البحث في واتساب عشان يفتح شاشة البحث"}]}
```

- Ends at: step 1. Says there: «فتحت شاشة البحث في واتساب، عايز أبحث عن إيه؟»
- Parse: **shape ok**, 1 weak expectation. Basis: general knowledge of the WhatsApp toolbar.
- My judgement: WhatsApp is the app we already drive with real ids and a real state machine (`stepMessage`, `postStatus`). A route for search is not needed for send or status, and the chat search is reached by the toolbar search icon, which the shipped code already knows how to find by id. This route adds nothing but a guess.

### 2.8 Camera — package unknown

One step, tap the shutter at 2,8, expect an `image`. Closes with «صورت اللقطة بالكاميرا، تحب تشوفها ولا أعمل حاجة تانية؟» Parse: **REFUSED** (no package). My judgement: do not build this route. A blind shutter press on an unknown viewfinder is exactly a press with no verification, and Gemini said the same in its own words: «الكاميرا محتاجة معاينة بصرية حقيقية مش ضغطة عمياء.»

### 2.9 Clock and alarm — package unknown

One step, "add alarm" at 5,0 expecting a `group`. Closes with «فتحت شاشة عمل منبه جديد، تحب أضبطه على كام؟» Parse: **REFUSED** (no package). My judgement: the expectation is `group`, which is true on the alarm list before the tap, so the step cannot tell whether anything opened. The native alarm path (`ACTION_SET_ALARM`, already shipped through `Assist`) sets a time the phone parses; a route that taps a clock face cannot.

### 2.10 Calculator — package unknown

One step, press a digit at 0,7 expecting `text`. Parse: **REFUSED** (no package). My judgement: worthless as a route. Opening the calculator is one `OPEN`, and pressing a digit proves nothing. `Calc` already evaluates expressions locally.

### 2.11 Torch — refused

Gemini: `{"pkg":"","steps":[]}`, with the right reason: «الكشاف غالباً يكون مفتاحاً سريعاً في لوحة الإشعارات أو تطبيق منفصل غير معروف اسمه أو عناصره.» The torch is a system action (`CameraManager.setTorchMode`), already shipped as TORCH. A route is the wrong mechanism.

---

## Part 3 — Coverage, and how the corpus stops being a pile of guesses

### 3.1 The goal matrix

Coverage is measured in goals, not routes. For each app in Part 1, the goals that make sense, and the state of each. `—` means nothing yet; `G` means a Gemini guess only (Part 2b, no source); `T` means a NotebookLM template with a named source per stage (Part 2c/2d); `N` means it should stay the app's native path, not a route.

| App | open | search | compose | post | comment/reply | back | Note |
| --- | --- | --- | --- | --- | --- | --- | --- |
| com.facebook.katana | G | — | G | G | G | — | comment route can type into the feed composer (2.1) |
| com.facebook.lite | G | — | G | G | G | — | same shape assumed, not evidence |
| com.instagram.android | G | G | G | G | G | — | Gemini guesses only, no NotebookLM round yet |
| com.zhiliaoapp.musically | G | G | — | — | G | — | Gemini guesses only, no NotebookLM round yet |
| com.whatsapp | T | — | T | T | — | — | status flow templated from help pages + 1 video; search / reply / back came back «مش في المصادر» |
| com.whatsapp.w4b | — | — | — | T | — | — | catalog-to-status and business profile templated; rest missing |
| com.facebook.orca | T | T | T | T | — | — | video-first: login wall, 2 permission prompts, chat list named; reply/back missing |
| org.telegram.messenger | — | — | — | — | — | — | sources ingested, question did not submit — nothing covered |
| com.snapchat.android | — | — | — | — | — | — | not asked yet |
| com.google.android.youtube | — | — | — | — | — | — | not asked yet |
| notes (ColorOS) | — | — | G | — | — | — | package unknown |
| store app (ours) | — | — | — | — | — | — | refused: no screen |
| expenses app (ours) | — | — | — | — | — | — | refused: no screen; WebView content |
| dialer | N | — | — | — | — | — | native ACTION_CALL is safer |
| camera | — | — | — | — | — | — | blind shutter: do not build |
| clock / alarm | N | — | — | — | — | — | native ACTION_SET_ALARM |
| calculator | N | — | — | — | — | — | Calc evaluates locally |
| torch | N | — | — | — | — | — | system action |
| play store (com.android.vending) | — | — | — | — | — | — | not asked yet |
| gmail (com.google.android.gm) | — | — | — | — | — | — | not asked yet |
| google maps | — | — | — | — | — | — | not asked yet |

So the honest coverage number today is **8 goals with a candidate, 0 verified**. The volume he asked for is not here yet, and the reason is not laziness: a model with no screen can only produce role+cell guesses, and every one of those is the same guess whether it comes in a batch of ten or a thousand. What the batch buys is the *shape* of the coverage — which apps need which goals — and that is what the matrix is for.

### 3.2 What can be checked from a screen tree alone

No run, no tap, no risk. A capture of the screen in front (what `WhatsAppStatusService.capture` and `SkelBuild` already produce) is enough to settle:

1. **Package.** The plan's `pkg` equals the package of the screen in front (`RouteGate` WRONG_APP).
2. **First target present.** Step 1's `tap_id` is on the screen, or its `tap_role`+`tap_cell` names a node that exists there (`RouteGate.present`).
3. **Expectation strength.** An `expect_id`, or an `expect_role` with an `expect_gone`, or nothing. A role-only expectation must be rejected at review time, not accepted and then "verified" by a run that could not tell the difference (audit S5).
4. **Shape.** Steps, keys, `why` length, the seven keys only, no forbidden root keys.
5. **Loop.** Two consecutive steps with the same target (`RouteGate` LOOP).
6. **Sentence vs target.** The `why` he reads must name the thing the id names — the overlap refusal added in 5.37. This is the check that would have caught Gemini's comment route: the sentence says "the comment box", the target is a `group` at 2,4.

A route that fails any of these never reaches a phone. That is the cheap filter, and it removes most of what a model invents.

### 3.3 What only a device run can settle

1. Whether the node is really clickable and really the one the plan meant — the screen tree says so, but only the run proves the tap lands.
2. Whether the screen after the tap satisfies the expectation (`RouteExec` → `Expect.check`).
3. Whether the app is still in front at the moment of the tap. Today `tap()` does not check the package (audit S2); until that is fixed, a run is the only thing that catches a changed foreground.
4. Timing: the settle window, the 6 s send window, the retry budget.
5. Whether the flow is still the same after an app update.

### 3.4 How a route that fails is dropped and recorded

- The run returns `learnable=false` at the first miss, and **nothing is stored** (`RouteExec.java:35-61`). The route stays a candidate, never becomes a route.
- The failure is written with: the app package, the **versionCode** of the app that was on the phone, the screen digest, the step number, the expectation that failed, and the sentence he was given. A verdict is only valid for that version — an app update drops stored routes to PROPOSED (`Routes.appUpdated`) and must also expire the rejection, or a route that was right in 5.32 is dead forever.
- Two failures on the same screen in one session stop the app asking for that screen (`RouteSession`). Its success reset is broken today — `noteSuccess` is called with a null screen (audit S12) — so a screen can stay refused after a success; fix that before the corpus is run at volume, or the corpus will poison itself.
- A route that fails the *static* checks is never run at all: it is recorded as REFUSED-STATIC with the reason, and it does not consume a device run.
- The corpus row moves only forward on evidence: UNVERIFIED → (static pass) PROPOSED → (one run, all expectations met) OBSERVED → (three observations, in three sessions once S3 is fixed) CONFIRMED. Any failure sends it back to UNVERIFIED with the reason attached; two failures on the same versionCode mark it DEAD for that version.

### 3.5 The order to verify, and what never to verify

1. **First**: the apps with no native path and a cheap failure — notes, the store app, the expenses app. A wrong tap there costs a screen, not a post.
2. **Then**: Facebook and Facebook Lite, where a wrong tap publishes something.
3. **Never as a route**: calls, the torch, the alarm, the calculator, WhatsApp send and status. Each already has a native path that is confirmed, typed and reversible; a route that taps a keypad or a shutter is strictly more dangerous than the code that exists. If a route is ever wanted for these, it is for the *screen* (open the app), not for the action.
4. **Never in a route**: a step that types into a field the plan did not name as a search or comment field; a tap on anything outside a navigation allowlist (audit S1 is exactly this hole); a route that continues past the sentence.

### 3.6 ChatGPT, plainly

No ChatGPT output exists today: its attachment quota is exhausted until about 22:23 tonight, so nothing of its work is in this file. When it does produce logic or code it arrives as a proposal to review and measure, never to apply, and I will say which of its suggestions I judge wrong and why. Two classes I will reject on sight, with the reason: any plan that taps by an id with no expectation to check it against (that is a press nobody can verify, audit S1), and anything that lets a route act without the button (audit S3 — the three-session rule is not implemented, so "confirmed" today means "three runs in one sitting").

---

## Part 4 — Sources

- Egypt ranking: https://www.similarweb.com/top-apps/google/egypt/top-free/ — Similarweb, "Most Popular Apps in Egypt", Android, last updated 9 December 2026, read 12 December 2026.
- Arab world: the same Similarweb table for Saudi Arabia, the UAE, Morocco and Algeria (URLs in 1.2), all read 12 December 2026. Iraq's page did not load. The ordering is mine, computed from those five tables; the numbers are theirs.
- Global downloads: https://www.businessofapps.com/data/most-popular-apps/ — Business of Apps, updated 24 March 2026, 2025 download figures from Appfigures/AppMagic.
- Global MAU order (February 2025): https://www.itp.net/edge/most-popular-apps-arab-internet-users-2025 — ITP.net, 16 April 2025, quoting Statista.
- Egypt platform reach (Facebook 51.6m, TikTok 48.8m users at end-2025): https://datareportal.com/reports/digital-2026-egypt — DataReportal, "Digital 2026: Egypt", published 8 November 2025.
- Package ids marked "Play" were read off Google Play listing URLs today: `com.truecaller`, `com.egyptianbanks.instapay`, `com.emeint.android.myservices`, `com.etisalat`, `com.orange.mobinilandme`, `com.ucare.we`, `com.einnovation.temu`, `com.lemon.lvoverseas`, `com.openai.chatgpt`, `com.google.android.apps.bard`, `com.snapchat.android`, `sinet.startup.inDriver`, `im.thebot.messenger`.
- Package ids marked "dict" come from the app's own `assets/apps.json`.
- Route format and every rule quoted here: `src/ai/ingobia/voice/RoutePlan.java`, `RouteGate.java`, `RouteExec.java`, `RouteRun.java`, `Expect.java`, `Skel.java`, `RouteState.java`, `Routes.java` at commit `36c99e0`.
- Gemini's words: session https://gemini.google.com/app/30d5f2a151f7a554, 12 December 2026, two prompts (the goals, then the stopping rule). It produced 10 plans and refused 4 apps. No screenshot and no screen tree were given to it, by design.

**Nothing in this file is a verified route. The only thing that can make one is a run on his phone whose every expectation was met.**

---

## Part 2b — Templates from Gemini: shape only, no taps

Asked 12 December 2026, in a fresh chat, for the screen kinds per goal rather than for taps. Kept in its own words, lightly trimmed of repeated headers. **Based on its own memory of these apps, not on any screen of his** — so it is a template layer, not a route. Where it names a button or a place, that is a note about the shape, not a step. Nothing here is a step and nothing here may be turned into one without a device capture.


تمام يا صاحبي، ركز معايا على الكلام ده عشان يظبط معاك المسارات شاشة بشاشة ومن غير لف ودوران.
كل عنصر في سطر لوحده عشان الدنيا تبقى رايقة ومنظمة قدام عينك.

1. فيسبوك
هدف open

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة التحميل أو البداية الخاصة بالتطبيق.

بعدها بتفتح الشاشة الرئيسية اللي فيها الخلاصة العامة للمنشورات.

المستخدم بيشوف المنشورات والصور والفيديوهات وكروت التفاعل.

كإجراء عام، المستخدم بيفتح البرنامج وبيشوف الواجهة الرئيسية قدامه من غير ما يضغط على منشور بعينه.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور الشاشة الرئيسية للبرنامج بشكل كامل وقابل للتصفح.

فتح منشور معين أو الدخول على بروفايل مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو أول تشغيل، ممكن تظهر شاشات ترحيب أو اختيار لغة وحساب.

لو مش مسجل دخول، بتظهر شاشة إدخال الحساب وكلمة السر.

لو في إشعار أو إذن نظام، ممكن يطلع مربع حوار فوق الشاشة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"تمام، فيسبوك فتح قدامك."

هدف search

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الشاشة الرئيسية للبرنامج.

بعدها بتفتح شاشة البحث اللي فيها خانة كتابة النص واقتراحات البحث السابقة.

المستخدم بيشوف خانة الإدخال ولوحة المفاتيح والنتائج المقترحة.

المستخدم بيكتب الكلمة المطلوبة في خانة البحث وبيأكد البحث عشان يشوف النتائج.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور صفحة نتائج البحث الخاصة بالكلمة المكتوبة.

فتح نتيجة معينة أو تصفية النتائج مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو في بحث قديم، بتظهر كلمات مقترحة أو سجل بحث.

لو مفيش إنترنت أو في مشكلة اتصال، بتظهر رسالة خطأ أو إعادة محاولة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"أهي نتائج البحث ظهرت."

هدف compose

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الشاشة الرئيسية للبرنامج.

بعدها بتفتح شاشة إنشاء منشور جديد اللي فيها مساحة الكتابة وخيارات الإضافة.

المستخدم بيشوف اسم حسابه، ومكان كتابة النص، وخيارات إضافة صورة أو فيديو أو شعور.

المستخدم بيكتب نص المنشور أو بيحدد المحتوى اللي عايز يكتبه داخل مساحة الكتابة.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند اكتمال كتابة المحتوى داخل شاشة إنشاء المنشور قبل خطوة النشر النهائية.

الضغط على زر النشر النهائي مش جزء من الجملة دي، لأن الجملة هنا كتابة وتجهيز مش نشر.

3. المتغيرات اللي بتغير الشكل:

لو في إذن للوصول للصور أو الكاميرا عند إضافة وسائط، بيظهر طلب إذن النظام.

لو الحساب عليه قيود نشر، ممكن تظهر ملاحظة أو تنبيه أعلى الشاشة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"كتبت الكلام وجهزته."

هدف post

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة إنشاء المنشور بعد تجهيز النص أو المحتوى.

بعدها بيحصل إرسال المنشور والرجوع للشاشة الرئيسية أو ظهور المنشور في الخلاصة.

المستخدم بيشوف حالة إرسال المنشور ثم رجوعه للخلاصة.

المستخدم بيأكد نشر المنشور بعد ما يتأكد إن الكلام أو المحتوى مظبوط.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إتمام عملية النشر وظهور المنشور أو الرجوع للخلاصة الرئيسية.

التعديل بعد النشر أو الرد على تعليقات المنشور مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو الشبكة ضعيفة، ممكن يظهر مؤشر تحميل للنشر أو رسالة إن المنشور هينشر لما النت يرجع.

لو في إعدادات خصوصية معينة للمنشور، بتأثر على مين يشوفه بعد النشر.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"المنشور اتنشر خلاص."

هدف comment

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة فيها منشور ظاهر قدام المستخدم.

بعدها بتفتح شاشة التعليقات الخاصة بالمنشور أو جزء التعليقات أسفل المنشور.

المستخدم بيشوف التعليقات الموجودة وخانة كتابة تعليق جديد.

المستخدم بيكتب نص التعليق في خانة الكتابة ويبعته.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إرسال التعليق وظهوره ضمن تعليقات المنشور.

الإعجاب بالتعليق أو الرد على تعليق شخص تاني مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو المنشور مقفول للتعليقات، خانة الكتابة بتكون غير متاحة أو بتظهر رسالة إن التعليقات مقفولة.

لو في صورة أو ملصق مضاف مع التعليق، بيظهر خيار الوسائط جنب خانة الكتابة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"كتبت التعليق وبعته."

هدف reply

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة التعليقات الخاصة بالمنشور وفيها تعليق معين.

بعدها بتفتح مساحة الرد على هذا التعليق تحديداً مع إظهار اسم صاحب التعليق.

المستخدم بيشوف التعليق الأصلي والردود السابقة عليه وخانة كتابة الرد.

المستخدم بيكتب نص الرد في الخانة المخصصة وبيبعته.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إرسال الرد وظهوره تحت التعليق المستهدف.

متابعة ردود تانية أو حذف الرد مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو سلاسل الردود طويلة، ممكن تظهر شاشة فرعية مخصصة للردود على التعليق ده.

لو التعليق الأصلي اتمسح، الرد مش بيكون متاح.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"الرد اتبعت على التعليق."

هدف back

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الشاشة الفرعية الحالية اللي المستخدم واقف فيها.

بعدها بتقفل الشاشة الحالية وبتظهر الشاشة السابقة ليها في التسلسل.

المستخدم بيشوف رجوع الواجهة للشاشة اللي كان فيها قبل كده.

المستخدم بيطلب الرجوع للخلف من الشاشة الحالية.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند استقرار الشاشة السابقة أمام المستخدم.

الانتقال لشاشة جديدة غير السابقة مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو المستخدم في شاشة كتابة منشور أو رد، ممكن يظهر سؤال تأكيد لحفظ المسودة أو تجاهل التغييرات.

لو في الشاشة الرئيسية أصلاً، الرجوع ممكن يخرج من التطبيق أو يفضل في مكانه حسب النظام.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"رجعت للشاشة اللي قبلها."

2. فيسبوك لايت
هدف open

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة فتح سريعة وخفيفة للتطبيق.

بعدها بتفتح الخلاصة الرئيسية بشكل مبسط وسريع.

المستخدم بيشوف المنشورات بتصميم خفيف وصور أصغر لتوفير البيانات.

كإجراء عام، المستخدم بيفتح النسخة الخفيفة وبيشوف الخلاصة الرئيسية.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور الخلاصة الرئيسية للتطبيق.

فتح منشور أو قائمة جانبية مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

النسخة لايت بتعتمد على واجهة أبسط ورسوم أقل مقارنة بالنسخة الكاملة.

شاشات أول تشغيل وتسجيل الدخول بتكون أخف وأسرع في التحميل.

لو في طلب إذن للوصول للصور أو الإشعارات، بيظهر حسب الاستخدام.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"فيسبوك لايت فتح خلاص."

هدف search

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الشاشة الرئيسية في النسخة لايت.

بعدها بتفتح شاشة البحث البسيطة وفيها خانة الكتابة.

المستخدم بيشوف خانة النص ولوحة المفاتيح وبعض الاقتراحات الخفيفة.

المستخدم بيكتب الكلمة المطلوبة وبيبدأ البحث.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور صفحة نتائج البحث.

فتح نتيجة معينة مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

في النسخة لايت بتكون قوائم الاقتراحات والنتائج أقل تفاصيل من النسخة الكاملة.

ضعف الشبكة بيأثر بشكل مباشر على سرعة ظهور النتائج.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"أهي نتائج البحث ظهرت."

هدف compose

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الشاشة الرئيسية في النسخة لايت.

بعدها بتفتح شاشة إنشاء منشور بسيطة فيها خانة الكتابة وأزرار أساسية.

المستخدم بيشوف مساحة كتابة النص وخيارات إضافة صورة أو خيارات بسيطة.

المستخدم بيكتب نص المنشور أو بيختار المحتوى اللي عايز يكتبه.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند اكتمال كتابة المحتوى في شاشة الإنشاء قبل الضغط على النشر.

النشر النهائي مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

الخيارات الإبداعية في النسخة لايت أقل من النسخة الكاملة، وبتظهر بشكل مباشر.

طلبات الأذونات بتظهر فقط عند محاولة إرفاق ملفات من الجهاز.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"الكلام اتكتب وجاهز."

هدف post

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة إنشاء المنشور بعد كتابة المحتوى.

بعدها بيتم إرسال المنشور والرجوع للشاشة الرئيسية أو تحديث الخلاصة.

المستخدم بيشوف إتمام الإرسال وعودة الشاشة للخلاصة.

المستخدم بيأكد نشر المنشور.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إتمام النشر وظهور المنشور أو الرجوع للخلاصة.

التفاعل مع المنشور بعد نشره مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو الاتصال بالإنترنت ضعيف، ممكن يظهر إشعار بحالة الإرسال.

النسخة لايت بتنفذ العملية بسرعة وبدون تأثيرات انتقالية معقدة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"المنشور اتنشر خلاص."

هدف comment

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الشاشة اللي فيها المنشور.

بعدها بتفتح شاشة التعليقات الخاصة بالمنشور وفيها خانة الكتابة.

المستخدم بيشوف التعليقات السابقة وخانة إدخال النص.

المستخدم بيكتب التعليق وبيبعته.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إرسال التعليق وظهوره في القائمة.

الرد على تعليق آخر مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو التعليقات مقفولة، بيظهر تنبيه أو بتختفي خانة الإدخال.

التصميم بيكون مبسط ومباشر مقارنة بالنسخة الكاملة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"التعليق اتبعت خلاص."

هدف reply

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة التعليقات على المنشور.

بعدها بتفتح مساحة الرد المخصصة لتعليق معين.

المستخدم بيشوف التعليق المراد الرد عليه وخانة كتابة الرد.

المستخدم بيكتب الرد وبيبعته.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إرسال الرد وظهوره تحت التعليق.

استعراض باقي الردود أو التعديل مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

قد تفتح نافذة ردود منفصلة حسب شكل العرض في النسخة لايت.

لو التعليق غير متاح للرد، بيظهر منع أو عدم إتاحة للخانة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"الرد اتبعت خلاص."

هدف back

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الشاشة الحالية المفتوحة في التطبيق.

بعدها بتقفل الشاشة الحالية وترجع الشاشة السابقة.

المستخدم بيشوف رجوع الواجهة للخطوة اللي قبلها.

المستخدم بيطلب الرجوع للخلف.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور الشاشة السابقة بشكل ثابت.

الانتقال لأي شاشة أخرى مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو في نص مكتوب لم يتم نشره، ممكن تظهر رسالة تأكيد للخروج أو حفظ المسودة.

لو في الشاشة الأولى، الرجوع بيخرج من التطبيق.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"رجعت لورا خطوة."

3. انستجرام
هدف open

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة البداية بشعار التطبيق.

بعدها بتفتح الخلاصة الرئيسية للصور والفيديوهات والستوريز.

المستخدم بيشوف شريط القصص في الأعلى والمنشورات المتتابعة في الصفحة.

كإجراء عام، المستخدم بيفتح انستجرام وبيشوف الصفحة الرئيسية.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور الصفحة الرئيسية للخلاصة.

فتح ستوري أو ريلز أو رسائل مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو أول مرة أو الحساب مسجل خروج، بتظهر شاشة تسجيل الدخول أو إنشاء حساب.

لو في تنبيهات أمان أو أذونات إشعارات، بتظهر قبل التصفح الكامل.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"انستجرام فتح قدامك."

هدف search

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الصفحة الرئيسية أو تبويب الاستكشاف.

بعدها بتفتح شاشة البحث وفيها خانة الكتابة واقتراحات الحسابات أو الكلمات.

المستخدم بيشوف خانة البحث ولوحة المفاتيح والنتائج المقترحة.

المستخدم بيكتب الكلمة أو اسم الحساب المطلوب وبيبدأ البحث.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور نتائج البحث الخاصة بالكلمة المدخلة.

فتح حساب أو منشور من النتائج مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

في بحث انستجرام ممكن تتبدل التبويبات بين الحسابات والريلز والهاشتاجات أو الأماكن.

لو مفيش سجل بحث، بتظهر اقتراحات عامة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"نتائج البحث ظهرت."

هدف compose

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الواجهة الرئيسية للتطبيق.

بعدها بتفتح شاشة إنشاء محتوى جديد لاختيار صورة أو فيديو من المعرض أو التصوير.

المستخدم بيشوف معاينة الوسائط وخيارات القص أو الفلاتر أو كتابة الوصف حسب المرحلة.

المستخدم بيختار المحتوى وبيكتب الوصف أو النص المطلوب تجهيزه قبل النشر.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند تجهيز المحتوى وكتابة الوصف داخل شاشة الإنشاء قبل النشر النهائي.

الضغط على زر المشاركة النهائي مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

طلبات إذن الكاميرا والصور بتظهر لو التطبيق محتاج وصول للملفات لأول مرة.

شكل الشاشة بيختلف حسب نوع المحتوى سواء منشور عادي أو ريل أو ستوري.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"جهزت المنشور والوصف."

هدف post

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة تجهيز المنشور بعد اختيار المحتوى وكتابة الوصف.

بعدها بيحصل رفع المحتوى ونشره والرجوع للخلاصة أو ظهور حالة النشر.

المستخدم بيشوف مؤشر التحميل ثم اكتمال النشر.

المستخدم بيأكد نشر المحتوى.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إتمام عملية النشر وظهور المنشور أو الانتهاء من رفعه.

التعديل بعد النشر أو مشاركة الرابط مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو الملف كبير أو الشبكة بطيئة، بيظهر شريط تقدم للرفع.

لو في خيار مشاركة على حسابات مرتبطة، بيأثر على أماكن ظهور المنشور.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"المنشور اتنشر خلاص."

هدف comment

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة عرض منشور أو ريل.

بعدها بتفتح نافذة أو شاشة التعليقات الخاصة بالمحتوى.

المستخدم بيشوف التعليقات الحالية وخانة كتابة تعليق جديد.

المستخدم بيكتب التعليق ويبعته.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إرسال التعليق وظهوره ضمن قائمة التعليقات.

الإعجاب بتعليق أو الرد عليه مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو صاحب الحساب قافل التعليقات على المنشور، بتظهر رسالة إن التعليقات متوقفة.

ممكن تظهر اقتراحات إيموجي سريعة فوق خانة الكتابة.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"كتبت التعليق وبعته."

هدف reply

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة التعليقات وفيها تعليق معين.

بعدها بتتحول خانة الكتابة أو الشاشة للرد المباشر على هذا التعليق مع ذكر اسم صاحبه.

المستخدم بيشوف التعليق الأساسي والردود المرتبطة بيه ومكان إدخال الرد.

المستخدم بيكتب نص الرد وبيبعته.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند إرسال الرد وظهوره تحت التعليق الأصلي.

فتح ردود أخرى أو الإعجاب مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو في ردود كتير، ممكن يظهر خيار لعرض باقي الردود المخبأة.

لو التعليق اتحذف، مش هينفع يتبعت رد عليه.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"الرد اتبعت خلاص."

هدف back

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون الشاشة الحالية المفتوحة في التطبيق.

بعدها بتقفل الشاشة الحالية وترجع الشاشة السابقة ليها.

المستخدم بيشوف رجوع العرض للشاشة اللي كان فيها قبل كده.

المستخدم بيطلب الرجوع للخلف.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور الشاشة السابقة واستقرارها.

فتح شاشة جديدة مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو المستخدم في شاشة إنشاء أو تعديل محتوى، ممكن تظهر رسالة تأكيد لتجاهل التعديلات أو حفظ مسودة.

لو في شاشة التعليقات، الرجوع بيقفل نافذة التعليقات ويرجع للمنشور.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"رجعت للشاشة اللي قبلها."

4. تيك توك
هدف open

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة تحميل قصيرة أو بداية التشغيل.

بعدها بتفتح شاشة الفيديوهات الرئيسية (لك / For You) بوضع ملء الشاشة.

المستخدم بيشوف الفيديو شغال تلقائياً ومعاه أزرار التفاعل والحساب والصوت في الجنب والأسفل.

كإجراء عام، المستخدم بيفتح تيك توك وبيشوف شاشة الفيديوهات الرئيسية.

2. الهدف بيقف فين بالظبط:

الهدف بيقف عند ظهور شاشة الفيديوهات الرئيسية وتشغيل الواجهة.

التنقل لفيديو تاني أو فتح البروفايل مش جزء من الجملة دي.

3. المتغيرات اللي بتغير الشكل:

لو أول مرة أو مسجل خروج، ممكن تظهر شاشة اختيار الاهتمامات أو تسجيل الدخول.

لو في إذن إشعارات أو قيود عمرية، بتظهر حسب حالة الحساب.

4. الجملة اللي البرنامج يقولها عند آخر خطوة:

"تيك توك فتح قدامك."

هدف search

1. تسلسل أنواع الشاشات:

الشاشة الأولى بتكون شاشة الفيديوهات الرئيسية أو شاشة الاستكشاف.

بعدها بتفتح شاشة البحث وفيها خانة النص وكلمات بحث شائعة أو مقترحة.



**Coverage of this template round:** Facebook, Facebook Lite, Instagram and TikTok are templated (all four goals each, with the stopping point and the closing sentence). **Missing:** WhatsApp, WhatsApp Business, Messenger, Telegram, Snapchat, YouTube — the session ended before reaching them, and I did not write them myself. Every template above is the model's own memory of those apps, not a screen of his; the next layer is NotebookLM grounded on real help pages and screen-recording tutorials, then a second independent answer, and only then taps from a device.

---

## Part 2c — NotebookLM templates, WhatsApp and WhatsApp Business

Notebook: https://notebook.google.com/notebook/6b52cea6-cd45-408c-ab82-5cfaa3f46816 (12 Dec 2026). Sources ingested, all read by the notebook:

1. https://faq.whatsapp.com/643144237275579/?cms_platform=android&locale=en_US — How to create and share a status
2. https://faq.whatsapp.com/454876960047011 — About WhatsApp Status updates
3. https://faq.whatsapp.com/1102208814952682/?cms_platform=android — About sharing your catalog to your WhatsApp business status
4. https://faq.whatsapp.com/577829787429875 — About your business profile
5. https://www.youtube.com/watch?v=JfiYzMl10tM — How To Post A Status On WhatsApp, Step By Step

Asked for the screen sequence per goal, the stopping point, the variants, and the closing sentence, with the source named per stage and `مش في المصادر` wherever the sources do not cover it. Its answer, verbatim, with its own footnote markers:

بناءً على المصادر المتاحة في الدفتر، إليك «قوالب المسارات» المقسمة لكل هدف وللبرنامجين (واتساب العادي وواتساب بزنس)، مستندة حصرياً إلى صفحات مركز مساعدة واتساب وفيديو الشرح المتاح:
أولاً: واتساب العادي (WhatsApp Messenger)
1. فتح (open)
تسلسل الشاشات:
فتح التطبيق الأساسي من الشاشة الرئيسية للهاتف: «مش في المصادر» (المصادر تبدأ من داخل التطبيق).
فتح تبويب المستجدات: يدخل المستخدم إلى الشاشة الرئيسية للتطبيق، ويضغط على تبويب «المستجدات» (Updates) في أسفل الشاشة
1
more_horiz
 (المصدر: How to create and share a status | WhatsApp Help Center / How To Post A Status On WhatsApp - Step By Step).
فتح شاشة محرر الحالة: يضغط على الزر الأخضر أسفل اليمين أو خيار «إضافة حالة» (Add status) أو أيقونة القلم/الصوت للبدء
1
more_horiz
 (المصدر: How to create and share a status | WhatsApp Help Center / How To Post A Status On WhatsApp - Step By Step).
أين ينتهي الهدف بالضبط: ينتهي الهدف بمجرد عرض شاشة محرر إنشاء الحالة، ولا يُعد التعديل أو إضافة الشرح أو النشر جزءاً من هدف الفتح
1
more_horiz
.
المتغيرات التي تغير الشكل:
أول تشغيل / طلب إذن: عند اختيار مشاركة «حالة الموقع الجغرافي» لأول مرة، تظهر شاشة طلب إذن الوصول للموقع (Allow access to your location -> Continue)
4
 (المصدر: How to create and share a status | WhatsApp Help Center).
نسخة قديمة: لا يمكن العودة إلى إصدار سابق من ميزة حالات واتساب
5
 (المصدر: About WhatsApp Status updates | WhatsApp Help Center).
تسجيل الدخول: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): "تم فتح شاشة إنشاء الحالة، اتفضل اكتب أو اختر الميديا."
2. بحث (search)
تسلسل الشاشات:
البحث في حالة الموقع الجغرافي: من شاشة إنشاء الحالة -> اختيار «الموقع» (Location) -> شاشة البحث عن موقع قريب أو اختياره من القائمة المقترحة
4
 (المصدر: How to create and share a status | WhatsApp Help Center).
البحث العام في الدردشات أو المحادثات: «مش في المصادر».
أين ينتهي الهدف بالضبط: ينتهي عند استعراض قائمة الأماكن القريبة ونتائج البحث، ولا يُعد اختيار المكان أو تعديل الخريطة أو النشر جزءاً من هدف البحث
4
.
المتغيرات التي تغير الشكل:
طلب إذن: تظهر شاشة الإذن عند الاستخدام الأول لتحديد الموقع
4
 (المصدر: How to create and share a status | WhatsApp Help Center).
أول تشغيل / تسجيل دخول / نسخة قديمة: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): "دي الأماكن القريبة اللي لقيتها، اختر منها."
3. إنشاء / كتابة (compose)
تسلسل الشاشات:
حالة نصية: تبويب «المستجدات» -> الضغط على أيقونة النص -> كتابة النص مع إمكانية تغيير نوع الخط، لون النص، لون الخلفية، إضافة ملصقات أو رسم أو موسيقى
2
 (المصدر: How to create and share a status | WhatsApp Help Center).
حالة صوتية: تبويب «المستجدات» -> الضغط على أيقونة الصوت -> الضغط مع الاستمرار لتسجيل المقطع
3
 (المصدر: How to create and share a status | WhatsApp Help Center).
حالة صور / فيديو / مجمعة (Layout): تبويب «المستجدات» -> «إضافة حالة» (أو اختيار Layout لدمج 2 إلى 6 صور) -> التقاط/اختيار الوسائط -> إضافة شرح (Caption)، نصوص، رسم، موسيقى، إشارة لحسابات (@)، أو قص الفيديو
1
more_horiz
 (المصدر: How to create and share a status | WhatsApp Help Center / How To Post A Status On WhatsApp - Step By Step).
أين ينتهي الهدف بالضبط: ينتهي عند اكتمال تجهيز محتوى الحالة وكتابة الشرح في شاشة المعاينة، وزر النشر الإرسال ليس جزءاً من مرحلة الإنشاء
1
more_horiz
.
المتغيرات التي تغير الشكل:
نسخة قديمة: لا يمكن استعادة الإصدارات القديمة من الميزة
5
 (المصدر: About WhatsApp Status updates | WhatsApp Help Center).
أول تشغيل / تسجيل دخول / طلب إذن: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): "تم تجهيز المحتوى، جاهز للنشر."
4. نشر (post)
تسلسل الشاشات:
شاشة معاينة الحالة المُنشأة -> تخصيص الجمهور من زر (Status Contacts) -> الضغط على أيقونة السهم/النشر الخضراء أسفل الشاشة
1
more_horiz
 (المصدر: How to create and share a status | WhatsApp Help Center / How To Post A Status On WhatsApp - Step By Step).
أين ينتهي الهدف بالضبط: ينتهي فور الضغط على زر الإرسال ورفع الحالة إلى قسم المستجدات، ومشاهدة التفاعلات أو الإعجابات ليست جزءاً من الهدف
1
4
.
المتغيرات التي تغير الشكل:
أول تشغيل / تسجيل دخول / طلب إذن / نسخة قديمة: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): "تم نشر الحالة بنجاح لجهات اتصالك."
5. رد (reply)
تسلسل الشاشات: «مش في المصادر» (تذكر المصادر وجود عناوين للموضوع دون تفصيل الخطوات والشاشات داخلها)
8
.
أين ينتهي الهدف بالضبط: «مش في المصادر».
المتغيرات التي تغير الشكل: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): «مش في المصادر».
6. رجوع (back)
تسلسل الشاشات: «مش في المصادر».
أين ينتهي الهدف بالضبط: «مش في المصادر».
المتغيرات التي تغير الشكل: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): «مش في المصادر».
ثانياً: واتساب بزنس (WhatsApp Business)
1. فتح (open)
تسلسل الشاشات:
فتح الكتالوج: الشاشة الرئيسية للبرنامج -> الضغط على «أدوات» (Tools) -> الضغط على «الكتالوج» (Catalog) لفتح مدير الكتالوج
9
 (المصدر: About sharing your catalog to your WhatsApp business status | WhatsApp Help Center).
فتح الملف التجاري: فتح شاشة الملف التجاري لعرض الاسم، الوصف، العنوان، ساعات العمل، الفئة، والروابط
10
11
 (المصدر: About your business profile | WhatsApp Help Center).
أين ينتهي الهدف بالضبط: ينتهي فور استعراض شاشة مدير الكتالوج أو شاشة الملف التجاري، ومشاركة العناصر أو التعديل ليس جزءاً من الفتح
9
10
.
المتغيرات التي تغير الشكل:
اختلاف المنطقة / نسخة التطبيق: ميزة عرض آخر منشورات فيسبوك وإنستجرام على الملف التجاري قد لا تتوفر في بعض المناطق
11
 (المصدر: About your business profile | WhatsApp Help Center).
تسجيل الدخول / أول تشغيل: تذكر المصادر وجود خطة للتسجيل لنقل الحساب ولكن تفاصيل خطوات الشاشات «مش في المصادر»
12
.
الجملة عند آخر خطوة (بالمصري): "تم فتح الكتالوج / الملف التجاري بنجاح."
2. بحث (search)
تسلسل الشاشات: «مش في المصادر» (المصادر تذكر إمكانية تصفح العملاء للمنتجات دون ذكر تسلسل شاشات البحث)
11
.
أين ينتهي الهدف بالضبط: «مش في المصادر».
المتغيرات التي تغير الشكل: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): «مش في المصادر».
3. إنشاء / مشاركة (compose)
تسلسل الشاشات:
شاشة مدير الكتالوج (Tools > Catalog) -> الضغط على زر «مشاركة» (Share) -> الضغط على «إضافة إلى الحالة» (Add to status) لشير رابط الكتالوج أو المنتج
9
 (المصدر: About sharing your catalog to your WhatsApp business status | WhatsApp Help Center).
أين ينتهي الهدف بالضبط: ينتهي عند تجهيز رابط الكتالوج أو المنتج داخل محرر الحالة وقبل تأكيد الإرسال
9
.
المتغيرات التي تغير الشكل:
المستخدمون المحظورون: المستخدم المحظور يستطيع رؤية الملف التجاري والكتالوج دون القدرة على التفاعل
13
 (المصدر: About your business profile | WhatsApp Help Center).
أول تشغيل / تسجيل دخول / طلب إذن / نسخة قديمة: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): "تم إضافة رابط الكتالوج لشاشة الحالة."
4. نشر (post)
تسلسل الشاشات:
شاشة إعداد حالة الكتالوج -> الضغط على زر الإرسال/النشر لشير الرابط مع جهات الاتصال
9
 (المصدر: About sharing your catalog to your WhatsApp business status | WhatsApp Help Center).
أين ينتهي الهدف بالضبط: ينتهي بمجرد الضغط على زر الإرسال ونشر رابط الكتالوج في الحالة
9
.
المتغيرات التي تغير الشكل:
أول تشغيل / تسجيل دخول / طلب إذن / نسخة قديمة: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): "تم نشر الكتالوج في حالتك بنجاح."
5. رد (reply)
تسلسل الشاشات: «مش في المصادر» (تذكر المصادر أن العملاء يمكنهم التواصل والاستفسار، لكن الخطوات التسلسلية لشاشات الرد غير المذكورة)
11
.
أين ينتهي الهدف بالضبط: «مش في المصادر».
المتغيرات التي تغير الشكل: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): «مش في المصادر».
6. رجوع (back)
تسلسل الشاشات: «مش في المصادر».
أين ينتهي الهدف بالضبط: «مش في المصادر».
المتغيرات التي تغير الشكل: «مش في المصادر».
الجملة عند آخر خطوة (بالمصري): «مش في المصادر».
💡 إذا حابب نلخص الخطوات دي في جدول مقارنة أو نعمل رسم تخطيطي لمسارات الحالات والكتالوج، أقدر أساعدك في ده!

**What this round actually established.** The help pages describe features, not screen order, and the notebook says so itself for most goals: search in chats, reply, and back all came back `مش في المصادر`. What it could source — the Updates tab, the add-status button, the text/voice/media icons, the preview, the green send arrow, the Status Contacts control — is the status flow, and it is the same flow our shipped `postStatus` already walks. So NotebookLM on official pages is good at naming what a flow contains and honest about what it does not know; it is not a substitute for a video that shows the screens, and one tutorial is thin. The next notebooks need more than one video per app, and a question that asks specifically what the video shows on screen at each second, not what the help page says the feature does.

---

## Part 2d — NotebookLM templates, Messenger (and Telegram, incomplete)

Notebook: https://notebook.google.com/notebook/2ff5fe18-06bc-4744-8219-12893f3294a7 (12 Dec 2026). Sources ingested:

1. https://www.youtube.com/watch?v=n4MvU7QFFco — How to Use Facebook Messenger, beginners
2. https://www.youtube.com/watch?v=xUw5bf4JJ4E — Messenger tutorial
3. https://www.youtube.com/watch?v=4HayNcNPdh4 — Download and Set Up Messenger, step by step
4. https://telegram.org/faq — Telegram FAQ
5. https://www.youtube.com/watch?v=eGO8QxiU2oA — How to Message Someone on Telegram
6. https://www.youtube.com/watch?v=LtghupKpMc4 — How to use Telegram on Android

Asked with the video-first instruction (what the video shows on screen, not what the help page says the feature does). Its answer, verbatim:

إليك قوالب مسارات المستخدم (Route Shapes/Templates) لتطبيقي فيسبوك ماسنجر (Facebook Messenger) وتليجرام (Telegram)، مستخرجة بدقة واستناداً حصرياً إلى مصادر الفيديو وسطحة الأسئلة الشائعة (FAQ) الموجودة في الدفتر.
أولاً: تطبيق فيسبوك ماسنجر (Facebook Messenger)
1. الهدف: open (فتح التطبيق)
المصدر: فيديوهات "Download & Set Up MESSENGER: Step-by-Step Guide"
1
، "How to Use Facebook Messenger: A Beginner's Guide for Seniors"
2
، و*"How to Use Facebook Messenger "*
3
.
1. تسلسل الشاشات بالتفصيل (ما يظهره الفيديو فعلياً):
يبدأ المسار بالبحث عن التطبيق وتنزيله من متجر التطبيقات (App Store / Google Play)
1
more_horiz
.
الشاشة الأولى: شاشة تسجيل الدخول (Login Screen)، ويطلب التطبيق إدخال اسم المستخدم وكلمة السر لحساب فيسبوك، أو رقم الهاتف
1
more_horiz
.
الشاشة التالية: شاشات خيارات الأذونات المبدئية (طلب الوصول لجهات الاتصال وقراءة رسائل الـ SMS)
1
2
.
الشاشة الأخيرة (الرئيسية): شاشة المحادثات الرئيسية (Main Page)، وتظهر فيها قائمة بالدردشات الأخيرة، والأصدقاء المتصلين حالياً (Online) في الأعلى، وإعلانات تجارية تتخلل المحادثات وتظهر كأنها محادثة عادية مع وجود أيقونة "Ad" تنبيهية
2
.
الفرق بين الفيديو وصفحة المساعدة: الفيديو يوضح واجهة المستخدم الفعلية التي تشمل الإعلانات الشبيهة بالدردشات وشريط الأصدقاء النشطين في الأعلى
2
.
2. الهدف بيقف فين:
يقف عند الشاشة الرئيسية للمحادثات (Main Conversations List)
2
.
ما ليس جزءاً منه: النقر على أي محادثة أو فتح شاشة شات فردية.
3. المتغيرات:
أول تشغيل / تسجيل دخول: إدخال بيانات فيسبوك، مع خيار حفظ بيانات الاعتماد لاستخدام حسابات متعددة
2
.
طلب إذن: طلب إذن الوصول لجهات الاتصال وقراءة الـ SMS (وينصح فيديو كبار السن برفض هذه الأذونات للحفاظ على الخصوصية)
2
.
نسخة قديمة: مش في المصادر.
4. الجملة عند آخر خطوة (بالمصري، أقل من 80 حرف):
"فتحنا ماسنجر وأنت جاهز للدردشة!"
2. الهدف: search (البحث)
المصدر: فيديوهات "How to Use Facebook Messenger: A Beginner's Guide for Seniors"
2
 و*"How to Use Facebook Messenger "*
3
.
1. تسلسل الشاشات بالتفصيل (ما يظهره الفيديو فعلياً):
الشاشة الأولى: الشاشة الرئيسية للتطبيق
2
3
.
الإجراء: يضغط المستخدم على شريط البحث (Search Bar) في أعلى الشاشة
2
3
.
يكتب المستخدم اسم الشخص أو الكلمة المطلوبة في شريط البحث
2
3
.
الشاشة التالية: تظهر قائمة منسدلة تحتوي على الأصدقاء أو الرسائل المطابقة لنص البحث
2
3
.
2. الهدف بيقف فين:
يقف عند شاشة عرض قائمة نتائج البحث (Search Results List)
2
3
.
ما ليس جزءاً منه: الضغط على اسم الشخص لفتح نافذة المحادثة (هذا ينتمي لمرحلة compose).
3. المتغيرات:
أول تشغيل / تسجيل دخول: لا توجد خطوات إضافية بعد تسجيل الدخول.
طلب إذن: مش في المصادر.
نسخة قديمة: مش في المصادر.
4. الجملة عند آخر خطوة (بالمصري، أقل من 80 حرف):
"لقينا النتائج، اختار الاسم اللي عايزه."
3. الهدف: compose (إنشاء / بدء المحادثة)
المصدر: فيديوهات "How to Use Facebook Messenger: A Beginner's Guide for Seniors"
2
 و*"How to Use Facebook Messenger "*
3
.
1. تسلسل الشاشات بالتفصيل (ما يظهره الفيديو فعلياً):
الشاشة الأولى: الشاشة الرئيسية أو شاشة نتائج البحث
2
3
.
الإجراء: يضغط المستخدم على أيقونة القلم (Pen icon) أو أيقونة الملاحظات (Notepad icon في فيديو 2024)، أو ينقر مباشرة على محادثة سابقة أو اسم صديق متصل
2
3
.
الشاشة التالية: تفتح نافذة المحادثة (Chat Window)
2
3
.
ما يراه المستخدم: حقل نصي (Text field) أسفل الشاشة، زر إرسال، وأيقونات الميكروفون، المعرض، الكاميرا، والوجوه التعبيرية
2
.
يكتب المستخدم الرسالة داخل حقل النص
2
3
.
2. الهدف بيقف فين:
يقف عند نافذة المحادثة والنص مكتوب داخل مربع الكتابة (قبل الضغط على إرسال)
2
3
.
ما ليس جزءاً منه: الضغط على زر الإرسال.
3. المتغيرات:
المجموعات (Group Chats): الضغط على أيقونة (+) بجانب اسم الصديق لإضافة أشخاص آخرين للمحادثة
3
.
أول تشغيل / طلب إذن / نسخة قديمة: مش في المصادر لهذه المرحلة النصية.
4. الجملة عند آخر خطوة (بالمصري، أقل من 80 حرف):
"كتبت رسالتك، يدوب تدوس إرسال!"
4. الهدف: send (إرسال الرسالة أو الميديا)
المصدر: فيديوهات "How to Use Facebook Messenger: A Beginner's Guide for Seniors"
2
 و*"How to Use Facebook Messenger "*
3
.
1. تسلسل الشاشات بالتفصيل (ما يظهره الفيديو فعلياً):
الشاشة الأولى: نافذة المحادثة وبها النص المكتوب أو الميديا المحددة
2
3
.
الإجراءات حسب نوع الرسالة:
الرسائل النصية: يضغط المستخدم على زر الإرسال (Send button)
2
3
.
الصور من المعرض: يضغط أيقونة المعرض (Gallery icon)، تظهر شاشة أحدث الصور، يحدد الصور (تظهر علامة الرقم 1 للتحديد المتعدد)، ثم يضغط Send
2
.
الكاميرا: يضغط أيقونة الكاميرا (Camera icon)، ينقر التقاط للصورة أو يعلق لتسجيل فيديو، ثم يضغط Send
2
.
الرسائل الصوتية: يعلق على أيقونة الميكروفون لتسجيل الصوت ثم يرسله
2
3
.
الإعجاب: يضغط أيقونة Like (أو يعلق عليها لإرسال Like كبير)
2
.
الشاشة التالية: تظهر الرسالة/الميديا منشورة داخل فقاعة المحادثة (Chat bubble) في الشريط الزمني للمحادثات
2
3
.
2. الهدف بيقف فين:
يقف عند ظهور الرسالة أو الميديا داخل
tune
6 sources
stop
Gemini Notebook can make mistakes, so double-check it.
Studio
side_nav
🎨
Flashcards are now powered by spaced repetition, a method to help optimize your study time
Try it
close
audio_spark
Audio Overview
slides
Slide deck
videocam
Video Overview
flowchart
Mind Map
summarize_auto
Reports
cards_stack
Flashcards
quiz
Quiz
stacked_bar_chart
Infographic
auto_stories
Comics
New!
edit_fix_auto
Studio output will be saved here.
After adding sources, click to add Audio Overview, study guide, Mind Map and more!
Thinking…


**What this round established.** Video-first worked: for Messenger it gave the login wall, the two permission prompts on first run, the chat list with online friends on top and ads rendered as chats, and it explicitly named the difference between the video and the help page («الفرق بين الفيديو وصفحة المساعدة»). That is screen detail the help pages never gave in Part 2c. It stopped after Messenger send: **Telegram, reply and back are missing** — the follow-up question did not submit (the query box's send button stayed covered), so this notebook has four Messenger goals and nothing for Telegram. Not filled in by me.

---

## Part 5 — Scope narrowed, and what the notebook method can and cannot do

The corpus is now five flows, not twenty apps: **WhatsApp status, WhatsApp photo to a contact, Facebook post, a note, and the send-message path the app already has.** Those are the ones where a stored route earns its keep. Everything else is the UI grammar's job — describe the screen, say what it affords, propose one action for his confirmation — and this file's job for that is vocabulary, not a route per app.

**Evidence about the method, from the two rounds that ran:**

| Observation | Evidence |
| --- | --- |
| Help pages describe features, not screen order. | In Part 2c, search inside chats, reply and back all came back «مش في المصادر» from four official WhatsApp help pages. |
| One video carries more screen detail than four help pages. | The same notebook produced the full status flow — Updates tab, add-status button, text/voice/media icons, preview, audience control, green send arrow — and every one of those stages cites the tutorial, not the help page. |
| Two videos and an explicit "what does the video show" instruction produce the thing the help pages cannot. | In Part 2d the notebook named the login wall, two first-run permission prompts, online friends across the top, ads rendered as chats, and stated the difference between the video and the help page in its own words. |
| The method is slow, and slower per goal than per app. | Eight sourced templates after two notebooks and about an hour, against roughly 130 cells. That arithmetic is why the scope narrowed. |
| It fails silently when the question is not asked twice. | Telegram, reply and back were never covered in 2d because the follow-up question did not submit; nothing in the notebook said so, and the answer simply ended. |

The last row is the one to remember: a notebook that stops is indistinguishable from a notebook that finished, so the coverage table has to be filled in by the person reading the answer, not by the tool.
