# Security audit — installment 1: the attack surface and the data

Repo at `9b00dc0` (5.41, versionCode 73), read 12 December 2026. This is the first batch: the Android component surface, then storage and data. Robustness, clean code and the full algorithm document follow in later installments, in that order. Every finding has the line, what it does to him, and the fix.

## What is already right, so it is not re-litigated

Worth recording, because the list of what is wrong reads worse than the app is:

- **One exported activity**: `Home`, the launcher (`AndroidManifest.xml:42-51`). Every other activity, both services and `InstallReceiver` are `exported="false"`.
- **No `ContentProvider` at all.** Nothing exposes a file or a cursor to another app.
- **`allowBackup="false"`** (`:36`), so the app's private data does not leave in an adb backup.
- **API keys are encrypted at rest**: AES/GCM with an `AndroidKeyStore` key (`KeyVault.java:43-51, 75-92`). A key is not sitting in plain SharedPreferences.
- **The machine log cannot carry his words**: `SafeLog.token` refuses any non-ASCII character outright, so an Arabic sentence, a name or a message body becomes `?` rather than being written (`SafeLog.java:62-75`). The human log is app-private and its export path masks names (`LogMask.java:9-30`).
- **Pending intents are immutable** on API 23+ (`CaptureService.java:218-221`, `AssistRun.java:55-59`).
- **The accessibility service cannot filter key events**: `canRequestFilterKeyEvents` is absent, so it sees screens, not keystrokes.

## SEC-1 — High. The updater checks that a file is an APK, not that it is *his* APK.

`Updater.verifyApk` accepts a download when it starts with `PK`, parses as a package, and has a higher `versionCode` (`Updater.java:169-185`). There is no signature check and no hash check, and the `sha256` that `version.json` publishes for every build is never read by the app. `install()` then hands the file straight to `PackageInstaller` (`:188-200`).

What it does to him: a substituted APK is handed to the installer. Android's own signature check is the only thing that stops it, and that check happens *at install*, after the download, with a message he cannot act on — "app not installed" — and no explanation from Ingobia. Meanwhile the published hash reads like a guarantee and is not one.

Fix: before offering install, compare `getPackageArchiveInfo(...).signatures` with the running app's signatures, and compare the file's SHA-256 with the `sha256` in `version.json`. Both are a few lines and both turn a silent refusal into a sentence he can understand.

## SEC-2 — High, and inherent. The accessibility service can read every window of every app.

`accessibility_service_config.xml` sets `canRetrieveWindowContent="true"`, `flagRetrieveInteractiveWindows` and `flagReportViewIds`, with no `packageNames` restriction (`res/xml/accessibility_service_config.xml:1-8`). That configuration is, by design, capable of reading any text on any screen — a bank balance, a one-time code, a password field's contents.

What limits the blast radius today, and it is real but it is policy, not enforcement: the service never writes screen text to a log (`SafeLog` refuses Arabic; `LogMask` masks names), it cannot filter key events, it cannot perform gestures (`canPerformGestures` is absent), and it never reads a password field — the send path reads the chat box's *hint*, not its contents (`WhatsAppStatusService.java:338-353`).

What it does to him: any future bug, or any code path that starts logging what it reads, becomes a keylogger instantly. The risk is not that it reads; it is that reading is indistinguishable from capturing unless the writing side stays disciplined forever.

Fix, in order of value: (a) name this as an accepted risk in the threat model with the four mitigations above listed as the conditions of acceptance; (b) restrict `packageNames` to the apps that actually need routes, and drop the restriction only while the explorer is running; (c) add a test that fails if any `Trail.add` or `SafeLog.add` call is ever passed a node's text.

## SEC-3 — Medium. `BootReceiver` is exported and accepts an action that is not protected.

`BootReceiver` is `exported="true"` with four actions (`AndroidManifest.xml:137-146`). `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED` are protected broadcasts — only the system can send them. `com.htc.intent.action.QUICKBOOT_POWERON` is not: any installed app can send an explicit intent with that action and the receiver will act on it (`BootReceiver.java:14-27`).

What it does to him: another app can force Ingobia's microphone foreground service to start, if he had left listening on. It cannot turn listening on when he turned it off — `shouldKeep` gates it (`BootReceiver.java:21`) — so the harm is a service starting when it was already meant to be running. Small, but it is a stranger's app reaching into his assistant.

