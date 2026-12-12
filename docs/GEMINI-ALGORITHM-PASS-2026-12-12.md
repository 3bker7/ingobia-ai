---

**Editor's note, added 12 December 2026. This note is ours; it is not part of the model's answer, and the answer below it is left exactly as it was written.**

The lexicon figures in this answer (216,097 words and 311,795 bigrams, sometimes written 216k / 311k) are wrong. They are the byte sizes of the two lexicon files, not the number of entries. The real counts are 16,215 words and 15,181 bigrams. The figure was handed to the model in our input, so the error is ours and not the model's.

The prose is left untouched on purpose: a record that quietly changes is worth less than one that shows its correction. Any argument in this answer that rests on the larger figure is weaker than it reads at that size, and wherever a count of entries drives a cost estimate (hundreds of thousands of Java objects, candidate generation over 216k words), the work described is smaller than stated.

One argument here is affected the other way. The point that the lexicon contradicts both the Honesty Rule and the device budget still holds, and holds more strongly at the real size, because 16,215 words taking 189 to 341 ms to load is a worse ratio than the figure it was given. Its conclusion, do not load the corpus on the request path, stands.

---

# Gemini Pass — Ingobia Voice Algorithm

Second-opinion pass on the Ingobia voice algorithm, produced by Google Gemini.

- **Model:** `gemini-4-hydrogen` (Gemini 4 Hydrogen), thinking level High
- **Surface:** Google AI Studio, one prompt, one answer, no follow-up turns
- **Conversation:** https://aistudio.google.com/prompts/1GdwJBJnjAzUu7-UhdCKE75pnYoEYMxTM
- **Asked:** 2026-12-12, 1:07 PM EET
- **Answer finished:** 2026-12-12, 1:13 PM EET
- **Input:** the consolidated algorithm report (`ALGORITHM-REPORT-2026-12-12-983f5a29.md`), uploaded to the chat as a file attachment (7,908 tokens)
- **Brief given to Gemini:** Ahmed's own words, plus the report's own open questions. A complete standalone algorithm, concrete code improvements, and Gemini's explicit reasoning, aimed at why a simple command takes so long and why the decision loops and hesitates. Plus: the three Section 2A questions (how widening is triggered without paying the full cost, what the widening order should be, how the confidence floor stays fixed at 0.70 while the retrieved set grows), and a direct critique of the Section 2B text-engine design.

Everything below the line is Gemini's answer, verbatim. Nothing here is the Ingobia team's own work, and nothing here has been merged with our algorithm: this is Gemini's pass on its own, kept separate on purpose.

---

## 1. Replacement Algorithm, Stage by Stage

### Stage 0 — Capture & Early-Endpoint Lease

- **Enters:** Raw PCM audio stream (`16 kHz` mono), active TTS playback state, front package name.

- **Decided:** When to open a listening lease, when to pause for TTS, and when an utterance has finished.

- **Inputs & Thresholds:** `TextToSpeech.OnUtteranceProgressListener` (`onStart` pauses capture; `onDone + 80 ms` resumes capture); Vosk partial hypothesis stability (`lastPartialNorm` unchanged for `450 ms` and Stage 3 parser returns deterministic match `>= 0.95` and no trailing joiner `و / وبعدين / وكمان`), else standard `900 ms` silence endpointing.

- **State Carried:** `SessionLease(long sessionId, long startedAtMs, String frontPackage, boolean awaitingConfirm)`.

- **Stops & Spoken Output:**
  
  - Mic permission missing or audio hardware locked by phone call → `"الميكروفون مش فاضي دلوقتي، جرب تاني بعد المكالمة."`

- **Keep vs. Replace:** **Keep** the foreground mic service and monotonic `sessionId`. **Replace** the `12 × 300 ms` retry timers with hardware TTS utterance callbacks and early partial endpointing. **Cost:** ~2% extra CPU during speech to hash-check partial strings; mitigated against premature cutoffs by forbidding early finalization if the partial ends with a conjunction or missing slot.

### Stage 1 — Unified Spoken Gate

- **Enters:** `(rawTranscript, utteranceSessionId, SessionLease, recentTtsRing[2])`.

- **Decided:** Whether the transcript is a valid turn from the owner or noise/echo/stale.

- **Inputs & Thresholds:**
  
  1. `utteranceSessionId != lease.sessionId` or no active lease (`STALE` / `NO_SESSION`).
  
  2. TTS currently speaking or `< 80 ms` since `onDone` (`MUTED`).
  
  3. Non-space length `< 3` chars, unless `awaitingConfirm == true` and normalized text is a valid 2-char confirmation (`أه`, `لأ`, `تم`) (`THIN`).
  
  4. Exact match in Vosk silence-hallucination list (`GHOST`).
  
  5. Token-Jaccard similarity `>= 0.65` or exact substring match against the last 2 spoken TTS strings emitted within the last `6,000 ms` (`OWN_WORDS`).

- **State Carried:** `GatePass(String rawText, SessionLease lease)`.

- **Stops & Spoken Output:**
  
  - `STALE` / `NO_SESSION` / `MUTED` → Drop silently (do not speak over active TTS or an already-superseded session).
  
  - `THIN` → `"ما سمعتش كويس، قولّي تاني."`
  
  - `GHOST` → `"سمعت صوت بس ما فهمتش طلب، تحب تعمل إيه؟"`
  
  - `OWN_WORDS` (`< 1,500 ms` post-TTS) → Drop silently (speaker echo); (`>= 1,500 ms`) → `"تقصد حاجة غير اللي قلتها؟ قولّي تاني."`

