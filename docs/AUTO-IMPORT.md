# Getting the export into Ingobia without him hunting for a file

Written 13 December 2026, after release 5.46. This is the finding and the decision for the last open
piece of the handover: how a movement recorded in Ingobia AI becomes a movement inside Ingobia with no
file picker in between.

## What Ingobia is on his phone

Not a web page he opens in a browser. The daftar-app repo carries `daftar.apk`, and its own package info
says `com.daftar.app` versionCode 113, versionName 2.11, targetSdk 34, minSdk 26. Its contents are a
WebView wrapper around `assets/www` (the same `app/` folder as the web build), with one activity
(`.MainActivity`), one non-exported `.CaptureProvider`, and intent filters for `ACTION_SEND` and
`ACTION_SEND_MULTIPLE` on `image/*`, `application/pdf`, `application/vnd.ms-excel` and
`application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`.

That single fact settles most of the question: his movements live in IndexedDB inside that WebView. They
are not a file on disk, so no other app can write a movement by writing a file anywhere. The only two
ways anything gets into that page are (a) the system file picker the page itself opens, and (b) an
intent that `MainActivity` reads and hands to the page.

## What Android allows between two apps

- An app cannot write into another app's private storage. Not its files dir, not its databases, not its
  WebView data. Scoped storage on Android 10+ makes that structural rather than a permission he could
  grant.
- An app can hand a file to another app two ways: a share intent carrying a `content://` URI with a
  read grant, or a public collection (`MediaStore.Downloads`) that both can see. Neither one puts the
  bytes inside the other app's database; the receiving app still has to read them and act.
- So "the app drops the file where Ingobia picks it up" is only meaningful if Ingobia is told to look
  there. It cannot discover it.

## What is true today, and one real defect

`RecordStore.export` writes to `getExternalFilesDir("exports")`, i.e.
`/sdcard/Android/data/ai.ingobia.voice/files/exports/`. On Android 9 (his phone) that folder is reachable
with the phone's own file manager, though it is buried under `Android/data`. From Android 11 on,
`Android/data` is not browsable by the document picker at all, so on any newer phone the export lands
somewhere the picker cannot go: the import would look broken with no error to show. That is a defect in
what 5.46 ships, not a preference.

`UxStore` already solves the same problem the right way: on Android 10+ it writes through
`MediaStore.Downloads`, on Android 9 it writes Downloads directly, so the file is in his Downloads folder
where he actually looks. The export should use the same route.

## The decision

1. **The export moves to Downloads.** Same public folder as the UX log, same two-path code
   (MediaStore on 10+, direct on 9), so the file is findable on every phone and survives a reinstall of
   Ingobia AI. This makes the manual import work everywhere, which is the only path that exists today.
   Code work, next row.
2. **The zero-picker path is one explicit share, not a folder.** Ingobia AI writes the export through a
   `FileProvider`, then sends `ACTION_SEND` with `application/json` and the `content://` URI, addressed
   to `com.daftar.app` directly rather than through a chooser. The button only appears when
   `queryIntentActivities` says that app actually accepts `application/json`; otherwise it stays hidden
   and the Downloads path is what he uses. That way the sending half ships now, harms nobody, and lights
   up the day the receiving half exists.
3. **The receiving half is work in Ingobia, and it is not in the repo.** `MainActivity` has to accept
   `application/json` in its `SEND` filter, read the URI, and pass the text into the page (the page
   already has `import-ai.js` and its 40 tests). The wrapper's source is not in `daftar-app`; only the
   built `daftar.apk` is committed. So this half cannot be built from here, and that is the one open
   fact, not a design question.
4. **Nothing gets written into Ingobia behind his back.** Even with the share in place, the page shows
   the import sheet and he presses to save, exactly like a manual import. The share removes the file
   hunting, not the confirmation. That keeps the rule that nothing is saved without his press.

## What this does not do

- It does not make movements appear in Ingobia with zero taps, and cannot, because Ingobia's data is
  inside its own WebView. The realistic best is: he says the movement to Ingobia AI, taps once to send it
  to Ingobia, and confirms on the sheet that already exists.
- It does not touch the PWA route. A `share_target` in `manifest.webmanifest` would help only if he used
  Ingobia in Chrome; he uses the APK, so that is not the path.