Fix: drop the HTC action (it exists for a phone he does not have), and keep the other two, which the system alone can send.

## SEC-4 — Medium. Three of the highest-risk permissions in one app, and an overlay in other apps' space.

`SYSTEM_ALERT_WINDOW`, `BIND_ACCESSIBILITY_SERVICE` and `REQUEST_INSTALL_PACKAGES` are all declared (`AndroidManifest.xml:5-21, 156-167`). Each is legitimate here — the floating capture button, the app's whole mechanism, and the update path — but the combination is the one Android treats as a remote-access tool, and it is worth saying so plainly in the threat model rather than leaving it implicit.

The overlay itself is careful: a 58dp bubble with `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL`, so it takes touches only on itself and never blocks the app underneath (`CaptureService.java:155-166`), and it can always be removed by long-pressing it (`:146-154`).

What it does to him: the bubble sits on top of whatever app he is in, and a hostile app can draw its own overlay above it and take the tap meant for "علّم". That is a tapjacking route into Ingobia's capture, not out of it.

Fix: hide the bubble while a sensitive app is in front (the dictionary already knows which apps are payment or banking), and treat a tap on the bubble as untrusted until the capture it starts is his.

## SEC-5 — Low-medium. One confirmation can be reopened from recents.

Every confirmation screen sets `excludeFromRecents="true"` except `ConfirmStatus` (`AndroidManifest.xml:71-73` versus `:53-57, 59-62, 67-70, 74-79`). A status confirmation therefore can appear in the recents list and be pressed again later, after he has forgotten it.

Fix: add the flag. It is one attribute, and the other four screens already have it.

## SEC-6 — Low. The service does not declare itself an accessibility tool.

`android:isAccessibilityTool="true"` is absent from the service declaration (`AndroidManifest.xml:156-167`). On Android 12+ that changes what the system tells him when he enables it, and how the service is treated when the phone is idle. It is not a hole; it is a trust signal that is missing.

## SEC-7 — Low. `CallerAnnouncer` is exported, but it validates what it receives.

Exported with `PHONE_STATE` (`AndroidManifest.xml:148-154`), which is protected, and the receiver re-checks both the action and `EXTRA_STATE_RINGING` before it does anything (`CallerAnnouncer.java:54-63`). A hostile app cannot make it announce a caller. No fix needed; recorded so the next audit does not re-open it.

---

## Next installments

2. **Storage and data, finished**: every SharedPreferences file and what is in it, the export log's path and permissions, what `Trail` holds that `LogMask` does not mask, and anything in the APK that should not be there (strings, keys, endpoints).
3. **Robustness**: every swallowed exception classified fail-open or fail-closed with its consequence; nulls, empty lists, malformed screens and hostile trees reaching a decision; bounds on everything parsed.
4. **Clean code**: dead code, duplicated logic, functions doing two things, names that lie, rules implemented twice.
5. **The algorithm, end to end**: every decision point from his words to the action on screen, with inputs, thresholds, stops, and the state carried between steps.

---

# Installment 2: storage and data

**Where everything lives.** One SharedPreferences file, `ingobia`, used at 58 call sites, and a handful of files in `getFilesDir()`: `notes.tsv`, `habits.tsv`, the learned map, the model packs, the self-test output. All of it is app-private — `MODE_PRIVATE`, `getFilesDir()`, no `getExternalFilesDir`, no world-readable path anywhere. `allowBackup=false` keeps it out of adb backup.

**What is in it that should not be.** Nothing that is unencrypted and sensitive. API keys are AES/GCM under an AndroidKeyStore key (`KeyVault.java:43-92`). The one thing worth naming: the same single prefs file holds his notes, his habits, his learned routes, his settings and his encrypted keys, so a single `clear()` or one corrupt write loses all of it at once. That is a durability risk, not a disclosure one. Split the key slots from the state, or at least keep an export path that is not the log.

**What the log prints.** `SafeLog` physically cannot carry Arabic — one non-ASCII character and the whole token becomes `?` (`SafeLog.java:62-75`) — so his words, names and message bodies cannot reach the machine log by any path I could find. The human log (`Trail`) is app-private and does hold contact names in a few lines ("المرسل إليه: «…»"); the export path masks them (`LogMask.java:9-30`). That is consistent, and the discipline is the thing to test: a test that fails if any log call is ever handed a node's text is the cheapest guard.

