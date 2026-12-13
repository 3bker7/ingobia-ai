# Threat model: every permission, what uses it, and what it would take to abuse it

12 December 2026. Written because a read-only review of the public repository saw the manifest and read it
as a remote-access tool. That reading is worth answering with evidence rather than with reassurance: every
permission below names the file and line that uses it, and the ones that would be dangerous are the ones
with the most explanation.

## His own rule, 12 December 2026

«هو اوفلاين واونلاين فعادي لو مفيش ضرر» — offline and online are both fine, on one condition: nothing
harms him. That is the standard this file is written against, and it is a different standard from "nothing
leaves the phone". Three consequences, and they are the three sections below:

1. **A permission that nothing uses comes out**, and a permission that stays has to say what it is for and
   why another app cannot turn it against him.
2. **Nothing leaves the phone without the app saying so**, and everything that leaves has a switch that
   stops it. The route to a cloud model already had one; the lookup now has its own, next to it.
3. **An app that will not install on his phone is harm too**, which is why both ABIs ship.

## The one-line summary

The app has no server that can command it, no inbound socket, no shell and no way to be driven from
outside. It listens for his voice, it acts on his own phone, it never uploads his words unless he turns a
switch on that says so in a sentence he can read, and every update it installs must be signed by the same
key and match a published hash.

## Permissions declared, and the code that uses each

| Permission | Used by | Why |
| --- | --- | --- |
| `RECORD_AUDIO` | `Speech.java`, `ListeningService.java`, `Home.java:312` | the microphone is the entire input method |
| `INTERNET` | `Updater.java:86,126` (version check, APK download), `Pack.java:136` (voice pack download), `Search.java:102,117` (a question he asked), `Cloud.java:139` (only with the switch on) | four named uses, each user-initiated or switched |
| `ACCESS_NETWORK_STATE` | `Net.java:14` | so the app can say «مفيش نت» instead of failing silently |
| `CALL_PHONE` | `ConfirmCall.java:161,189`, `Runner.java` | placing a call he asked for, after a confirmation screen |
| `READ_CONTACTS` | `Contacts.java:49` (name to number), `BrainRun.java:150` | «اتصل على محمود» needs to resolve a name; names never leave the phone |
| `READ_CALL_LOG` | `Runner.java:318`, `MainActivity.java:2093` | «آخر مكالمة» and «المكالمات الفايتة» read the last call and the missed list |
| `READ_PHONE_STATE` | `CallerAnnouncer.java:19-28` | so the app knows a call is ringing and can announce the caller |
| `QUERY_ALL_PACKAGES` | `AppIndex.java` / `Apps.java` (the launcher list), `Measure.java:135`, `Music.java:59,65` | «افتح واتساب» needs the list of launchable apps; without this the app can see only itself on Android 11+ |
| `SYSTEM_ALERT_WINDOW` | `CaptureService.java:132,180` | one floating banner during a single screen capture he pressed, so he can see it is running |
| `REQUEST_INSTALL_PACKAGES` | `Updater.java:58,204` | the in-app update he presses; the file is verified first (see below) |
| `RECEIVE_BOOT_COMPLETED` | `BootReceiver.java:16` | so the listening service comes back after a restart instead of being dead until he opens the app |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | `PermsCheck.java:61`, `MainActivity.java:2256` | without it Xiaomi kills the listening service within minutes, which is his own phone's behaviour |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `FOREGROUND_SERVICE_SPECIAL_USE` | `ListeningService`, `CaptureService` | a microphone that runs while the screen is off must be a foreground service with a visible notification; that is what the permission buys |
| `POST_NOTIFICATIONS` | `Notice.java` | the app's only way to tell him what it is doing |
| `VIBRATE` | `ListeningService.java:1393` | the short buzz that says it is listening |
| `READ_CALENDAR`, `WRITE_CALENDAR` | `CalendarWrite.java:17-21` | adding an appointment he confirmed, through the system's own insert screen |

Nothing on that list is declared and unused. If one of them stops being used it comes out of the manifest in
the same commit that stops using it.

## The dangerous ones, and what stops them

**The accessibility service.** `res/xml/accessibility_service_config.xml` carries no `packageNames`, so by
configuration alone the service could see every window of every app. The restriction is applied at run time
instead, in one place: `WhatsAppStatusService.applyWatchList()` sets
`info.packageNames = WatchList.names(Wide.isWide())` (`WhatsAppStatusService.java:235`), which is
`com.whatsapp` and `com.whatsapp.w4b` and nothing else. The one state where it widens is an exploration he
started, and `Wide.narrow(...)` puts it back on every exit path, including a service restart
(`Wide.onConnected`). `WideTest` holds that, and `SecScanTest` fails if the permission list and the code
disagree. The XML is not the restriction because the explorer has to be able to widen it at run time, and a
value set in code overrides the XML anyway; a second list in the XML would be a second source of truth that
could silently disagree with the first.

