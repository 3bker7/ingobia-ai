# Vulnerability scan — plan row 27

Outside reader: DeepSeek, the same session, 14 December 2026, given `docs/VULN-SCAN-PACKAGE.md`. It said plainly that
it could not see the tree and that its findings are against the package; everything below the line is its text. Our
verification follows it.

## What we checked in the tree, finding by finding

**Its first finding does not hold, and the mistake was mine.** The package said the OCR data is "a download it trusts
without a checksum". That is wrong: `PictureRead.java:16-19` pins the model by URL, size (`MODEL_BYTES = 1432056`) and
`MODEL_SHA256`, `TessRead.ready` reads the file and calls `PictureRead.modelOk(all)`, and `modelOk` refuses a wrong
size or a wrong hash. I downloaded the file from that URL and computed its SHA-256 in this session: it is
`e3206d3d…b3e729`, 1,432,056 bytes, exactly what the code pins. So a substituted download is refused, and the reader
was answering my wrong sentence. The URL is a moving branch, which means an upstream change breaks OCR until the pin is
updated; that is an availability cost, not the substitution hole I described.

**Its licence findings hold.** There is no `LICENSE` file in the repository, and nothing in the app names
`tesseract-ocr/tessdata_fast` or its copyright holders. Apache-2.0 requires the notice, so this has to close before a
release.

**Its provenance finding holds as a gap.** `model.bin` and `digit-net.bin` ship inside the APK with nothing recording
where they came from or what they should hash to. That is not a runtime substitution, but the scan cannot show the
model is the model we trained.

**Its permission question is half answered here.** `READ_CALL_LOG`, `READ_PHONE_STATE` and `WRITE_CALENDAR` are each
used in `src/`, so they are not idle. A permission-by-permission mapping of every declaration to the API that needs it
is still to be done, and it is the honest way to answer the rest.

**Its two plain statements are fair.** `WhatsAppStatusService` must be exported for the system to bind it, and the guard
is `BIND_ACCESSIBILITY_SERVICE`, which the package should have said instead of "has to be bindable". And the package
did contradict itself: it said the cloud paths are opt-in and then asked which path could send a sentence without him
turning it on. The second was asking whether any path lacks the gate; it read as a contradiction because it was written
badly.

---

Based only on the package text you supplied, I cannot verify the actual tree or AndroidManifest.xml. The numbered findings below are therefore limited to claims visible in the package, plus one place where the package itself is internally inconsistent. I will mark that plainly.

Finding 1 — Supply chain: OCR data fails open

File/line: package text, “a download it trusts without a checksum” (raw.githubusercontent.com/.../tessdata_fast/main/ara.traineddata).

What it does to him: the app fetches OCR data from a moving branch at runtime. If that branch is changed or a network attacker substitutes the file, the app has no hash to reject it. The user’s OCR input can be processed with attacker-controlled data.

Smallest fix: pin the expected SHA-256 of ara.traineddata in src/, compute the hash after download, and refuse to use the file unless it matches. Keep the URL pinned to a commit, not main.

Finding 2 — Supply chain: shipped model files have no provenance

File/line: package text, model.bin and digit-net.bin inside assets/.

What it does to him: the package says these ship in the APK with no recorded provenance. That is not a runtime substitution bug like Finding 1, but it means the scan cannot show where the model came from, who built it, or whether it was modified.

Smallest fix: record a build-time SHA-256 for each shipped model in a manifest or build script, and verify those hashes before packaging.

Finding 3 — Licence: Tesseract data needs Apache-2.0 compliance

File/line: package text, “no LICENSE file in the repository” and OCR data from tesseract-ocr/tessdata_fast.

What it does to him: tessdata_fast is Apache-2.0 . Shipping it without the licence text and without any attribution screen is a compliance gap. The user is not directly harmed in the app, but the distributor is shipping outside the licence terms.-
7

Smallest fix: ship the Apache-2.0 licence text with the app and add a third-party notices screen that names tesseract-ocr/tessdata_fast and its copyright holders.

Finding 4 — Licence: other assets/ origin is not established by the package

File/line: package text, “is anything else in assets/ of outside origin?”

What it does to him: the package says the code is “all ours,” but it does not prove the lexicons, bigram tables, app dictionary, or held-out sets are original. If any of those were copied from an outside corpus, the same attribution gap exists.

Smallest fix: add a provenance table for every file in assets/, with source URL, licence, and SHA-256. If any file has no traceable outside origin, record that assertion explicitly.

Finding 5 — Exported surface: WhatsAppStatusService is the real hostile-app target

File/line: package text, manifest table, WhatsAppStatusService exported true.

