# Package for plan row 27: the vulnerability scan

Row 27 is a gate row. The two audit installments that exist (`docs/SECURITY-AUDIT.md`,
`docs/SECURITY-AUDIT-2.md`) reviewed the component surface and the storage. A vulnerability scan asks a different
question: what the app ships, what it can reach, and what it trusts that it did not make.

Everything below is measured from the tree at this commit. Where a number is a count, it says how it was counted.

## What ships

- `assets/` holds 33 files, 2.3 MB: the lexicons and bigram tables (`lexicon-words.tsv`, `bigrams.tsv`,
  `words-sorted.tsv`, `bigrams-sorted.tsv`, `hot-words.tsv`, `hot-index.tsv`), the app dictionary (`apps.tsv`,
  `appdict.tsv`, `apps.json`, `launcher.tsv`, `compound.tsv`), the model (`model.bin`), the digit net
  (`digit-net.bin`, `digit-net.bin.json`), the held-out and coverage sets, and one test wav.
- No native libraries are built into this flavour: `build.sh` produces `ingobia-ai-nonative.apk` without `lib/`, and
  the full flavour adds arm64-v8a and armeabi-v7a.
- **There is no `LICENSE` file in the repository**, and no third-party copyright header anywhere in `src/`. The code
  is all ours; the question is what came from outside and is shipped without its licence.

## What it can reach

Seventeen distinct endpoints appear in `src/`, in 33 places where a connection is opened:

- model and speech: `https://integrate.api.nvidia.com/v1`, `https://generativelanguage.googleapis.com/v1beta/...`,
  `https://api.groq.com/openai/v1`, `https://api.tavily.com/search`;
- content it reads for a command: `https://ar.wikipedia.org/w/api.php`, `https://www.youtube.com/results`,
  `https://www.instagram.com/explore/tags/`, `https://t.me/s/`;
- its own release channel: `https://3bker7.github.io/ingobia-ai/version.json`;
- **a download it trusts without a checksum**: `https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/ara.traineddata`
  is fetched at runtime and used as OCR data. The file is not pinned by hash, and the URL is a moving branch.

## What is exported, and why

From `AndroidManifest.xml`:

| component | exported | why it must be |
|---|---|---|
| `Home` | true | the launcher activity |
| `ElderActivity` | true | the one-button screen, opened by its own launcher icon |
| `ElderIcon` | true | an `activity-alias` so the simple screen can be its own icon |
| `WhatsAppStatusService` | true | an accessibility service has to be bindable by the system |
| `BootReceiver` | true | `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`, both system-protected |
| `CallerAnnouncer` | true | `PHONE_STATE`, a protected broadcast; it validates the action and state before acting |
| `ExportProvider` | **false** | with `grantUriPermissions="true"`, so only a URI the app hands out is readable |

## The permissions, and the reason each one exists

`INTERNET`, `ACCESS_NETWORK_STATE` (the model endpoints and the release channel); `RECORD_AUDIO` (the command);
`CALL_PHONE` (place the call he asked for); `READ_CONTACTS` (resolve a name to a number, and feed the trail's name
mask); `QUERY_ALL_PACKAGES` (open an app by its name); `FOREGROUND_SERVICE`, `_MICROPHONE`, `_SPECIAL_USE` (listening
and capture while he is in another app); `POST_NOTIFICATIONS`, `VIBRATE` (the status and stop notices);
`REQUEST_INSTALL_PACKAGES` (the update path); `RECEIVE_BOOT_COMPLETED` (keep listening after a restart);
`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (so the phone does not kill the service); `READ_PHONE_STATE`, `READ_CALL_LOG`
(announce a caller); `SYSTEM_ALERT_WINDOW` (the floating capture button); `READ_CALENDAR`, `WRITE_CALENDAR` (the
appointments he asks for).

## What this scan is asked to answer

1. **Supply chain.** The OCR data is fetched from a moving branch with no hash. What is the smallest change that makes
   a substituted file fail closed? The same question for `model.bin` and `digit-net.bin`, which ship inside the APK
   with no recorded provenance.
2. **Licences.** The OCR data comes from `tesseract-ocr/tessdata_fast`, and the app has no `LICENSE` file and no
   attribution screen. What must be shipped with it, and is anything else in `assets/` of outside origin?
3. **The exported surface.** Which of the exported components can a hostile installed app actually drive, and what
   does it get? `CallerAnnouncer` and `BootReceiver` were reviewed in installment 1; the accessibility service and the
   launcher activities were not reviewed from this angle.
4. **The endpoints.** Which of the seventeen can receive anything he said, and under what setting? The cloud paths are
   opt-in; the scan should say which one could send a sentence without him turning it on.
5. **Permissions.** Which permission could be dropped without losing a feature he asked for, and which is declared but
   not used anywhere in `src/`.

Answer with numbered findings: file or manifest line, what it does to him, and the smallest fix. Say plainly when a
claim here does not match the tree.