- **Keep vs. Replace:** **Keep** the 6-check cheap-first order. **Replace** silent `THIN`/`GHOST` drops with spoken prompts and upgrade `OWN_WORDS` from exact match to normalized Jaccard `>= 0.65`. **Cost:** ~50 µs per utterance; eliminates the "dead app" silence loop.

### Stage 2 — Normalisation & Two-Tier Phonetic Repair

- **Enters:** `rawText`.

- **Decided:** Canonical Arabic form and minimal safe spelling repair on command/entity tokens only.

- **Inputs & Thresholds:** Strip diacritics and tatweel; fold `أ/إ/آ→ا`, `ة→ه`, `ى→ي`, `ؤ→و`, `ئ→ي`; collapse spaces. Locate any payload boundary (tokens following `بتقول / نصها / اكتب / قول لـ [name]`) so message bodies are **never mutated**.
  
  - **Tier 1 (Always, `< 0.5 ms`):** Check OOV non-body tokens against the **Hot Device Vocabulary** (`<= 2,000` words: command verbs, app aliases, contact name tokens, last 200 used tokens). Accept a repair **only** if phonetic-key match (`ث/س`, `ذ/ز`, `ق/ء`, `ض/ظ`) or Damerau-Levenshtein edit distance `<= 1` resolves to **one unique** hot token (or one 2-word split of hot tokens) and an anchor verb exists.
  
  - **Tier 2 (Lazy fallback, only if Stage 4 abstains):** Memory-mapped SymSpell-style delete-1 + phonetic index over `20,000` core Egyptian words + device words (`< 15 ms`), max 4 candidates/token, max 16 Viterbi bigram beams.

- **State Carried:** `TextFrame(String rawText, String normText, String repairedText, int bodyStartToken, List<RepairEdit> edits)`.

- **Stops:** None (non-destructive; passes `repairedText` downstream, keeps `rawText` for message payloads).

- **Keep vs. Replace:** **Keep** the exact normalization rules and raw-text preservation. **Replace** the 216k/311k [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above] eager dictionary load and 200-candidate sentence rescorer with Tier-1 hot-vocab repair + lazy Tier-2 `mmap` index. **Cost:** Rare MSA-only words outside the 20k Egyptian core are not auto-repaired—an advantage for an Egyptian dialect user, since MSA words are not forced onto dialect speech.

### Stage 3 — Verified Habit Memory

- **Enters:** `TextFrame`.

- **Decided:** Whether this exact normalized command has a verified execution template.

- **Inputs & Thresholds:** `O(1)` lookup in bounded LRU map (`512` entries) keyed by `repairedText`. Match succeeds **only if** `verifiedSuccessCount >= 1`, `consecutiveFailures == 0`, and cached `contactId`/`packageName` still exist in the local preloaded index. (Phone numbers are **never** cached).

- **State Carried:** Bypass flag to Stage 6 (`PlanDraft` populated with cached intent + resolved entity IDs).

- **Stops:** Miss falls through to Stage 4 (zero delay).

- **Keep vs. Replace:** **Keep** memory-before-model. **Replace** linear phrase scanning and unverified caching with an `O(1)` verified-only LRU that stores entity IDs rather than raw phone numbers. **Cost:** ~200 KB RAM and a listener on contact/package change broadcasts to mark stale IDs.

### Stage 4 — Compound Split, Parser-First, Ethics, & Calibrated Intent Model

- **Enters:** `TextFrame`, `lease.awaitingConfirm`.

- **Decided:** Intent(s), slot spans, ethics clearance, and whether to ask, act, or run Tier-2 repair once.

- **Inputs & Thresholds:**
  
  1. **Confirmation Shortcut:** If `awaitingConfirm == true` and text matches confirm (`أيوة/نعم/موافق/ابعت/اتصل`) or cancel (`لأ/الغي/بلاش/مش عايز`) → jump directly to Stage 6 confirm/cancel handler.
  
  2. **Ethics Layer (`124 µs`):** Runs on all inputs. Hit (`30/30` harmful patterns) → immediate stop.
  
  3. **Compound Splitter (`Split`):** Splits on standalone `و / وبعدين / وكمان` only outside `bodyStartToken` and only when left half parses to `(verb, slot)` and right half starts with an allowed step verb (`CALL`, `OPEN`, `STATUS`, `SEND`, `SEARCH`). Max 2 steps (or 5 if explicitly chained).
  
  4. **Hand-Written Grammar Parser:** Runs first per step. Deterministic match + slot span → `intentConfidence = 0.95` (skips `IntentModel`).
  
  5. **Calibrated `IntentModel`:** Runs only if parser returns `UNKNOWN` or `< 0.70`. Computes temperature-scaled softmax `p = softmax(logits / T)`.
    
    - External/irreversible intents (`CALL`, `DIAL`, `WA_MESSAGE`, `WA_STATUS`, `SEARCH_IN`): require `p_top1 >= 0.70` **and** `(p_top1 - p_top2) >= 0.15`.
    
    - Read-only/local intents (`OPEN_APP`, `LAST_CALL`, `MISSED_CALLS`, `CALC`, `ALARM`, `TIMER`, `REMINDER`, `NOTE`): require `p_top1 >= 0.45` **and** `(p_top1 - p_top2) >= 0.15`.
    
    - If below threshold and Tier-2 repair has **not** run yet → trigger **one** Stage 2 Tier-2 repair pass and re-run Stage 4 **once**.