What it does to him: the package says an accessibility service “has to be bindable by the system.” That is true for the system, but exported="true" on an accessibility service is not automatically harmless. The package does not show whether the service is protected by BIND_ACCESSIBILITY_SERVICE or what its accessibility config allows. If a hostile installed app can bind it without the system’s accessibility gate, the service’s screen-reading and gesture capabilities are exposed.

Smallest fix: confirm the service declaration includes android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE", and set the accessibility config to the minimum event types and canRetrieveWindowContent/canPerformGestures the feature actually needs. If the package cannot show that, treat this as unreviewed.

Finding 6 — Exported surface: Home and ElderActivity are launcher entry points

File/line: package text, manifest table, Home and ElderActivity exported true; ElderIcon is an activity-alias.

What it does to him: these are launcher activities, so any app that can start an activity can launch them. The package does not describe what extras or data they accept. A hostile app can at least bring the elder screen or main screen to the foreground; whether it can do more depends on unstated Intent handling.

Smallest fix: for both activities, reject unexpected Intent actions and extras at entry, or use a signature-level permission if they are not meant to be started by arbitrary apps.

Finding 7 — Endpoint: a cloud path can receive speech without opt-in

File/line: package text, endpoints section, “the cloud paths are opt-in; the scan should say which one could send a sentence without him turning it on.”

What it does to him: the package lists NVIDIA, Google Generative Language, Groq, and Tavily as model/speech endpoints, then asks which one can send a sentence without the opt-in. The package does not identify that endpoint. So the claim “cloud paths are opt-in” is not backed by the package text.

Smallest fix: trace every call site that sends recorded audio or transcribed text. Add an explicit user-visible setting gate before any such call, and make the default “local only” for command sentences.

Finding 8 — Permissions: REQUEST_INSTALL_PACKAGES is the one to scrutinize for removal

File/line: package text, permissions list, REQUEST_INSTALL_PACKAGES (the update path).

What it does to him: this permission lets the app ask the system to install an APK. Combined with the release channel https://3bker7.github.io/ingobia-ai/version.json, it is the update path. If the user did not ask for in-app updates, this is a high-impact permission that can be dropped.

Smallest fix: if updates can be handled by the Play Store or by the user manually, remove REQUEST_INSTALL_PACKAGES and the in-app APK download/install path.

Finding 9 — Permissions: the package does not say which permission is declared but unused

File/line: package text, question 5: “which is declared but not used anywhere in src/.”

What it does to him: the package asks the scan to answer this, but the package text itself does not provide the answer. It says each permission has “the reason each one exists,” but that is a claim, not a static-analysis result.

Smallest fix: run a manifest-vs-src/ scan: for each declared permission, map it to the API that requires it and grep src/ for that API. Remove any permission with no call site. The package text alone cannot name it.

Plain statement of a package mismatch
The package says WhatsAppStatusService must be exported because “an accessibility service has to be bindable by the system.” That is not the same as requiring exported="true" without a permission guard. An accessibility service is bound by the system through BIND_ACCESSIBILITY_SERVICE; the package does not show that guard. So the stated “why it must be” does not match what the package actually demonstrates.

