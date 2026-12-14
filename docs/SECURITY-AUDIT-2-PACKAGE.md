# Package for the second outside review: storage and data

For an outside reader who did not write installment 1. Installment 1 (`docs/SECURITY-AUDIT.md`, repo at `9b00dc0`)
covered the Android component surface and the data model at a high level. Its own installment list makes this one
**storage and data, finished**: every SharedPreferences file and what is in it, the export log's path and
permissions, what `Trail` holds that `LogMask` does not mask, and anything in the APK that should not be there.
Robustness is installment 3, clean code 4, the algorithm end to end 5.

Read the tree at the commit this file was added with. Where this document states a fact, it also states where in the
code it comes from, so a claim that has drifted is visible rather than trusted.

## What changed since 9b00dc0

Installment 1's findings and their status in the current tree:

| finding | what it was | status now | where |
|---|---|---|---|
| SEC-1 | the updater checked that a file was an APK, not that it was his APK | fixed: the declared `sha256` is compared with the downloaded file and the APK signature with the running app's | `Updater.java:189`, `Updater.java:201-202`, `UpdateTrust.judge` |
| SEC-2 | the accessibility service can read every window | unchanged and inherent; the mitigations are policy, not enforcement (no key events, no screen text in the machine log) | `res/xml/accessibility_service_config.xml` |
| SEC-3 | `BootReceiver` accepted an unprotected HTC boot action | fixed: the action is gone; only the two system-protected broadcasts remain | `AndroidManifest.xml:172-173` |
| SEC-4 | three high-risk permissions in one app, and an overlay in other apps' space | the second half is fixed: the bubble hides while an app that handles money is in front, a tap that still arrives is refused rather than run, and a long press removes the bubble. The permission combination itself stands, as it must, and is recorded in the threat model | `CaptureService.java:46-60, 160-166, 196`, `WhatsAppStatusService.java:191-198`, `Sensitive.java:28` |
| SEC-5 | one confirmation screen can be reopened from recents | fixed: every confirmation screen, `ConfirmStatus` included, now carries `excludeFromRecents="true"` | `AndroidManifest.xml:72, 77, 82, 88, 96, 100, 104, 109, 116, 123` |
| SEC-6 | the service did not declare itself an accessibility tool | fixed: the description says what it reads, where it acts, and that nothing happens without his confirmation | `res/values/strings.xml` |
| SEC-7 | `CallerAnnouncer` is exported | no fix needed, it validates the action and the state before acting | `CallerAnnouncer.java:54-63` |

One thing changed after the audit that matters for this installment: `android:canPerformGestures="true"` was removed
on purpose and has now been put back, after the four steps the audit required (a real caller, a foreground package
read that is checked rather than trusted, a foreground check in the tap, and the same `RouteTap` gate). A service
that can perform gestures can drive any app it can see, so the storage review should read the tap path with that in
mind: `WhatsAppStatusService.tapInBody`, `Live.tap`, `RouteTap.decide`.

## The storage inventory, as the tree stands

**SharedPreferences.** One file, named `ingobia` (`getSharedPreferences("ingobia", MODE_PRIVATE)`), written by
several classes. The keys the tree names, from literals in `src/`:

- send-once journal: `send_once_key`, `send_once_state`
- the live model and engine choices: `engine`, `model_live`, `intent_model`, `model_last`, `model_last_ms`,
  `model_last_text`, `model_last_why`
- the cloud path: `cloud_provider`, `cloud_model`, `cloud_base`, `cloud_models`, `cloud_route_on`, `key_ok_at`,
  `key_notice_shown`
- the task in flight: `task_verb`, `task_target`, `task_recipient`, `task_recipient_at`, `task_plan`, `task_number`,
  `task_failure`, `task_failure_at`
- small flags and state: `lookup_on`, `self_explore`, `learned_cleanup_53`, `last_heard`, `calllog_asked`,
  `vosk_etag_*`

Two of those names read like they hold text from his screen (`model_last_text`, `last_heard`, `task_plan`). The
question this review has to answer, key by key, is whether they hold his words, a name, a message, or a code, and
whether anything that holds them is also reachable from an export.

**Files.** Under `getFilesDir()`: `notes.tsv`, `habits.tsv`, `compose.tsv`, `send-ahead.log`, and the directories
`models`, `updates`, `exports`, `selftest`, `tess`. Under `getExternalFilesDir("exports")`: the exported log.

**The export path.** `ExportProvider` serves exactly one directory, `exports`, through a content provider whose
authority is the package name plus `.exports`; a path outside it cannot be named through the provider
(`ExportProvider.java:23-27, 44, 56`). What is worth checking is what gets written into that directory and whether
anything sensitive reaches it: the export is built from the human log, and the human log masks names through
`LogMask`.

**The machine log.** `SafeLog` holds at most 60 entries, each a code plus short ASCII tokens, and refuses anything
that is not a token (`SafeLog.java`). It is in memory, printed to logcat only when a device job asks for it.

**`Trail` versus `LogMask`.** `Trail` keeps the last 40 lines for 24 hours and is what he reads on screen; `LogMask`
is what keeps names out of the copy that leaves. The review's question: which lines reach `Trail` without passing
`LogMask`, and does any of them reach the export.

**The APK.** `assets/` carries the lexicons, the bigram tables, the app dictionary, `model.bin`, `digit-net.bin` and
one test wav. The review should say whether anything else is in there that should not be: a key, an endpoint, a
string that names a person, a file that only a test needs.

## What this review is asked for

For each finding: the line, what it does to him, and whether it is fail-open or fail-closed. A finding that turns
out to be wrong should say so, and the tree is the arbiter, not this document.
