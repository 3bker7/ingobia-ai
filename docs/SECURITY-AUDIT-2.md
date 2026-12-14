# Security audit — installment 2: storage and data

Outside reader: DeepSeek, in the session already used on this project, 14 December 2026. It did not write installment 1.
What it was given: `docs/SECURITY-AUDIT-2-PACKAGE.md` and the source of `ExportProvider.java`, `LogMask.java`,
`Trail.java` and `SafeLog.java`, plus the list of SharedPreferences keys and the file paths written under
`getFilesDir` and `getExternalFilesDir`. It was told the code is the arbiter and that a claim of mine which the code
contradicts should be said out loud.

It could not read the manifest or the export builder, so three findings it raised are answered here from the tree
rather than by it. Every finding below carries what the code actually shows; where the review and the tree disagree,
the tree wins and the disagreement is written down.

## SEC2-1 — `ExportProvider.resolve` checks names by substring, not by containment

**Confirmed.** `ExportProvider.java:38-45` rejects a name containing `/` or `..`, then builds `new File(dir, name)` and
returns it if `isFile()`. `isFile()` follows a symlink, so a symlink inside `exports/` pointing anywhere the app can
read would be served. The check is a denylist, not canonical containment.

**What it does to him, as the tree stands:** less than the review assumed. The provider is
`android:exported="false"` with `android:grantUriPermissions="true"` (`AndroidManifest.xml:203-207`), so a foreign app
cannot enumerate it and can only read a URI the app itself hands out. Nothing but the app writes into `exports/`, so
planting the symlink needs an attacker who already has his UID. The finding is real, its reach is narrow.

**Fix (still worth doing):** compare canonical paths in `resolve` rather than substrings.

## SEC2-2 — the package overstated that guarantee

**Confirmed, against my own text.** The package says a path outside the directory cannot be named through the
provider; the code's guarantee is "a name containing `/` or `..` is refused". The package now says what the code does.

## SEC2-3 — `LogMask.maskNames` recognises names by shape, and is wrong in both directions

**Confirmed in principle.** `LogMask.java:101-143` masks the span after a marker only when `looksLikeName` agrees, and
`looksLikeName` accepts any short all-Arabic run. So a real name without a marker survives, and a message word after a
marker is masked as if it were a person.

**Fix:** mask everything after a marker to the next stop, without the shape test. Over-masking a reason word is the
harmless direction; leaking a name is not.

## SEC2-4 — only two prefixes are reduced on the way out

**Confirmed.** `LogMask.mask` (`:26-33`) reduces a line only when it starts with `الصوت سمع:` or `كتبت:`; every other
line is returned unchanged, and `Trail.add` stores raw text. So any line that reaches `Trail` without one of those two
prefixes reaches the export verbatim.

**Fix:** mask at the point of writing to `Trail`, not at the point of export.

## SEC2-5 — `Trail` keeps his sentence on disk for a day

**Confirmed, with the review's premise corrected.** `Trail` writes raw lines to the same `ingobia` preferences file
(`Trail.java:17-19, 33-40`), capped at 40 lines and 24 hours. The review said this is exposed "if `allowBackup` is
true (not in this bundle)". It is not true: `android:allowBackup="false"` (`AndroidManifest.xml:36`). So the adb-backup
route is closed. What remains is a rooted or forensic read of the app's private storage, and the plain fact that his
spoken sentence is written to disk at all.

**Fix:** apply SEC2-4's masking at write time, so the on-disk copy is as reduced as the exported one.

## SEC2-6 — `SafeLog.token` admits short ASCII names and numbers

**Confirmed, and it is the finding that corrects a claim of ours.** `SafeLog.java:66-83` refuses any non-ASCII
character, so Arabic cannot get in, but a Latin-script name, a phone number or a handle is letters and digits under 24
characters and passes unchanged. The class docstring says "that is what makes a name impossible here". That is true for
Arabic names only.

**Fix:** a closed set of codes with typed facts, so the character class becomes the second line of defence instead of
the only one.

## SEC2-7 — the sink for `SafeLog` was not in the bundle

**Answered from the tree.** `SafeLog.lines` is printed only from `Home.measureIfAsked` when an adb intent asks for
`--es measure safelog` (`Home.java:69-95`). It is not called on start, on crash, or on any user path, so nothing is
written to logcat unless a device job asks for it. It is gated by an explicit external request rather than by
`BuildConfig.DEBUG`, which is worth tightening, and the review was right that the caller had to be shown.

## SEC2-9 — first fix in, measured: what the trail keeps

`Trail.add` now stores `LogMask.trail(line)` instead of the raw line (`Trail.java:33-40`, `LogMask.trail`). The rule
reduces the two summarised prefixes to their shape, masks anything after a name marker, and turns any digit run long
enough to be a phone number into «رقم»; codes and view ids stay, because they are the reason the trail exists.
`test/TrailKeepTest` feeds it a number, a spoken sentence and a code, and asserts the file copy.

**What that test found and this document records as still open:** a name with no marker in front of it - «رد محمود:
تمام» - still survives, because the mask recognises a name by the word before it. That is SEC2-3, and it is named as a
GAP in the test rather than asserted as correct. The precise fix is to mask against the names he actually has, which
needs the name book and a context, and it is its own step.

## SEC2-10 — second fix in, measured: what SafeLog keeps

`SafeLog.add` now sends every fact through `SafeLog.fact`, which keeps only three shapes: an upper-case code
(`WA_MESSAGE`), an id containing `:` `.` or `/` with a lower-case letter, and a number of one to four digits. Anything
else becomes `?`. That closes the review's finding without touching one of the 90 call sites: a Latin name, a phone
number and a handle are none of those shapes, so they are dropped, while the codes and counts the record exists for
still come through. `test/SafeLogTest` feeds `Mona`, `01012345678`, `mona_hassan` and Arabic, then a code, an id, a
package and a count, and then reads a whole entry back.

It is deliberately fail-closed: a bare word that is neither a code nor an id is dropped even when it was harmless, and
a view id written with a slash is still refused by the character rule, which it always was.

**What the rule costs, measured rather than assumed:** the tree passes 59 distinct literal facts to `SafeLog.add`. The
rule drops 5 of them - `money screen`, `late`, `labels`, `narrowed`, `finally`. All five are lower-case English
diagnostic words, none of them an identifier, and each shows as `?` in the record from now on. That is the price of
fail-closed, and it is small enough to pay; a future enum of codes can name those five as permitted literals for the
codes that use them.

**The eventual shape, not current work:** a closed enum of codes with typed facts, which would make the class
docstring true by construction. It is 90 call sites and 34 codes, so it lands on its own, measured, and not behind a
privacy fix.

## SEC2-8 — what it confirmed is already right

`ExportProvider` opens files `MODE_READ_ONLY` only, and `insert`, `delete` and `update` are no-ops.
`Trail` uses `MODE_PRIVATE` and its retention caps are correct as retention. `Trail.add` writes off the drawing thread.
`LogMask.mask` keeps the shape of a command and drops the words for the two prefixes it knows.
`SafeLog` refuses a foreign character outright rather than trimming it, which is the fail-closed choice.

## Order the review put the work in

`Trail` on disk, then lines that bypass `LogMask` on the way out, then `ExportProvider` containment, then
`SafeLog`'s short ASCII. That order is kept: SEC2-5 and SEC2-4 are the same fix in one place, and it is the next thing
to do.