- **State Carried:** `List<IntentHypothesis(intent, confidence, rawSlotSpan, bodyText, evidenceIds)>`.

- **Stops & Spoken Output:**
  
  - Ethics violation → `"ما أقدرش أعمل الطلب ده."`
  
  - Unsplittable compound (`>1` action verbs outside body, split failed) → `"الجملة دي فيها أكتر من طلب ومش قادر أفصلهم، قولّي طلب واحد الأول."`
  
  - After single Tier-2 retry, `0.40 <= p_top1 < threshold` (or `gap < 0.15`) → `"قصدك [أفضل قراءة مفهومة]؟ قول أيوة أو لأ."`
  
  - After single Tier-2 retry, `p_top1 < 0.40` → `"ما فهمتش قصدك، تحب تتصل بحد ولا تبعت رسالة ولا تفتح برنامج؟"`

- **Keep vs. Replace:** **Keep** parser-first, local ethics layer, and `0.70`/`0.40+` safety thresholds. **Replace** the conflicting `0.45`/`0.55` thresholds, the noisy `2%` margin, and the **Cloud Path (`B`)** completely. **Cost:** Sentences outside local grammar/model coverage now get a fast, honest local guided prompt instead of a 4-second network roundtrip.

### Stage 5 — Intent-First Sliced Slot Resolution (with Bounded Widening)

- **Enters:** `List<IntentHypothesis>`.

- **Decided:** Exact local target (`ContactEntry`, dialable phone number, `AppEntry`, `RouteEntry`).

- **Inputs & Thresholds:** Each intent touches **only** its slice (see Section 4 for the exact widening rings):
  
  - `CALL` / `DIAL`: Preloaded `ContactIndex` (in-memory sorted array/trie). Strip `ل/ب/ك` only if Ring 0 yields 0 matches.
  
  - `OPEN_APP`: Preloaded `AppIndex` (aliases + installed labels).
  
  - `WA_MESSAGE`: `ContactIndex` (filtered `hasWhatsApp`) + `RouteStore(com.whatsapp, SEND)`.
  
  - `WA_STATUS`: `RouteStore(com.whatsapp, STATUS)` + non-empty `bodyText`.
  
  - `SEARCH_IN`: `AppIndex` + `RouteStore(targetPkg, SEARCH)` + non-empty query.
  
  - Pairwise candidate verifier `conf(slot, cand) = sigmoid(w·features)` must reach `>= 0.70` with `(c1 - c2) >= 0.15` (max 2 widening rings).

- **State Carried:** `ResolvedPlan(planId, stepList, canonicalDisplayText, canonicalHash, evidenceIds)`.

- **Stops & Spoken Output:**
  
  - Missing contact name → `"عايز تتصل بمين؟"` / `"عايز تبعت لمين؟"`
  
  - `0` contact matches → `"ما لقتش حد بالاسم ده في الأسماء، قولّي الاسم تاني."`
  
  - `>= 2` contacts tie or gap `< 0.15` → `"عندك أكتر من واحد بالاسم ده: [الاسم ١] و[الاسم ٢]، تقصد مين؟"`
  
  - Contact has multiple numbers → `"الاسم ده ليه أكتر من رقم، تحب الرقم الأول ولا التاني؟"`
  
  - No dialable number → `"الاسم ده مالوش رقم ينفع يتصل بيه."`
  
  - `0` app matches → `"ما لقتش برنامج بالاسم ده على التليفون."`
  
  - `>= 2` app matches → `"قصدك برنامج [أ] ولا [ب]؟"`
  
  - Empty message / status body → `"عايز تبعت إيه في الرسالة؟"` / `"عايز تكتب إيه في الحالة؟"`

- **Keep vs. Replace:** **Keep** tie-refusal, conditional preposition stripping, and strict local-only resolution. **Replace** per-n-gram `ContentResolver` queries and full-app scans with preloaded in-memory slices. **Cost:** ~150–300 KB RAM for preloaded indices; eliminates seconds of Binder/SQLite IPC.

### Stage 6 — Safety Predicates & Spoken Consequence Confirmation

- **Enters:** `ResolvedPlan`, `ExecutionMutex` state.

- **Decided:** All 7 safety predicates pass; whether to execute immediately (`OPEN_APP` only) or freeze and confirm.

- **Inputs & Thresholds:** Boolean check of Section 4 predicates (`licensed`, `evidencePresent`, `conf >= 0.70` external / `>= 0.40` local read-only, `consequenceNamed`, `destructiveNamed`, `ethicsClean`, `steps <= 8`). Single-use `PendingSlot` created with `canonicalHash` and `120 s` expiry.

- **State Carried:** `PendingSlot(id, canonicalHash, createdAtMs, consumed=false)`.