**In the APK.** No keystore, no key material, no `.jks`; the signing key lives in a separate private repo, which is right. The endpoints are the GitHub Pages update URL and the user's chosen cloud provider.

# Installment 3: robustness — every swallowed exception, classified

157 `catch` blocks named `ignored`, out of 331 total. Classified by what happens when the exception fires:

| Class | Count (approx.) | Where it matters | Verdict |
| --- | --- | --- | --- |
| Fail-closed: returns false / "" / does nothing, and the caller treats that as "did not happen" | ~130 | `tap()` returns false (`WhatsAppStatusService.java:183`), `typeInto` falls to `NO_FIELD` (`:443-447`), `Routes.read` falls back to PROPOSED (`:80-93`), `KeyVault` refuses to decrypt | Safe. This is the majority, and it is why the app is not a pile of holes. |
| Fail-open: returns true or a permissive default when it cannot tell | 3 | `Net.online` returns true on any exception (`Net.java:15, 28`); the gate's node reads default `enabled`/`visible` to true when the property read throws (`WhatsAppStatusService.java:660-662`); `learnWayIn` swallows an interrupt and carries on to explore (`PlanRun.java:200`) | None turns a refusal into a permission, but each turns "I don't know" into "yes". `Net.online` is the one he feels: an offline phone reports a provider error instead of «مفيش نت». |
| Swallow-and-continue in a decision path | 2 | the model classify block (`ListeningService.java:340-359`) and the whole lesson/learning block (`:837-847`) | A thrown classifier silently means "no model answer" and the app falls through to habits. The direction is safe; the silence is not — nothing in the log says the model failed. |
| UI-only | ~20 | toasts, speech, view building | Harmless. |

**Hostile or malformed input reaching a decision.** The paths that parse something external are: the cloud reply (`Brain.parsePlan`, `RoutePlan.parse`), the screen tree (`SkelBuild`, `Dest`), and the model file (`IntentModel.decode`). Each refuses rather than repairs: `IntentModel.decode` throws the model away on a format mismatch and re-seeds (`IntentModel.java:492-519`), `RoutePlan.parse` returns null on any hole (`:57-88`), `Skel` drops nodes it cannot describe (`Skel.java:56-71`). `Json.parse` is hand-written; I did not find a path where a truncated body reaches an index without a bounds check, but it is the piece I would fuzz first.

# Installment 4: clean code — the rules implemented twice

This is the part that matters most, because every one of these is a place where the next defect will come from: two implementations of one rule, and the day they disagree nobody notices.

| # | The rule | Implemented at | Drift risk |
| --- | --- | --- | --- |
| C1 | "This confirmation can only be pressed once" | `Pending` token (`Pending.java:31-37`), `ConfirmPlan.ran` (`:29`), `ConfirmRoute.ran` (`:34`), `ConfirmStatus.posted` (`:28`), `ConfirmCall.dialled` (`:32`) | **Already drifted.** Only the `Pending` version survives a recreation. The other three can act twice. |
| C2 | "The app in front is the app I think it is" | `typeInto` (`WhatsAppStatusService.java:439-440`), `stepMessage` (`:306-307`), `walk` (`:837-838`) | **Already drifted.** `tap()` — the executor every route uses — does not check it at all (`:158-185`). |
| C3 | "This field is the one I may type into" | `stepMessage`'s hint test (`:348-349`) and `Typing.looksLikeSearch` (`Typing.java:250-258`) | Two different notions of "the right box". A chat box passes the first and fails the second; a search box the reverse. |
| C4 | "Who is this message for" | `Recipient.split` (`Recipient.java:54-74`), then `Contacts.find2` again in `Runner.message` (`Runner.java:128`) and again in `PlanRun.prepare` (`:58`) | One sentence can resolve the same name twice, by two methods, and the second resolution is the one that dials. |
| C5 | "Which app does he mean" | `Apps.resolve` (dictionary), `AppIndex.hitFor` (installed list), `Wa.installed` — 12 call sites across three mechanisms | Three answers to one question; `PlanRun` alone uses all three (`:73, :186, :222, :271, :302`). |
| C6 | "What he is about to see" | `Actions.describe` (`Actions.java:50`), `Plan.describe` (`Plan.java:211`), `RoutePlan.describe` (`RoutePlan.java:145`) | Three renderings of the same promise. The route one prints the model's sentence, not the target — which is how the confirmation came to describe one thing and tap another (audit S1). |
| C7 | "May this route act" | `RouteState.mayAct` (`RouteState.java:57-60`) and the service's own checks (`WhatsAppStatusService.java:705-716`) | The state is read twice; the second read adds `userConfirmed` handling the first does not know about. |
| C8 | "Is this number safe to dial" | `Dial.whyNot`, `Contacts.find2`, and `CallerAnnouncer.sameNumber` (`:51-58`, **no caller — dead code**) | A number-matching rule that nothing uses, kept alive by the compiler. |
| C9 | "May the model decide" | `modelLive()` read at two call sites (`ListeningService.java:342, :653`) | Same rule, two places; a third call site added later will forget it. |
| C10 | "What is logged" | `SafeLog` (codes, ASCII only) and `Trail` (Arabic sentences, private) | Two logs with different privacy properties and no single rule saying which goes where. |