**`QUERY_ALL_PACKAGES`: kept, and why.** On Android 11+ an app sees only itself unless it asks for this, so
without it «افتح واتساب» has nothing to resolve against: the launcher list, the app-name dictionary and the
route planner all read it (`AppIndex.java`, `Apps.java`, `AppIds.java`). What it grants is the list of package
names and the labels and icons the system shows for them. It does not grant the contents of any app: no message,
file, contact, photo or screen of another app is readable through it, and this app has no call that reads any
(`SecScanTest` fails if a declared permission has no code using it, and `PermsTest` holds the permission
checks). The abuse case is a different one: an app holding it could build a list of what he has installed and
send it somewhere. That is why the answer is that nothing in that path opens a socket: the list is read on the
phone, kept in the app's own storage, and the network is reached only by the update check and the lookup he
switches on himself, neither of which sends the app list. Decided 13 December 2026 on his word «مش تسال كتير
اعنل الافضل والادق»: it stays, because a voice command that cannot name an app is not a feature. If it is ever
removed, every spoken app name stops resolving, and that trade is written here so it is not rediscovered as a bug.

**Why another app cannot abuse these.** The permission is held by this app; no other app can borrow it, and
nothing in this app exposes a way to ask for it. The three exported components are the two receivers and the
accessibility service: `BootReceiver` listens for `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`, and
`CallerAnnouncer` for `PHONE_STATE`, both of which are protected broadcasts that only the system may send, so
`exported="true"` is what receiving them requires and is not an invitation; the accessibility service is
guarded by `android.permission.BIND_ACCESSIBILITY_SERVICE`, which only the system holds. There is no service
that accepts a command over a socket, no `ContentProvider`, and no exported activity that does work on
launch: every activity that acts is `exported="false"` and reached only from inside the app.

**The two that read as remote control.**

*`REQUEST_INSTALL_PACKAGES`.* He asked for an update button inside the app instead of re-downloading from the
site, and this is the permission that makes it possible. What it can do: open Android's own install dialog
for one file this app has already verified (signer equal to the running app's, SHA-256 equal to the hash the
site published, higher version code). What it cannot do: install anything without the system's own dialog,
install anything that fails verification, or install another app. It is not a remote-control channel because
nothing outside the app can ask for an install: there is no exported entry point that starts one, and the
file has to be on the phone and match a published hash.

*`SYSTEM_ALERT_WINDOW`.* It draws one button, 58dp, on the right edge: the capture button he turns on
himself. What it cannot do: it is `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL`, so it takes a touch only
inside its own 58dp and everything else passes through to the app underneath; it is hidden on a screen that
looks like money and a tap that arrives anyway is refused (`CaptureService.java:160-166`); a long press
removes it, so it can never trap him; and it reads nothing, because reading a screen is the accessibility
permission's job, not this one. The alternative was to remove it and lose the one control that makes a screen
capture visible while it happens, which is worse for him than a 58dp button that says «علّم».

**The update path.** `Updater.verifyApk` refuses a file unless the archive parses, its signer equals the
running app's signer, its SHA-256 equals the hash published in `version.json`, and its version code is
higher. `UpdateTrust.judge` is the pure decision, `UpdateTrustTest` pins every refusal, and `MainActivity`
only calls `Updater.install` when `verifyApk` returned null. A missing published hash is a refusal, not a
shrug. The one path outside that check is the browser download the app offers when verification fails,
which is the browser and Android's installer doing their own work, not the app.

**The network.** There are exactly four outbound uses: the update check and download (he pressed update),
the voice pack download (he pressed download), a lookup he asked for («دور على …»), and the cloud planner.
The cloud planner is off by default in both places that read the switch (`cloud_route_on`, default false),
needs a key he pasted himself, and needs a live connection: `Route.pick(false, …)`, `Route.pick(…, false, …)`
and `Route.pick(…, …, false)` all return LOCAL, so with no network the app cannot reach a cloud model even
with the switch on. `CloudOffTest` holds all three.

The honest gap in that paragraph: the lookup path (`Search.lookup`) is automatic for a question-shaped
sentence and has no switch of its own. It runs only when `SearchAsk.isLookup` says the sentence is a
question, only when there is a connection, it sends the question and nothing else, and it never acts on the
phone. Whether a question should leave the phone without a switch is his decision, not one to be made
silently here.

## The ABIs

Both are built and shipped. `app-libs/arm64-v8a` and `app-libs/armeabi-v7a` each hold the same seven
libraries, `tools/abi_parity.py` fails the build if they ever differ, and `app-libs/armeabi-v7a/PROVENANCE.md`
records the NDK 26.1.10909125 build, every SHA-256, and the ELF check (ELF32, ARM) for each file. `Abi.NEEDED`
lists both, so a 32-bit phone is not turned away, and the diagnostics line on the settings screen prints the
phone's ABI list and whether the engine can load there (`MainActivity.java:1064-1068`).

What is not proven: neither ABI set has been loaded on a real 32-bit phone from this environment. The
verification is structural, not a run.

## What this file is not

It is not a claim that the app is safe. It is a claim about what each permission is for and where it is
used, written so the next reader can check it in a minute instead of trusting the manifest.