- **Stops & Spoken Output:**
  
  - Bare `OPEN_APP` (`steps == 1`, `conf >= 0.70`) → Speaks `"بفتح [اسم البرنامج]."` and advances straight to Stage 7.
  
  - `CALL` → Opens confirmation screen, speaks `"هتصل بـ [الاسم]، موافق؟ دوس موافق أو قول أيوة."`
  
  - `WA_MESSAGE` → Speaks `"هبعت رسالة واتساب لـ [الاسم] بتقول: [النص]. موافق؟"`
  
  - `WA_STATUS` → Speaks `"هنشر حالة واتساب بتقول: [النص]. موافق؟"`
  
  - Wait behavior: **No short auto-cancel countdown.** Speaks one calm reminder at `12 s` (`"لسه مستني تأكيدك، موافق ولا ألغي؟"`). User cancels → `"تمام، لغيت الطلب."` Expiry at `120 s` → `"فات وقت طويل، ألغيت الطلب عشان أمانك."`
  
  - Pre-execution revalidation on Confirm tap/voice: verifies `consumed.compareAndSet(false, true)`, `now - createdAtMs <= 120_000`, byte-for-byte `hash == renderedHash`, and target package/number still valid. Failure → `"البيانات اتغيرت، ألغيت التنفيذ عشان أمانك."`

- **Keep vs. Replace:** **Keep** all 7 predicates, single-use token, and byte-for-byte immutability. **Replace** silent `15s/20s/45s` countdown clocks with immediate spoken consequence + dual tap/voice confirmation. **Cost:** Adds ~1.5s of clear speech before tap, which replaces seconds of anxious silent waiting.

### Stage 7 — Mutual-Exclusion, Event-Driven Execution

- **Enters:** Confirmed `PendingSlot` + `ExecutionMutex`.

- **Decided:** Step-by-step execution gated by live UI state transitions.

- **Inputs & Thresholds:** Acquire `ExecutionMutex`. Register `AccessibilityEvent` `WindowWaiter(expectedPkg, targetPredicate)` with a `3,500 ms` liveness watchdog (never a blind `postDelayed` sleep). For `WA_MESSAGE`, keep `identity(root)` check **twice** (before typing and before clicking Send). Disable autonomous `Walk` exploration in production; only `CONFIRMED` routes or hardcoded `SEND`/`STATUS` handlers run.

- **State Carried:** `ActiveExecution(planId, stepIndex, startMs, stepEvidence)`.

- **Stops & Spoken Output:**
  
  - Mutex already held → `"أنا لسه بنفذ طلب تاني، استنى ثانية."`
  
  - Accessibility service disabled → `"خدمة المساعدة مقفولة، لازم تتفتح الأول عشان أقدر أبعت."`
  
  - Wrong app in front / interrupted → `"الشاشة اتغيرت عن البرنامج المطلوب، وقفت عشان ما أبعتش غلط."`
  
  - Target/Send control missing → `"ما لقتش زرار الإرسال على الشاشة، وقفت هنا."`
  
  - Unstable screen (`> 1` re-read signature mismatch) → `"الشاشة مش بتستقر، وقفت هنا عشان ما أغلطش."`
  
  - `20 s` whole-request liveness ceiling → `"البرنامج ما استجابش، وقفت التنفيذ."`

- **Keep vs. Replace:** **Keep** `identity(root)` double-check, package checks, and explicit failure stops. **Replace** `postDelayed` chains, `700 ms` / `800 ms` fixed settles, and blind `Walk` button clicking with `AccessibilityEvent` callbacks. **Cost:** Requires registering `TYPE_WINDOW_STATE_CHANGED | TYPE_WINDOW_CONTENT_CHANGED` in the accessibility config (already standard on API 28).

### Stage 8 — Postcondition Verification & Grounded Learning

- **Enters:** `ActiveExecution` post-action UI state.

- **Decided:** Whether the external action demonstrably succeeded, failed, or is unknown, and whether to learn.

- **Inputs & Thresholds:**
  
  - `OPEN_APP`: `frontPackage == targetPkg` within `2,500 ms` → `"فتحت [البرنامج]."`
  
  - `CALL`: `ACTION_CALL` intent accepted without `SecurityException` (telecom takes focus; no post-speech needed).
  
  - `WA_MESSAGE`: Send clicked AND within `2,500 ms` input box is empty (`text == ""`) AND chat message list shows trailing outgoing bubble matching `bodyText` → `"تم، بعت الرسالة لـ [الاسم]."` Otherwise → `"مش متأكد الرسالة اتبعتت ولا لأ، ومش هبعتها تاني من غير ما تطلب."`
  
  - `WA_STATUS`: Post clicked AND within `2,500 ms` composer window closes AND Status tab shows `"My status"` / `"حالتي"` updated → `"تم، الحالة اتنشرت."` Otherwise → `"مش متأكد الحالة اتنشرت ولا لأ، تقدر تبص عليها."`

- **Learning Rule:** Only `VERIFIED_SUCCESS` increments `Brain` habit LRU, `RouteGate` confidence (`+0.25`, keyed by real `sessionLease.sessionId`), and `HotVocabIndex`. `CONFIRM_SHOWN` and `USER_CANCELLED` write **zero** success records. `VERIFIED_FAILURE` deducts `-0.40`; `UNKNOWN` logs the event with zero positive learning.