**Dead code and names that lie**, smaller but real: `RouteState.usable` is called only from `walk` while `mayAct` is the real boundary; `CallerAnnouncer.sameNumber` has no caller; `Dest.className` has no caller outside tests; `PlanRun.learnWayIn`'s name says it learns, and it also walks; `ConfirmPlan.AUTO_CLOSE_MS` is 30 s while `Pending.LIFE_MS` is 120 s, so the screen closes long before the token expires — harmless today, and exactly the kind of pair that drifts.

**The one-line summary of installment 4**: the app's safety is written once per screen instead of once per rule. `Pending` is the right pattern and only one of five screens uses it; `SafetyGate` is the right pattern and only the explorer uses it.

## Change made after this audit, 12 December 2026: the service scope widened

This section is ours, added after the audit above was written. Nothing in the audit itself has been edited.

**What changed.** `res/xml/accessibility_service_config.xml` no longer names `android:packageNames`, so the
accessibility service can read the screen and act in any application, not only WhatsApp and WhatsApp Business.
It also now declares `android:canPerformGestures="true"`, which the general tap needs and which the earlier
configuration omitted, silently disabling every dispatched gesture.

**Why.** Full control of the phone, tap, type, swipe and open any app, is the requirement the owner stated. A
service scoped to one application cannot deliver it, and the gesture capability is a precondition for the taps.

**What the permission text now promises.** `res/values/strings.xml` no longer says the service only posts a
WhatsApp status. It says the service reads what is on screen and acts by itself in any app, opening, tapping,
typing and posting a status when he says so, and that nothing happens without his confirmation. Text that
promised less than the permission granted would have been the more serious problem.

**What did not change.** The confirmation gate: every action still passes `Touch.decide` before it happens, and an
irreversible action still needs his press on a screen that shows exactly what will be done. Widening what the
service can see is not a licence to act anywhere silently.

**What pins this now.** `test/SecScanTest.java` used to assert the config named its packages; that assertion is
gone because it no longer describes the product. It now asserts the honest properties instead: the config declares
screen reading and gesture performance, and the permission text says both that it can act in any app and that
nothing happens without his confirmation.

## Second change made after this audit, 12 December 2026: the gesture permission removed, the text corrected

This section is ours, added after the audit above and after the first post-audit section. Nothing in the audit
itself has been edited.

**What changed.** `res/xml/accessibility_service_config.xml` no longer declares `android:canPerformGestures`. The
code that would use it, `Live.read`, `Live.tap` and `Live.click`, has no callers, and it is not ready to be wired:
`Live.read` trusts the caller's expected package instead of reading the one in front, and `Live.tap` dispatches a
gesture at raw coordinates with no package check at all. A permission declared for code nothing calls is a
permission promised for nothing.

**The permission text, corrected.** It said the service can act in any app. The code does not do that: the service
reads and acts on WhatsApp's screen, and reads the screen in front only while it is learning a route. The text now
says exactly that, and still says nothing happens without his confirmation. A permission screen that promises more
than the code does is the same defect as an audit that stops matching the code.

**What is pinned now.** `test/SecScanTest.java` asserts that no gesture permission is declared while nothing uses
it, that the dormant gesture code is still present (so removing it is a decision, not an accident), that the
permission text names WhatsApp, that the wider reading is described as the learning case, and that the old "any
app" claim is gone.

**What must happen before the gesture permission comes back.** Wire the driver to a real caller, make `Live.read`
read the foreground package rather than trust the caller, give `Live.tap` a foreground-package check, and put both
behind the same `RouteTap` gate the node taps already pass.