Plain statement of an internal inconsistency
The package says “the cloud paths are opt-in” and then asks the scan to identify “which one could send a sentence without him turning it on.” Those two statements cannot both be true as written. Either one path is not opt-in, or the question is asking for a path the package has not described.
---
Based only on the package text you supplied, I cannot verify the actual tree or AndroidManifest.xml. The numbered findings below are therefore limited to claims visible in the package, plus one place where the package itself is internally inconsistent. I will mark that plainly.
---
Finding 1 — Supply chain: OCR data fails open
---
File/line: package text, “a download it trusts without a checksum” (raw.githubusercontent.com/.../tessdata_fast/main/ara.traineddata).
---
What it does to him: the app fetches OCR data from a moving branch at runtime. If that branch is changed or a network attacker substitutes the file, the app has no hash to reject it. The user’s OCR input can be processed with attacker-controlled data.
---
Smallest fix: pin the expected SHA-256 of ara.traineddata in src/, compute the hash after download, and refuse to use the file unless it matches. Keep the URL pinned to a commit, not main.
---
Finding 2 — Supply chain: shipped model files have no provenance
---
File/line: package text, model.bin and digit-net.bin inside assets/.
---
What it does to him: the package says these ship in the APK with no recorded provenance. That is not a runtime substitution bug like Finding 1, but it means the scan cannot show where the model came from, who built it, or whether it was modified.
---
Smallest fix: record a build-time SHA-256 for each shipped model in a manifest or build script, and verify those hashes before packaging.
---
Finding 3 — Licence: Tesseract data needs Apache-2.0 compliance
---
File/line: package text, “no LICENSE file in the repository” and OCR data from tesseract-ocr/tessdata_fast.
---
What it does to him: tessdata_fast is Apache-2.0 . Shipping it without the licence text and without any attribution screen is a compliance gap. The user is not directly harmed in the app, but the distributor is shipping outside the licence terms.-
7
---
-
7
---
Smallest fix: ship the Apache-2.0 licence text with the app and add a third-party notices screen that names tesseract-ocr/tessdata_fast and its copyright holders.
---
Finding 4 — Licence: other assets/ origin is not established by the package
---
File/line: package text, “is anything else in assets/ of outside origin?”
---
What it does to him: the package says the code is “all ours,” but it does not prove the lexicons, bigram tables, app dictionary, or held-out sets are original. If any of those were copied from an outside corpus, the same attribution gap exists.
---
Smallest fix: add a provenance table for every file in assets/, with source URL, licence, and SHA-256. If any file has no traceable outside origin, record that assertion explicitly.
---
Finding 5 — Exported surface: WhatsAppStatusService is the real hostile-app target
---
File/line: package text, manifest table, WhatsAppStatusService exported true.
---
What it does to him: the package says an accessibility service “has to be bindable by the system.” That is true for the system, but exported="true" on an accessibility service is not automatically harmless. The package does not show whether the service is protected by BIND_ACCESSIBILITY_SERVICE or what its accessibility config allows. If a hostile installed app can bind it without the system’s accessibility gate, the service’s screen-reading and gesture capabilities are exposed.
---
Smallest fix: confirm the service declaration includes android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE", and set the accessibility config to the minimum event types and canRetrieveWindowContent/canPerformGestures the feature actually needs. If the package cannot show that, treat this as unreviewed.
---
Finding 6 — Exported surface: Home and ElderActivity are launcher entry points
---
File/line: package text, manifest table, Home and ElderActivity exported true; ElderIcon is an activity-alias.
---
What it does to him: these are launcher activities, so any app that can start an activity can launch them. The package does not describe what extras or data they accept. A hostile app can at least bring the elder screen or main screen to the foreground; whether it can do more depends on unstated Intent handling.
---
Smallest fix: for both activities, reject unexpected Intent actions and extras at entry, or use a signature-level permission if they are not meant to be started by arbitrary apps.
---
Finding 7 — Endpoint: a cloud path can receive speech without opt-in
---
File/line: package text, endpoints section, “the cloud paths are opt-in; the scan should say which one could send a sentence without him turning it on.”
---
What it does to him: the package lists NVIDIA, Google Generative Language, Groq, and Tavily as model/speech endpoints, then asks which one can send a sentence without the opt-in. The package does not identify that endpoint. So the claim “cloud paths are opt-in” is not backed by the package text.
---
Smallest fix: trace every call site that sends recorded audio or transcribed text. Add an explicit user-visible setting gate before any such call, and make the default “local only” for command sentences.
---
Finding 8 — Permissions: REQUEST_INSTALL_PACKAGES is the one to scrutinize for removal
---
File/line: package text, permissions list, REQUEST_INSTALL_PACKAGES (the update path).
---
What it does to him: this permission lets the app ask the system to install an APK. Combined with the release channel https://3bker7.github.io/ingobia-ai/version.json, it is the update path. If the user did not ask for in-app updates, this is a high-impact permission that can be dropped.
---
Smallest fix: if updates can be handled by the Play Store or by the user manually, remove REQUEST_INSTALL_PACKAGES and the in-app APK download/install path.
---
Finding 9 — Permissions: the package does not say which permission is declared but unused
---
File/line: package text, question 5: “which is declared but not used anywhere in src/.”
---
What it does to him: the package asks the scan to answer this, but the package text itself does not provide the answer. It says each permission has “the reason each one exists,” but that is a claim, not a static-analysis result.
---
Smallest fix: run a manifest-vs-src/ scan: for each declared permission, map it to the API that requires it and grep src/ for that API. Remove any permission with no call site. The package text alone cannot name it.
---
Plain statement of a package mismatch
The package says WhatsAppStatusService must be exported because “an accessibility service has to be bindable by the system.” That is not the same as requiring exported="true" without a permission guard. An accessibility service is bound by the system through BIND_ACCESSIBILITY_SERVICE; the package does not show that guard. So the stated “why it must be” does not match what the package actually demonstrates.
---
Plain statement of an internal inconsistency
The package says “the cloud paths are opt-in” and then asks the scan to identify “which one could send a sentence without him turning it on.” Those two statements cannot both be true as written. Either one path is not opt-in, or the question is asking for a path the package has not described.