- **Keep vs. Replace:** **Keep** confidence math (`+0.25` / `-0.40` / `PROPOSED→OBSERVED→CONFIRMED`). **Replace** confirmation-open learning (`S4`) and hardcoded `newSession` flags (`S3`) with true postcondition verification and real session IDs. **Cost:** Adds up to 1 event-driven verification read (`~50–250 ms` after send) before declaring success.

---

## 2. Concrete Code Improvements (Ordered by Implementation Phase)

Implement in **four phases** so safety and responsiveness land before index/model tuning:

### Phase 1 — Stop State Corruption, Races, and Silent Loops

1. **`WhatsAppStatusService`**: Remove all 8 `postDelayed` waits (`lines 482..621`). Convert to an event-driven FSM `StatusFsm` triggered by `onAccessibilityEvent`, plus a single `3,500 ms` watchdog `Runnable`. Move `learnSuccess()` out of confirmation launch into `StatusState.VERIFY_POSTED` (requiring composer gone + status row updated).

2. **`Pending`**: Replace any multi-entry or unguarded queue with `AtomicReference<PendingSlot>` holding `record PendingSlot(String id, byte[] hash, long createdAtMs, Plan plan, AtomicBoolean consumed)`. Revalidation uses `consumed.compareAndSet(false, true)`.

3. **`PlanRun`**: Add `private final AtomicReference<ActiveRun> mutex = new AtomicReference<>()` so concurrent `CALL`/`SEND`/`STATUS` invocations fail fast rather than interleaving UI state. Replace fixed `700 ms` sleeps with `WindowWaiter.await(pkg, predicate, 3500)`.

4. **`Gate`**: Change return type from `boolean` to sealed `GateOutcome { Pass, DropSilent, RefuseSpoken(RefuseCode, String arMsg) }`. Maintain `ArrayDeque<SpokenTurn>(2)` (TTL `6,000 ms`) for normalized Jaccard `>= 0.65` `OWN_WORDS` filtering. Speak the refusal on `THIN`, `GHOST`, and late `OWN_WORDS`.

5. **`RouteGate`**: Fix `S3` by changing signature `observeSuccess(RouteKey, String sessionId)` to pass `lease.sessionId` into a `Set<String> distinctSessions` (promoting `OBSERVED → CONFIRMED` only when `distinctSessions.size() >= 3`).

### Phase 2 — Remove Waiting in Audio, Confirmation, and UI Traversal

1. **`ListeningService`**: Delete all 12 `scheduleRetry(300)` sites. Bind `UtteranceProgressListener` (`onStart` → pause frame feed; `onDone` → `mainHandler.postDelayed(resumeFeed, 80)`). Add partial-stability tracking (`String lastPartial`, `long stableSinceMs`) in `onPartialResult`: if stable `>= 450 ms`, parser hits `>= 0.95`, and no trailing conjunction, call `recognizer.finalResult()` immediately.

2. **`ConfirmPlan`**: Replace silent `15s`/`20s`/`45s` countdowns with immediate TTS consequence prompt + active `ListeningService` confirm mode (`awaitingConfirm = true`). Schedule one calm reminder at `12,000 ms` and hard safety expiry at `120,000 ms`.

3. **`Walk`**: Disable autonomous exploration in production (`BuildConfig.ALLOW_EXPLORER = false`). Remove `800 ms` fixed settles and the 2-retry button-mashing loop; if an unmapped screen is reached, stop after 1 re-read and offer the two real choices or abort cleanly.

### Phase 3 — Eliminate Eager Gathering & Heavy Dictionary Stalls

1. **`Brain`**: Replace linear phrase-list scan with `LruCache<String, VerifiedHabit>(512)` keyed by normalized string, storing `(IntentType, long contactId, String pkg, int verifiedCount)`—no phone numbers. Add `HotVocabIndex` (`HashSet<String>` + `Map<String, List<String>> phoneticBuckets` for `<= 2,000` hot tokens). Remove the cloud fallback branch completely.

2. **`Recipient`**: Build `ContactIndex` asynchronously at startup and on `ContactsContract` `ContentObserver` changes (`ContactEntry[] sorted` + phonetic-key `HashMap<String, int[]>`). Replace per-n-gram `ContentResolver` IPC with binary/hash lookup in `ContactIndex`; query `Phone.CONTENT_URI` by `contactId` **only** after a single contact wins.

3. **`Dest`**: Cache `(pkg, goal) -> NodeMatcher` in `HashMap<RouteKey, NodeMatcher>` and check exact `viewIdResourceName` before falling back to description/label `80`-score matching.

4. **`Split`**: Execute `Split.splitCommand(normText, parser)` before `IntentModel`, guarding `bodyStartToken` so `"و"` inside message bodies is never split.

### Phase 4 — Unify Calibration and Shrink Text Repair

1. **`IntentModel`**: Reconcile `0.45` and `0.55` into a single `ModelConfig` using offline-fit Platt temperature `T` (`softmax(logits / T)`). Enforce `p1 >= 0.70` (external) / `0.45` (local read-only) **and** `p1 - p2 >= 0.15` (deleting the `0.02` margin). Wire Tier-1 `HotVocabIndex` edit-1/phonetic lookup prior to scoring, and lazy `mmap` Tier-2 SymSpell index (`<= 20,000` words) only on abstention.

2. **`SafetyGate`**: Keep all 7 predicates unchanged; formalize into `SafetyVerdict evaluate(Plan, ScreenSnapshot, EthicsVerdict)` returning a typed failure enum mapped 1-to-1 to the exact Egyptian Arabic refusal sentence.

