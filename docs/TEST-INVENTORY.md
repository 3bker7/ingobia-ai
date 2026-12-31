# What the test suite actually is — inventory, and what it does not have

Written 31 December 2026 by the release gate, against the published tree **70452c2c (487 / 8.155)**.
Every number here was produced by reading the tree, not estimated. The suite runs 413 programs; 402 of
them are distinct classes (test/run.sh names eleven of them twice).

This file exists so the next inventory starts from a written rule set instead of from the beginning.
The rule set is at the bottom; run `python3 tools/mutation_gate.py --tree .` for the mutation number.

## The counts

| Category | Tests | How a test lands here |
|---|---|---|
| unit | 187 | one class, called directly, no shipped path |
| state | 94 | a multi-step flow or a session carried across calls |
| integration | 56 | drives `ShippedPath`, the whole pipeline end to end inside the JVM |
| security | 27 | the test's name and body are about a guard, a refusal or a permission (`*Gate*`, `*Guard*`, `Ethics*`, `Untrusted`, `Perms`, `Money*`, `Consent`, `Lock*`, `DangerWords`) |
| property | 19 | sweeps a generated space (`new Random(`, a seed) |
| boundary | 11 | a named edge: `12:00`, `00:00`, day 31, day 29, zero |
| contract | 3 | reads `version.json` and asserts its keys: `PatchSizeTest`, `PrevArchiveTest`, `ReleaseTest` |
| concurrency | 3 | starts a thread: `LimitsTest`, `NoSleepTest`, `SectionPathTest` |
| performance | 2 | asserts a time or memory budget: `EngineHeapTest`, `WatchdogTest` |
| **E2E** | **0** | — |
| **fuzz** | **0** | — |
| **mutation** | **0** | — |

## The three zeros, said plainly

- **E2E: zero.** No test runs on a phone or an emulator. Every "end to end" test here stops at
  `ShippedPath`, which is a hand-written mirror of `ListeningService` running on a desktop JVM. The
  phone's own classes — `ListeningService`, the microphone, the audio streams, the settings screens —
  are never executed by this suite. A green suite is evidence about the mirror, not about the phone.
- **fuzz: zero.** No test throws generated or malformed input at a parser looking for a crash. The
  corpora are fixed sentence lists; they are not fuzzing.
- **concurrency on writes: zero.** Three tests start threads (`LimitsTest`, `NoSleepTest`,
  `SectionPathTest`) and all three use them for sleeps and main-thread timing. No test writes the same
  file or the same store from two threads, and no test asserts what happens when two writes overlap.
  There is no `synchronized` and no lock anywhere under `test/`.
- **mutation: zero.** There is no mutation testing in the project and no tool for it. The percentage in
  `tools/mutation_gate.py` is produced by that script, hand-written mutations, not by a framework.

## Contract: what it does and does not pin

The only serialized shape any test pins is `version.json`: `versionCode`, `previous[0]`, the patch block
names, the archive names, the sha of the published file. There is no other API response shape in the
app, so there is nothing else to pin — but it is worth saying out loud that the app's own stored
formats (reminders, routes, the learned dictionary) are exercised by behaviour, not by a contract test
on their bytes.

## The mutation baseline

`python3 tools/mutation_gate.py --tree .` — 22 mutations, **45.5% killed (10 of 22)**, 0 timeout, on
tree 70452c2c. The twelve that survived are the next work, in the order they matter:

1. **M16 — a volume id that runs as mute.** Nothing in the corpora or the battery notices that
   «زود الصوت» is executed as «اسكت». This is the worst survivor: it is a wrong action a person feels.
2. **M14, M15 — the repeat values.** «كل نص ساعة» becoming hourly, and «كل ربع ساعة» becoming half an
   hour, move nothing. No test asserts the value of a repeat rule.
3. **M02 — «متأخر» in the alarm** no longer asking.
4. **M03 — the day-offset offer in the reminder** never firing.
5. **M04 — a zero-length timer** being accepted.
6. **M08 — the ring test flipped to `or`.**
7. **M09, M10 — the reason-hour table's default and its trailing letter.**
8. **M20 — harakat no longer dropped** in `NameSlot`.
9. **M21, M22 — the Arabic digit and the «و» prefix boundaries.**

## The rule set (so the next inventory uses the same rules)

Each test is classified by the first rule that matches its source, in this order:

1. `version.json` / `JSONObject` / `optInt(` / `optString(` → contract
2. `Thread` / `ExecutorService` / `CountDownLatch` → concurrency
3. `ShippedPath` → integration
4. `nanoTime`/`currentTimeMillis` together with `budget`/`deadline`/`watchdog`/`Heap` → performance
5. `new Random(` / `seed` → property
6. the test's name matches `Gate|Guard|Safe|Safety|Ethics|Untrust|Perm|SecScan|Consent|Lock|Danger|Refus|Money|Spend|Privacy|Protect` → security
7. `12:00`, `00:00`, day 31, day 29, «آخر الشهر», «صفر» → boundary
8. `session|state|step` (any case) → state
9. otherwise → unit

The security bucket is the one rule that reads the name rather than the body, because "does this test
assert a refusal" is not a thing a regular expression settles. Everything else is read from the code.