```
// Illustrative WindowWaiter (replaces fixed postDelayed / 700ms settles)
boolean awaitNode(String expectedPkg, Predicate<AccessibilityNodeInfo> ready, long watchdogMs) {
    CompletableFuture<Boolean> gate = new CompletableFuture<>();
    AccessibilityListener listener = (root) -> {
        if (root != null && expectedPkg.equals(root.getPackageName()) && ready.test(root)) gate.complete(true);
    };
    registerOnce(listener);
    try {
        AccessibilityNodeInfo now = service.getRootInActiveWindow();
        if (now != null && expectedPkg.equals(now.getPackageName()) && ready.test(now)) return true;
        return gate.get(watchdogMs, TimeUnit.MILLISECONDS);
    } catch (TimeoutException e) { return false; } finally { unregister(listener); }
}
```

---

## 3. Reasoning & Explicit Hardware/ASR Assumptions

### Why This Removes Waiting

- **Cuts 3–5 seconds per WhatsApp/UI flow:** Replacing blind `postDelayed` chains (`800+500+... ms`) and `700 ms` route settles with `AccessibilityEvent` predicates advances each step the moment WhatsApp finishes rendering (typically `80–250 ms`), while keeping a `3.5 s` watchdog only for genuine hangs.

- **Cuts `300–1,000+ ms` per turn at the mic:** Eliminating `12 × 300 ms` polling retries and finalizing deterministic commands `450 ms` after partial stability avoids Vosk's full trailing-silence wait.

- **Cuts `1–2+ seconds` of cold-path stalls and GC pressure:** Replacing the lazy `189 ms` desktop (= `1+ s` on Helio P22) 216k/311k [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above] Java `HashMap` load and per-n-gram `ContactsContract` SQLite IPC with a preloaded `< 300 KB` `ContactIndex` and `< 2,000`-word `HotVocabIndex` keeps normal commands under `< 2 ms` end-to-end decision time.

- **Eliminates 4-second network cliffs:** Removing the live cloud fallback removes the worst latency tail completely.

### Why This Stops Looping & Hesitation

- **Fixes the "dead app" loop:** Speaking `Gate` refusals tells the user immediately whether the mic heard nothing (`THIN`) or noise (`GHOST`), instead of leaving him repeating louder into silence.

- **Stops classifier coin-flipping:** Replacing the uncalibrated `0.45/0.55` mismatch and `2%` margin with temperature-scaled probabilities and a `15%` margin prevents trivial acoustic perturbations from oscillating between act, ask, and fail.

- **Stops corrupt self-reinforcement:** Fixing `S4` (learning on confirmation-open) and `S3` (`newSession` bug) stops broken routes from being promoted to `CONFIRMED` and repeated blindly.

- **Replaces anxious countdown silence with agency:** Speaking the consequence immediately and waiting calmly with one gentle `12 s` nudge removes the panic of watching a timer tick down while trying to understand what the phone is about to do.

### Explicit Unmeasured Assumptions (Must Be Verified on the Oppo A1k)

1. **Vosk partial cadence on Helio P22:** Assumes the 30.7 MB Arabic model emits `onPartialResult` roughly every `150–300 ms` without starving audio capture on Cortex-A53 cores. If partial emission lags `> 500 ms`, raise stability window from `450 ms` to `600 ms` or disable early endpointing.

2. **Android 9 `AccessibilityNodeInfo` latency:** Assumes WhatsApp chat/status trees serialize in `20–150 ms` on ColorOS V6.0.1. Large WhatsApp chat histories could push `getRootInActiveWindow()` slower; `Dest` must avoid recursive full-tree text dumps when an exact `viewId` match exists.

3. **OEM TTS `onDone` accuracy:** Assumes ColorOS's installed Arabic TTS fires `onDone` promptly after audio finishes draining the speaker buffer (the `80 ms` tail covers minor audio HAL buffering; may need `120–150 ms` on Helio P22).

4. **Contact list size:** Assumes `<= 3,000` contacts (`< 450 KB` RAM). If larger, cap phonetic buckets to first/last/nickname tokens.

---

## 4. Direct Answers to the Three Section 2A Questions

### Q1: How is widening triggered without paying the full cost?

- **What is measured:** Two values already produced by the narrow slice at zero extra cost:
  
  1. **Match cardinality `|M_0| == 0`** (hard slot miss in the intent's primary in-memory index).
  
  2. **Calibrated decision score `p_top1 < 0.70` (or `p_top1 - p_top2 < 0.15`)** from the `36 µs` classifier / `sigmoid` slot verifier.

- **Why it stays inside budget:** We never probe unretrieved indices or run a secondary "completeness detector" to decide whether to widen. Because Ring 0 runs exclusively against preloaded in-memory hash/prefix structures (`< 0.5 ms`), a miss costs under half a millisecond before Ring 1 runs.

### Q2: What should the widening order be, and why?

1. **Ring 0 (Narrow Primary Slice):** Exact normalized match in the intent-required store (`ContactIndex` for `CALL`/`SEND`; `AppIndex` for `OPEN`; `RouteStore` for `STATUS`/`SEARCH`).

2. **Ring 1 — Learned Phrases (`Brain` verified habits) + Tier-1 Phonetic/Edit-1 Contact & App Aliases:** Tiny in-memory tables (`<= 512` habits, `< 2,000` hot words, `< 1 ms`, zero IPC). Catches recurring personal phrasing and Vosk 1-letter/phonetic distortions immediately.

3. **Ring 2 — Expanded Contact Candidates & App Aliases (1/2/3-word sliding window + cross-store check if intent itself was uncertain):** Still 100% in-memory over preloaded arrays (`< 2 ms`, zero SQLite/Binder IPC). Handles multi-word names (`دكتور أحمد علي`) and mixed app+person phrases.

4. **Ring 3 — Route Store (`OBSERVED`/`STALE` routes or sibling goals for the front package):** Local indexed DB/JSON read (`1–3 ms`), safer and cheaper than scraping live UI.

5. **Ring 4 — Live Screen Tree (`AccessibilityNodeInfo`):** Strictly last. Binder IPC + tree traversal (`20–150 ms` on Helio P22) is the slowest local read and injects noisy screen text; reserved for execution or explicitly screen-anchored commands.

### Q3: How does the confidence floor stay fixed at 0.70 while the retrieved set grows?

- **Root cause:** If you softmax-normalize scores across the retrieved slice, adding candidates inflates the denominator and shrinks every candidate's score—making `0.70` harder to reach in Ring 2 than in Ring 0 (while a 1-item slice in Ring 0 can falsely normalize to `1.00`).

- **Exact fix:** **Never normalize slot confidence over the retrieved set.**
  
  1. **Intent score:** Softmax denominator is permanently fixed across all 16 intents (`softmax(logits / T)`).
  
  2. **Slot/entity score:** Score each candidate `(query, candidate_i)` with an **independent pairwise calibrated logistic scorer** (fixed weights against a global null background, not slice-relative):
    `conf(q, c) = sigmoid(w1·exact + w2·phoneticSim + w3·(-editDist/len) + w4·log1p(uses) + b)`
    Because `conf(q, c)` depends only on `(q, c)` and fixed constants `(w, b)`, `0.70` keeps the exact same calibrated probability meaning at Ring 0, Ring 1, and Ring 2.
  
  3. **Ambiguity handling:** Keep `max_c conf(q, c) >= 0.70` fixed, and detect ties with the **separate pairwise margin** `conf(q, c1) - conf(q, c2) >= 0.15`. Widening that finds a genuine second match leaves `c1 >= 0.70` intact while failing the margin check, cleanly triggering `"تقصد X ولا Y؟"`.

---

## 5. Critique of Section 2B (The Text Engine)

Parts of Section 2B's design are **right**, and parts are **wrong for this phone and architecture**:

- **What is right:** Sharing one repair contract between voice and typed text; Egyptian phonetic folds (`ث/س`, `ذ/ز`, `ق/ء`, `ه/ة`, `ء/ا/ى`); the honesty rule prohibiting invented recipients/verbs; and reporting exact failing sentences across the `194`, `185`, and `80` benchmark sets.

- **What is wrong:**
  
  1. **The 216,097-word / 311,795-bigram [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above] lexicon contradicts both the Honesty Rule and the device budget.** Under the honesty rule, non-device dictionary words cannot legally introduce new actions or names anyway; meanwhile, loading 216k/311k [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above] Java objects costs `189 ms` on desktop (`1–2+ s` and `40–100 MB` RAM on Helio P22) and pulls colloquial Egyptian words toward irrelevant MSA spellings.
  
  2. **200 full-sentence classifier runs per utterance will miss `< 20 ms` on Helio P22.** `36 µs` on x86 JIT does not hold on an ARM Cortex-A53 under ART allocation pressure, and running 2B before the parser slows down the ~80% of clean commands the parser already handles in `< 0.2 ms`.
  
  3. **Edit-distance-2 on 3–4 letter Arabic roots explodes false candidates**, and sharing `0.70` between spelling confidence and irreversible action risk penalizes legitimate OOV slang inside WhatsApp message bodies.

- **Concrete Redesign of 2B:**
  
  - **Move 2B out of the fast path:** Run **Tier 1** (phonetic fold + edit-distance `<= 1` against the `<= 2,000`-word Hot Device + Command vocabulary, `< 0.5 ms`) before the parser, strictly excluding tokens after `bodyStartToken`. Run **Tier 2** only when Stage 4 fails to reach `0.70`.
  
  - **Candidate generator (Tier 2):** Replace runtime edit-1/2 generation over 216k words [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above] with a **memory-mapped (`mmap`) SymSpell-style delete-1 + phonetic-key binary index** built offline over **only `20,000` frequent Egyptian colloquial + device words** + top `50,000` quantized (`uint8`) bigrams (`< 3 MB` on disk, `< 5 ms` load, zero Java heap pressure). Cap at **4 candidates per OOV token** (1 for known tokens) and **16 sentence beams** via 1-pass Viterbi bigram decoding (never 200).
  
  - **Context scorer (Tier 2):** Viterbi combines quantized bigram log-prob + phonetic/edit penalty + device-vocab/front-app prior; pass only the **top 3 beams** to `IntentModel`.
  
  - **Benchmarking against the plain dictionary corrector:** Measure on the **actual Oppo A1k** (not desktop JVM): (a) cold load time & `Debug.getPss()` peak RAM, (b) p50/p95 repair latency (target `< 15 ms` on Tier 2, `< 1 ms` on Tier 1), (c) **No-harm rate** (must corrupt `< 0.5%` of already-correct commands), (d) accuracy on **real 30.7 MB Vosk transcripts of Egyptian voice audio** alongside the `194`, `185`, and `80` text sets, listing every regression explicitly.

---

## 6. Section 9 Questions (Speed & Hesitation) and Section 8 Priority

### Section 9 Questions Bearing on Speed & Hesitation

- **Q1 (Parser vs. Classifier split):** Keep parser-first; do **not** demote it to features. Deterministic grammar clears ~80% of commands in `< 0.2 ms`, enables `450 ms` early Vosk endpointing, and protects message-body spans from repair corruption.

- **Q2 (Gate's 6 refusals vs. calibrated score):** Keep the 6 explicit ordered checks. Merging `MUTED`/`OWN_WORDS`/`THIN`/`GHOST` into one score destroys the ability to speak specific recovery prompts and wastes normalizer/model cycles on speaker echo.

- **Q3 (2% margin vs. calibrated probability):** Replace the `2%` margin with temperature-scaled probabilities (`softmax(logits / T)`) requiring `>= 0.70` (external) / `>= 0.45` (read-only) **and** a `>= 0.15` top1–top2 gap. A 2% gap on 16 imbalanced classes is noise and causes hesitation flips.

- **Q4 (Route expectation):** Require a **2-part local predicate**: (1) target node `viewId`/role pre-condition (`expectedPkg` + clickable control) before tapping, and (2) observable **app-state postcondition** (composer closed / empty input + sent bubble) before learning. Screen-wide layout signatures are slow to compute and brittle across WhatsApp updates.

- **Q5 (Smallest change to remove the cloud path):** Delete the remote call branch immediately (`~10` lines) and route local `p_top1 < 0.40` directly to a two-choice guided Egyptian prompt (`"تحب تتصل بحد ولا تبعت رسالة ولا تفتح برنامج؟"`). Faster than a `4 s` timeout and safer offline.

- **Q6 (Confirmation lifetime: expiry vs. revalidation):** Use **both**: a single-use `PendingSlot` with a `120 s` expiry (eliminating stale taps hours later) plus byte-for-byte hash and target revalidation at the exact instant Confirm is pressed.

- **Q7 (Keep the Explorer `Walk`?):** **Disable `Walk` in production.** An autonomous explorer tapping unknown controls with `800 ms` settles + `8 s` step budgets directly causes slowness, loops, and terror for a blind/non-reading user. Replace it with pre-verified static routes for the 4 flows (running `Walk` only as a developer tool on a test phone to export `CONFIRMED` routes).

- **Q8 (Cheapest instrumentation for the 4 checkpoint timings in 1 day):** Add a `< 50`-line `TraceLog` writing 4 `SystemClock.elapsedRealtime()` timestamps per command to `logcat -s IngobiaTrace` (`t0` = Vosk final result, `t1` = confirmation shown, `t2` = confirm tap/voice, `t3` = postcondition verified). Run 20 live voice commands on the Oppo A1k via `adb` and summarize p50/p95 in Python.

### Section 8 Defects — Which to Fix First and Why

1. **Fix FIRST — Defect #3 (`S4`: Status path logs success when confirmation opens):** This is the single most dangerous defect because it **poisons `Brain` and `RouteGate` with false successes**, causing the app to confidently repeat broken paths on future commands while an elderly user who cannot check his screen believes his status was posted.

2. **Fix SECOND — Defect #1 (Live cloud path):** Violates the hard offline rule and causes `4 s+` network hang cliffs whenever local confidence dips.

3. **Fix THIRD — Defect #6 (Silent gate refusals):** Directly removes the "dead app" hesitation loop with 15 lines of spoken prompts.

4. **Fix FOURTH — Defect #5 (`S15`: No send mutex):** Prevents interleaved Accessibility state crashes (`الشاشة بتتغير`).

5. **Fix FIFTH — Defects #8 & #7 (Run and measure the 4 checkpoints on the Oppo A1k):** Replace desktop placeholders with real Helio P22 numbers before any micro-optimization.

6. **Fix SIXTH — Defect #2 (`0.45` vs. `0.55` threshold mismatch)** and **Defect #4 (`S3`: Route `newSession` flag)**.

---

## خلاصة لصاحب التليفون

البرنامج الجديد هيسمعك ويفهم طلباتك المعروفة على طول من غير ما يضيع وقت في تدوير زيادة أو انتظار ملوش لازمة على الإنترنت. بدل ما يفضل واقف ساكت لما ما يسمعش كويس أو لما الشاشة تحمّل، هيرد عليك فوراً بجملة واضحة ويستنى إشارتك، وهيتحرك جوا الواتساب أول ما الشاشة تفتح فعلاً بدل ما يعد ثواني على الفاضي. ومش هيقولك "تم" أو يحفظ أي خطوة في ذاكرته غير بعد ما يتأكد بنفسه إن الرسالة أو الحالة اتبعتت بجد، ولا هيدوس على زراير غريبة من نفسه. وبرضه تأكيدك هيفضل موجود قبل أي اتصال أو رسالة أو حالة، بهدوء ومن غير ساعة توترك، عشان كل خطوة تبقى أسرع وأأمن.
