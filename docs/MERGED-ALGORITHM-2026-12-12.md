# Merged algorithm: Ingobia AI offline voice agent

Date: 12 December 2026
Model that produced the merge: ChatGPT (session https://chatgpt.com/c/6b1d2cf6-6fec-83e9-a7e9-6474fd680076)
Step: 6 of the owner's process - after the standalone report, our own build, the ChatGPT pass and the Gemini pass, all three were given to ChatGPT together and it produced this one merged version.

## What went in

1. Our standalone report (`ALGORITHM-REPORT-2026-12-12.md`), condensed but complete: pipeline A0-A9, cloud path, routes, explorer, learning, per-command context and the progressive widening, the text engine, safety predicates, knowledge base, failure handling, timing with its caveat, known defects.
2. ChatGPT's own earlier pass (`CHATGPT-ALGORITHM-2026-12-12.md`), verbatim: the 12-stage algorithm, then the widening and text-engine answer.
3. Gemini's pass (`GEMINI-ALGORITHM-PASS-2026-12-12-b5438ad1.md`), condensed.
4. The 17 numbered constraints from the builder's code review, given as facts that override anything the three inputs assert: one acting floor of 0.70 (Understanding.java:38), ask band 0.25 (:47), repeat-answer floor 0.40 (:58), no second lower floor for read-only actions, no 2 percent margin, Pick.MIN 52 / CERTAIN 92 / GAP 15; items 11-16 accepted from both inputs; defect 17, double classification; plus the general device-control layer from commit 2bced9d.

## Limits of this document

- No code was changed in this pass. The builder implements.
- Every threshold quoted here comes from the code facts above. Where an input asserted a different number, the code fact won and the change is recorded in Part 2.
- No latency figure in this document was measured on the owner's phone. The measured numbers remain the build-machine ones (360 sentences, warm JVM, x86) and the caveat travels with them.
- Claims of expected effect in Part 3 are engineering expectations, not measurements.
- Explorer's production status is left as an owner decision, not decided here.

---

Ingobia AI — Unified Offline Voice-Agent Algorithm

Consolidated engineering specification · 12 December 2026 · Android 9 / Oppo A1k · Build 5.41 baseline

Governing design

The merged architecture is a bounded, intent-directed, confidence-driven, evidence-first execution pipeline.

Its governing sequence is:

Plain text
CAPTURE
  → INPUT VALIDATION
  → NORMALIZATION
  → LIGHTWEIGHT TEXT REPAIR
  → PARSER
  → CONDITIONAL CLASSIFICATION
  → INTENT-DIRECTED RETRIEVAL
  → PROGRESSIVE WIDENING
  → ENTITY RESOLUTION
  → EVIDENCE VALIDATION
  → IMMUTABLE PLAN
  → EXPLICIT CONFIRMATION
  → PRE-EXECUTION REVALIDATION
  → SERIALIZED EXECUTION
  → POSTCONDITION VERIFICATION
  → GROUNDED LEARNING

The design does not replace working subsystems merely to make the architecture look cleaner. It preserves existing mechanisms, corrects verified defects, and changes when expensive work is performed.

Non-negotiable operating rules

Rule

Implementation

Acting confidence

0.70, unchanged

Model ask band

Starts at 0.25

Model's own repeat-answer floor

0.40

Reversible actions

No separate lower confidence floor

Model score

Remains score, never renamed probability

Model initialization

Existing process cache retained

Top-two tracking

Existing implementation retained

Per-class calibration

Existing implementation retained

Contact ambiguity

All three existing refusals retained

Irreversible action

Explicit confirmation and single-use token

Retrieval

Narrow slice first, one ring per widening

Execution

Maximum 8 shared steps

Runtime network

None

Accessibility

Bounded accessibility-tree reads only

Learning

Verified postconditions only

Important interpretation of the confidence values:

0.70 is the floor for an action decision.

0.25 marks the beginning of the model's ask band.

0.40 is the minimum acceptable score for the model's own repeat request.

These values describe different decisions. None introduces a second authorization threshold.

A normalized model score is not a statistical probability.

PART 1 — THE MERGED ALGORITHM
Stage 0 — Capture, session identity and early endpointing

Purpose: Produce one complete utterance without waiting unnecessarily for the recognizer's full silence timeout.

Input

Microphone audio.

Active foreground listening service.

Vosk Arabic model.

Current capture state.

Procedure

Allocate one immutable session ID at the beginning of capture.

Record startedAtElapsed.

Associate every recognition callback and subsequent operation with that ID.

Process partial recognition results for endpoint detection.

Do not treat partial recognition as authorization to execute.

Introduce an onPartialResults handler.

Endpointing policy:

Condition

Decision

Stable partial transcript for 450 ms and complete supported parser match

Finalize early

No qualifying stable partial

Wait for 900 ms of silence

Capture cancelled

Stop

Session superseded

Reject callback

The early endpoint is a latency optimization, not an alternative confidence gate. A recognized command still passes every subsequent stage.

The 450 ms and 900 ms values are proposed starting parameters requiring measurement on the Oppo.

State carried

Java
SessionContext {
    long sessionId;
    long startedAtElapsed;
    long utteranceSequence;
    CaptureState state;
    String partialTranscript;
    String finalTranscript;
}

The session ID must never be recreated by an observation call.

Stops

No active session.

Cancelled session.

Stale callback.

Recognition timeout without a usable utterance.

Expected cost

Removes part of the fixed silence-wait latency for complete commands.

Adds partial-result handling and a small amount of state.

No additional model initialization.

No additional classification during endpoint detection.

Stage 1 — Input integrity and refusal gate

Purpose: Prevent invalid or self-generated speech from entering interpretation.

Retain all six existing refusal conditions in their existing order.

Order

Condition

Result

1

NO_SESSION

Reject

2

STALE

Reject

3

MUTED

Reject

4

THIN

Reject

5

GHOST

Reject

6

OWN_WORDS

Reject

The first failing predicate determines the result.

Do not collapse these into a single confidence score.

Return a structured result:

Java
GateResult {
    GateDecision decision;
    RefusalReason reason;
    long sessionId;
}

Use three possible outcomes:

PASS

DROP_SILENT

REFUSE_SPOKEN

A recognizer artifact or assistant-generated echo may be dropped without initiating another listening cycle. A genuine user-facing failure receives one short Egyptian Arabic explanation.

Examples:

«مش سامع طلب واضح.»

«استنى، أنا لسه بتكلم.»

«معلش، قول طلبك تاني.»

A refusal terminates the current interpretation attempt. It must not silently start an automatic recognition-correction-recognition loop.

State carried

Session ID.

Gate decision.

Refusal reason.

Original transcript.

Stops

Any failed predicate.

Expected cost

Minimal additional computation.

Removes repeated processing of rejected transcripts.

Eliminates silent failures that look like indefinite thinking.

Stage 2 — Normalization and bounded first-tier text repair

Purpose: Produce a canonical transcript while preserving the original spoken content.

Input

Original transcript.

Recognizer output.

Device vocabulary.

Egyptian Arabic normalization rules.

Create one canonical representation:

Java
UtteranceFeatures {
    String originalText;
    String canonicalText;
    List<Token> tokens;
    List<String> numbers;
    List<Integer> joinerPositions;
    List<NameSpan> candidateNameSpans;
    List<RepairCandidate> repairs;
}
2.1 Normalization

Apply:

Diacritic removal.

Tatweel removal.

Controlled Alef, Ya, Ta-Marbuta, Waw and Hamza folding.

Whitespace normalization.

Tokenization.

Number extraction.

Preservation of meaningful negation and action words.

Preservation of Latin application names and English tokens.

Keep both original and canonical text.

2.2 Tier 1: Hot vocabulary

Use a small, preloaded vocabulary, initially approximately 2,000 words, containing:

Application labels.

Known contacts and aliases.

Common Egyptian commands.

Common command verbs.

Frequently used device phrases.

Candidate generation uses:

Phonetic folding.

Edit distance one.

Exact aliases.

Known device-word mappings.

This tier operates before the parser.

Do not apply edit distance two to three- or four-letter Arabic tokens.

Important correction: The existing Corrector maps token to token. It cannot insert or remove a token or create an intent. Its actual risk is interpreting a stranger's name as an ordinary word.

Preserve that limitation and strengthen the name-protection policy.

2.3 Name protection

DeviceWords remains useful but is not sufficient for arbitrary strangers' names.

Apply this rule:

If a token occupies a plausible person-name span and has competing lexical and name interpretations, do not silently replace it with a common word.

Send it to the contact-resolution stage as an unresolved name candidate.

Do not silently alter:

Recipient.

Negation.

Number.

Date.

Time.

Action.

Destination.

2.4 Tier 2: Expanded lexical retrieval

Use only when Tier 1 and deterministic parsing cannot establish a defensible interpretation.

The expanded structure contains:

Appro
ximately 20,000 frequent Egyptian Arabic words.

A bounded delete-1 candidate index.

Approximately 50,000 frequent, quantized bigram pairs.

At most four candidates per out-of-vocabulary token.

At most sixteen sentence-level candidate beams.

At most three leading canonical alternatives retained for ambiguity analysis.

The candidate index is built offline and stored in a prebuilt file.

At runtime:

Map the required index region.

Retrieve candidates from the hot or expanded tier.

Validate candidate words against the full lexicon.

Use quantized bigram evidence to rank plausible sequences.

Discard unsupported alternatives.

Never perform unrestricted edit-distance searches.

The full lexicon remains available as a validity check. It is not loaded or scored in full on every command.

The index must be memory-mapped rather than rebuilt at process startup.

The previously measured 189 ms desktop initialization over the 16,215-word and 15,181-bigram lexicon is not a suitable request-path operation on this device.

Correction, 12 December 2026: this sentence first read 216,097 words and 311,795 bigrams. Those were the byte sizes of the two lexicon files, not their contents; the real counts are 16,215 words and 15,181 bigrams. The wrong figure came from our own documents and travelled into both outside passes, whose files now carry a note saying so. The argument here is stronger at the real size, not weaker: 16,215 words taking 189 to 341 ms to load is a worse ratio than the larger figure suggested.

2.5 Correction decision

A correction can be accepted automatically only when:

It preserves the command's meaning.

It does not change a critical token.

It does not create a competing action.

Its lexical and contextual evidence supports the replacement.

Otherwise, retain the original token and ask about the uncertain portion.

State carried

Original transcript.

Canonical transcript.

Repair provenance.

Critical-token flags.

Candidate alternatives.

Tier loaded.

Correction status.

Stops

No defensible interpretation.

Critical-token ambiguity.

Competing action meanings.

Exhausted repair budget.

Expected cost

Removes the first-use full-dictionary loading stall from the request path.

Reduces short-token candidate explosions.

Adds a small hot vocabulary and a prebuilt expanded index.

Uses additional storage for the memory-mapped index.

Reduces false name-to-common-word substitutions.

Stage 3 — Parser, conditional classifier and intent decision

Purpose: Determine what the user wants before gathering unrelated data.

The deterministic parser remains the first decision mechanism.

Supported intents include:

Plain text
CALL
DIAL
OPEN_APP
WA_STATUS
WA_MESSAGE
SEARCH_IN
LAST_CALL
MISSED_CALLS
CALCULATOR
NOTES
ALARM
TIMER
REMINDER
UNKNOWN
3.1 Deterministic parser

Input:

Canonical transcript.

Token spans.

Numbers.

Name candidates.

Compound-command boundaries.

The parser extracts:

Intent.

Required slots.

Action verb.

Target type.

Message or status content.

Any unresolved fields.

If the parser returns a complete, unambiguous supported command, proceed without running the classifier.

3.2 Conditional classifier

Run the existing 630,961-byte classifier only when:

The parser returns UNKNOWN.

The parser identifies multiple plausible intents.

A supported command is incomplete.

A dialect or mixed-language expression requires model interpretation.

The existing per-class calibration and top-two tracking remain unchanged.

Fix the double-classification defect first: the current pipeline calls IntentModel.classify and the trained model's guess on the same sentence, then decides using the trained answer.

The merged pipeline has one authoritative classification decision per utterance. The parser result is reused; it is not independently reclassified by a second model path.

For expanded lexical alternatives, use bounded candidate evaluation. Do not launch hundreds of complete sentence-classifier runs. Where the implementation cannot evaluate alternatives without additional full classification passes, preserve the leading interpretation and ask about unresolved meaning instead.

3.3 Score interpretation

The model field remains:

Java
double score;

It is a normalized weighted score, not a probability.

Retain:

Existing top-two tracking.

Existing per-class calibration.

Existing model initialization cache.

Do not introduce another calibration mechanism merely to repeat existing functionality.

3.4 Decision thresholds

Condition

Decision

Action score at least 0.70

Eligible for further validation

Score below 0.70

Not authorized to act

Ask band beginning at 0.25

Clarification path

Model repeat-answer score below 0.40

Do not use that answer

A score of 0.70 does not independently authorize an action. Required slots, evidence, target identity and confirmation remain mandatory.

Do not introduce a separate reversible-action floor.

Stops

No valid parser or classifier interpretation.

Ambiguous intent.

Score below the acting floor.

Unsupported intent.

State carried

Java
IntentDecision {
    Intent intent;
    double score;
    Intent runnerUp;
    DecisionSource source;
    boolean requiresClarification;
    List<Slot> slots;
}

Expected cost

Removes one redundant classifier decision.

Keeps the existing microsecond-scale classifier and cached initialization.

Prevents unnecessary retrieval before intent is known.

Adds no large language model.

Stage 4 — Compound-command decomposition

Purpose: Separate supported compound commands without inventing new operations.

Split on a standalone و or a recognized strong joiner only when both resulting halves are independently valid commands.

Allowed step types:

CALL.

OPEN.

STATUS.

SEND.

SEARCH.

Procedure:

Identify candidate boundary.

Parse each side independently.

Verify both sides are supported.

Resolve dependencies between steps.

Preserve spoken order.

Reject the entire compound request if decomposition fails.

A compound request is not a license to partially execute an ambiguous sentence.

The shared execution budget applies to the complete compound request.

Stops

Unsupported component.

Ambiguous boundary.

Contradictory slots.

Budget exhaustion.

State carried

Ordered intent list.

Component slots.

Dependency graph.

Shared execution-step count.

Expected cost

Small deterministic parsing cost.

Prevents unnecessary model calls on recognizable compound requests.

Adds no background processing.

Stage 5 — Intent-directed retrieval and progressive widening

Purpose: Retrieve only the information required by the selected intent.

This is the central retrieval optimization.

Do not gather contacts, application labels, routes, screen trees and knowledge records for every command.

5.1 Initial narrow slice

Each intent defines a retrieval contract.

Intent

Initial retrieval slice

CALL

Contact candidates, number evidence, call permission

DIAL

Number evidence and dialer capability

OPEN_APP

Installed application index

WA_MESSAGE

Contact candidates, WhatsApp identity, chat evidence

WA_STATUS

WhatsApp package, status route, composer evidence

SEARCH_IN

Current package and search-control evidence

LAST_CALL

Relevant call-history data

MISSED_CALLS

Missed-call records

CALCULATOR

Numeric expression only

NOTES

Note operation and required content

ALARM / TIMER

Time expression and scheduling capability

REMINDER

Reminder content and time evidence

The retrieval contract identifies the minimum evidence necessary for the decision.

An empty result is a real result for that slice. It is not permission to search unrelated data.

5.2 Indexed retrieval structures

Use:

Plain text
ContactIndex:
    normalizedToken -> contactIds[]

AppIndex:
    normalizedAlias -> packageId

MemoryIndex:
    intentId + normalizedPhraseHash -> memoryEntry

RouteIndex:
    packageId + g
oalId + screenSignature -> routeEntry

RoleIndex:
    intentId -> allowedRoleIds[]

The contact index is an inverted index, not a global contact scan.

For multiword names:

Retrieve relevant token buckets.

Intersect candidate sets.

Verify normalized full-name identity.

Preserve all potentially competing candidates.

Do not claim uniqueness from an incomplete search.

The app index uses installed labels and aliases. An alias is a discovery aid, not proof of installation.

The route index includes the screen signature. A route from a different screen signature is not automatically executable.

5.3 Progressive widening

Widen only when the current slice fails to establish an acceptable decision.

The same 0.70 floor applies at every ring.

Retrieval widening sequence

Ring 0 — Exact intent slice

Exact intent, requested entity type, operation and required fields.

Ring 1 — Immediate semantic neighbors

Known aliases, dialect variants, equivalent labels and directly related controls.

Ring 2 — Contextual neighbors

Relevant foreground package, current screen state, recent interaction and related entities.

Ring 3 — Broader relevant index

Remaining candidates of the required entity type, filtered by intent and context.

Fixed acting floor: 0.70

A ring is accepted only if the actual proposed decision reaches the existing acting floor and all required evidence is present.

Algorithm:

Plain text
retrieve Ring 0

if decision.score >= 0.70
   and all required evidence exists:
       stop retrieval

otherwise:
    widen by exactly one ring
    increment widening counter
    increment shared execution-step counter
    evaluate again

repeat until:
    acceptable decision
    OR widening budget exhausted
    OR shared step budget exhausted

The exact sequence is cumulative: each new ring adds only its newly available evidence.

Do not calculate confidence by dividing the winner's score by the sum of currently retrieved candidates. That would make the score move merely because the candidate set changed.

Keep the existing score semantics and evaluate the same decision criteria at each ring.

5.4 Shared budget
Java
ExecutionBudget {
    int executionSteps;
    int wideningCount;
    int clarificationCount;

    static final int MAX_STEPS = 8;
    static final int MAX_WIDENING_RINGS = 3;
    static final int MAX_CLARIFICATIONS = 1;
}

The initial ring does not consume a widening step. Each subsequent ring consumes exactly one shared step.

Every widening counts against the same eight-step ceiling used by interpretation, navigation and execution preparation.

No subsystem receives its own independent budget.

Stops

Confidence reaches the existing acting floor and evidence is complete.

Three widening operations are exhausted.

Eight shared steps are exhausted.

Required evidence remains missing.

Ambiguity cannot be resolved safely.

State carried

Current ring.

Retrieved evidence IDs.

Candidate completeness.

Current score.

Widening count.

Shared step count.

Expected cost

Removes global contact and application scans from ordinary requests.

Avoids loading unrelated indexes.

Adds bounded retrieval work only when the narrow slice fails.

Makes the expensive full index unnecessary on the normal path.

Stage 6 — Memory and entity resolution

Purpose: Resolve exactly the entities and slots required by the intent.

Memory is consulted after intent determination, not as an unconditional shortcut before intelligence.

6.1 Memory

Use exact, intent-keyed retrieval:

Java
MemoryKey {
    int intentId;
    String normalizedPhraseHash;
}

Rules:

Retrieve only the selected intent's memory.

Replay slot templates, not previous external actions.

Revalidate target identity.

Revalidate application and route versions.

Never let memory bypass current evidence.

Never let memory authorize an irreversible operation.

A previously successful message is not permission to send the same message again.

6.2 Contact resolution

For a spoken name, try the existing one-, two- and three-word name spans.

Retain all existing refusal conditions:

Score below Pick.MIN = 52.

Score below Pick.CERTAIN = 92.

Within Pick.GAP = 15 of the runner-up.

Levenshtein-two near-name refusal in Contacts.closeName.

These are independent refusal conditions. A thin margin is only one reason to refuse.

Do not replace them with a 2% classifier margin.

For multiple contacts with the same name, ask the user to choose.

Do not choose the first candidate.

Do not interpret an incomplete index result as proof that only one contact exists.

For CALL:

Verify a usable number.

Verify sufficient number length and dialability.

Verify permission.

Resolve the exact recipient.

For WA_MESSAGE:

Resolve the person.

Resolve the WhatsApp account and chat identity.

Extract the message body separately.

Bind the body to the resolved recipient.

6.3 Application resolution

Resolve in this order:

Exact alias.

Exact installed label.

Unique partial match.

Bounded fuzzy candidate retrieval.

If multiple candidates remain, ask.

Do not open a similarly named application automatically.

Stops

Unresolved entity.

Conflicting identities.

Missing number.

Missing required slot.

Incomplete retrieval that cannot establish uniqueness.

State carried

Resolved entity ID.

Original spoken name.

Candidate list.

Match evidence.

Required slot values.

Resolution completeness.

Expected cost

Removes global contact iteration.

Replaces phrase-wide memory scanning with keyed lookup.

Adds only bounded candidate verification.

Stage 7 — Accessibility evidence and safety evaluation

Purpose: Establish that the target actually exists in the current application state and that the proposed operation is allowed.

Android 9 API 28 has no usable AccessibilityService.takeScreenshot path in this design.

The accessibility tree is the only free screen-capture mechanism.

7.1 Bounded accessibility read

Perform one bounded tree walk:

Java
TreeReadLimits {
    int maxNodes = 400;
    int maxDepth = 12;
}

Return:

Java
ScreenSnapshot {
    String packageName;
    String screenSignature;
    List<NodeEvidence> nodes;
    ReadCompleteness completeness;
    long observedAtElapsed;
}

If either ceiling is reached:

Plain text
completeness = INCOMPLETE

Critical rule: The absence of a node in an incomplete snapshot cannot be treated as proof that the node does not exist.

Use only the evidence required by the current intent and screen.

7.2 General device-control gate

Every gesture must pass these predicates in exactly this order:

Universal action gate

Money screen check: refuse everything, including Back.

Screen existence: an actual screen must exist.

Foreground package: must match the frozen plan.

Target identification: target must be identified, visible and enabled.

Read agreement: two accessibility reads must agree.

Irreversible-action confirmation: the user must have confirmed that exact action.

The gate is independent of classifier confidence.

A target cannot be pressed merely because the sentence was understood correctly.

7.3 Action classification

Operation

Default classification

General tap

Irreversible

Send/post press

Irreversible

Call

Irreversible

Scroll

Reversible

Back

Reversible, except money-screen refusal still applies

Set text

Subject to the plan and target-specific authorization

A general tap is irreversible by default because its destination could be a Send but
ton.

7.4 Safety predicates

Require all of the following:

The spoken command licenses the proposed action.

The required entity and slots are resolved.

Evidence is present and consistent.

The actual score meets 0.70 for acting.

The package matches.

The target is identified.

The ethics layer passes.

The step budget is available.

Irreversible operations have exact-action confirmation.

Do not confuse understanding confidence with evidence confidence.

For example, understanding «ابعت الرسالة لمحمد» does not prove that the currently displayed chat belongs to محمد.

Stops

Any failed predicate, incomplete evidence that matters to the decision, package mismatch or disagreement between reads.

State carried

Screen signature.

Package.

Node IDs and attributes.

Completeness.

Evidence timestamps.

Safety-gate results.

Expected cost

Adds a bounded tree walk and two agreeing reads where action is planned.

Removes unnecessary full-tree reads from unrelated requests.

Prevents actions based on missing evidence.

Keeps the safety boundary independent of retrieval speed.

Stage 8 — Immutable execution plan

Purpose: Freeze the exact operation before showing the confirmation screen.

Create:

Java
ExecutionPlan {
    String planId;
    long sessionId;

    Intent intent;
    ActionType action;

    String targetId;
    String targetDisplayName;
    String content;
    String consequence;

    double score;

    List<String> evidenceIds;

    String packageName;
    String screenSignature;
    String routeVersion;

    long createdAtElapsed;
    long expiresAtElapsed;
}

Serialize the plan once.

The confirmation interface and executor must use the same serialized plan representation.

The plan is invalid if:

Its session changes.

It expires.

Its target changes.

Its package changes.

Critical evidence becomes stale.

Its route becomes invalid.

Its consequence does not match the actual action.

No plan may be modified after the user has confirmed it.

Stops

Missing evidence ID.

Inconsistent plan serialization.

Unresolved target.

Invalid consequence.

Budget exhaustion.

State carried

One immutable plan and its exact hash.

Expected cost

Small serialization and hashing cost.

Prevents confirmation/execution disagreement.

Makes later audit and reproducibility possible.

Stage 9 — Human confirmation and one-shot authorization

Purpose: Obtain explicit authorization for the exact external action.

The confirmation must name the consequence, not merely the button.

Examples:

«هتتصل بمحمد أحمد. أأكد؟»

«هبعت الرسالة دي لمحمد أحمد على واتساب. أأكد؟»

«هنشر الحالة دي على واتساب. أأكد؟»

The user must press the confirmation control.

No countdown expiry is interpreted as consent.

Confirmation token
Java
ConfirmationToken {
    String planId;
    long sessionId;
    String planHash;
    long expiresAtElapsed;
    boolean consumed;
}

Preserve the existing 120-second expiry.

Rules:

Token belongs to exactly one plan.

Token belongs to exactly one session.

Token expires after 120 seconds.

Token can be consumed once.

Confirmation applies to the exact consequence displayed.

Confirmation cannot be transferred to another target or step.

Stops

User declines.

Token expires.

Session changes.

Plan hash changes.

Confirmation does not match the exact action.

Expected cost

No mandatory countdown delay.

Small token-management cost.

Preserves the human authorization boundary.

Stage 10 — Pre-execution revalidation and serialized device control

Purpose: Ensure that the confirmed plan still describes the real device state.

Use one execution coordinator and one mutex for external operations.

No two sends may interleave.

10.1 Revalidation

Immediately before execution:

Verify session ID.

Verify token expiry.

Verify token unused.

Verify plan hash.

Verify package.

Verify target identity.

Verify critical accessibility evidence.

Verify required permission.

Verify the two-read agreement.

Atomically consume the token.

The token is consumed before the irreversible action can be dispatched.

A failed revalidation aborts execution. It does not silently rebuild the plan under an old confirmation.

10.2 Execution state machine
Plain text
IDLE
  ↓
VALIDATING
  ↓
EXECUTING
  ↓
VERIFYING
  ↓
COMPLETE / FAILED / UNKNOWN

Use a single PlanRun mutex.

The pending-operation slot must be consumed atomically to prevent two callbacks from executing the same plan.

10.3 General Android control methods

Reading

Accessibility tree only.

Maximum 400 nodes.

Maximum depth 12.

Explicit incomplete status.

Clicking

Attempt performAction(ACTION_CLICK).

If unsuccessful and the target remains valid, use dispatchGesture as the general fallback.

Reapply the universal gate before every gesture.

Typing

Use ACTION_SET_TEXT.

True key-by-key typing requires a separate opt-in keyboard service and is not part of this implementation.

10.4 Event-driven execution

Replace unnecessary polling with onAccessibilityEvent.

For WhatsApp status:

Drive transitions from actual accessibility events.

Use one 3.5-second watchdog as a failure boundary, not a mandatory wait.

Re-read the relevant state when an expected event occurs.

Do not proceed simply because time elapsed.

For window changes:

Wait for the relevant accessibility event.

Do not repeatedly sleep and poll the entire tree.

For the existing message flow, retain the already-implemented Pace mechanism:

80 ms after a step actually moves.

The former 800 ms only after several observations produce no new information.

Do not reintroduce the eight removed fixed message-flow waits.

The status flow is the next target for the same event-driven approach.

10.5 Retry policy

Maximum eight shared execution steps.

One clarification per request.

One repair attempt per request.

One safe navigation retry where justified.

No irreversible-action retry.

No repeated step without new evidence.

Overall request ceiling: 20 seconds.

If a send may have occurred but cannot be verified, report UNKNOWN. Never send again automatically.

Stops

Mutex unavailable.

Token invalid.

Package mismatch.

Target disagreement.

Watchdog expires.

Step ceiling reached.

Request deadline reached.

Expected cost

Removes interleaved sends and race conditions.

Replaces unnecessary status sleeps with event-driven transitions.

Reduces screen polling.

Adds minimal synchronization overhead.

Preserves identity checks before sending.

Stage 11 — Postcondition verification and grounded learning

Purpose: Establish what actually happened, not merely what screen opened.

Every operation ends with one of three outcomes:

Outcome

Meaning

Learning

VERIFIED_SUCCESS

Intended postcondition observed

May learn

VERIFIED_FAILURE

Failure evidence observed

May update failure statistics

UNKNOWN

Insufficient evidence

Never learn success

11.1 Flow-specific postconditions

CALL

The intended call operation must be verified through available call-state evidence. Opening a dialer is not a successful call.

OPEN_APP

Verify the expected package is actually foregrounded.

WA_MESSAGE

Verify the relevant send postcondition. Pressing the Send control alone is not proof of delivery.

WA_STATUS

Opening the status composer or confirmation screen is not proof of publication.

The postcondition must establish that the status was actually posted.

If the available accessibility evidence cannot distinguish publication from a pending confirmat
ion, return UNKNOWN.

11.2 Learning

Only verified outcomes can teach:

Habits.

Model vocabulary.

Confirmed route observations.

Knowledge-base entries.

A model-generated suggestion without evidence remains a note, not executable knowledge.

Maintain provenance:

Java
LearningRecord {
    String planId;
    String outcome;
    List<String> evidenceIds;
    String sessionId;
    String packageVersion;
    String screenSignature;
}

The S3 rule is already implemented and must be held: route observation carries the real session token rather than claiming a new session for every success, so the three-success rule counts three genuinely separate successes (the corrected entry in Part 3 carries the code lines).

Fix S4: opening the status confirmation screen must never be recorded as a successful publication.

Stops

Missing postcondition.

Conflicting evidence.

Unknown result.

Session mismatch.

Evidence not attributable to the execution plan.

Expected cost

Small verification and record-writing cost.

Prevents false positive learning.

Improves route and habit reliability over repeated use.

Stage 12 — Offline enforcement and route/knowledge lifecycle

Purpose: Ensure the runtime architecture remains genuinely offline and that stored knowledge cannot become unsafe through application changes.

12.1 Remove cloud execution from the main pipeline

The live cloud fallback contradicts the offline requirement.

The production execution path must not:

Send utterances to a remote model.

Send application labels to a remote model.

Request remote route generation.

Use remote model output to supply executable actions.

Unknown commands receive a local clarification or refusal.

No network dependency is allowed at runtime.

12.2 Route knowledge

A route record is keyed by:

Plain text
package + goal + screen signature

Its state may be:

Plain text
PROPOSED
OBSERVED
CONFIRMED
STALE

Preserve the existing progression:

One clean observation: OBSERVED.

Three qualifying observations: CONFIRMED.

Only a route whose every required expectation has been met can advance.

Invalidate or downgrade a route when:

Application version changes.

Screen signature changes.

Two consecutive executions fail.

A non-confirmed route may be offered as a question, not silently executed.

12.3 Explorer policy

Keep Explorer as a separate controlled capability, not an unrestricted production fallback.

Recommended production default: use pre-verified static routes for the four supported flows.

Keep Explorer available as a developer/controlled observation tool.

This is a deployment option requiring the owner's approval, not an established code fact.

If retained in production, Explorer must pass the same universal action gate and confirmation rules. It cannot press editable, checkable, dismiss or otherwise disallowed nodes.

12.4 Knowledge records

Every actionable knowledge record must contain:

Key.

Payload.

Confidence/score provenance.

State.

Version.

Evidence IDs.

Counters.

Source session.

A record without evidence cannot become executable knowledge.

A build-time audit must reject any decision that acts without evidence IDs.

Expected cost

Removes remote fallback latency and network dependency.

Reduces route misuse after application updates.

Adds metadata and audit storage.

Keeps Explorer risk isolated.

PART 2 — DIFFERENCES FROM THE THREE INPUTS

These are the material differences, not stylistic changes.

Input

Merged decision

Reason

Input 1 — Original report

Replaces eager gathering with narrow intent-specific retrieval and one-ring-at-a-time widening; adds partial endpointing, tiered correction, event-driven device control and serialized execution.

The original gathers too much information before knowing what the request needs, and its timing and correctness defects require correction.

Input 2 — Earlier answer

Removes its incorrect 0.40 read-only authorization floor, probability terminology, proposed new calibration/top-two mechanisms, global full-lexicon candidate generation and unverified 200-candidate classification assumptions.

Those proposals contradict established code facts or introduce unnecessary work; the existing thresholds and mechanisms must be preserved.

Input 3 — Second model

Retains its useful hot/expanded text tiers, partial endpointing, event-driven execution, mutex and static-route recommendation, but rejects any interpretation that changes the 0.70 acting floor or treats candidate expansion as authorization.

Device responsiveness must improve without weakening authorization or allowing an incomplete retrieval result to masquerade as certainty.

Additional reconciliation decisions

1. Confidence and retrieval

The two external approaches agree that retrieval must widen only when the current slice fails. The merged algorithm makes this an explicit shared-budget operation: every widening consumes one of the eight steps.

2. Text correction

The merged algorithm keeps the second model's compact candidate-generation tiers, but incorporates the accepted memory-mapped index design. The full lexicon is a validity check, not a request-time candidate generator.

3. Classification

The existing model's initialization cache, top-two tracking and per-class calibration are preserved. The actual defect is duplicate classification, not the absence of another optimization.

4. Accessibility control

The general device-control layer is treated as a mandatory safety boundary rather than an optional route-specific feature. Every gesture passes the same ordered gate.

5. Explorer

Static production routes are the recommended default, but disabling Explorer is not presented as an already-approved requirement. Its deployment is an owner decision.

6. Offline operation

The cloud path is removed from production execution rather than merely restricted to certain command categories.

PART 3 — IMPLEMENTATION FIX ORDER

The order below prioritizes correctness and state integrity first, then latency and retrieval cost.

The effects are expected engineering effects, not claimed Oppo measurements unless explicitly identified as measured.

Priority

Fix

Implementation

Expected effect

1

Double classification

Remove the duplicate IntentModel.classify / trained-model guess decision path. One authoritative decision per utterance.

Removes redundant classification and conflicting decision ownership.

2

S4 — False status success

Move success recording from confirmation-screen opening to verified publication postcondition.

Prevents cancelled or unfinished posts from becoming learned successes.

3

S3 — Route observation claims a new session (already implemented; raised by our own audit)

Not work to do. Routes.observe computes `boolean fresh = RouteState.newSession(stored, SESSION)` at Routes.java:49, where SESSION is a per-process token built once at Routes.java:19 from the start time plus a random and written back with the row at :53 and :62. RouteState.newSession at RouteState.java:77 is the comparison, so three successes in one sitting carry the same token, fresh is false and the counter does not advance (Routes.java:51). The press half is in as well: RouteState.mayAct at :62 returns userConfirmed for both OBSERVED and CONFIRMED, needsConfirmation at :68 says the same, the three-sessions rule is in the header comment at :5-9, and CONFIRM_SESSIONS is 3 at :18. A pinning test is going in so a later refactor cannot reintroduce the gap.

A route cannot reach CONFIRMED without three genuinely separate successes.

Correction, 12 December 2026: this entry first read "S3 — Session corruption: Preserve the original session ID during observation; remove new-session creation from observation", which was ambiguous and pointed at a voice session, and that was wrong. S3 is the route-learning rule above, and read against the code on 12 December 2026 it is already implemented. It was raised by our own audit (docs/AUDIT-2026-12-12.md row S3; docs/ALGORITHM.md line 122, which is stale and being corrected), carried into the merge by ALGORITHM-REPORT-2026-12-12.md line 392, restated by ChatGPT at CHATGPT-ALGORITHM-2026-12-12.md line 703, and the mechanism came from GEMINI-ALGORITHM-PASS line 267. Separate fix, not S3: commit 9e87529 makes the voice session counter process-wide, because the counter was per engine and both the always-on service and the home screen could each call themselves session 1.

4

Execution mutex

Add PlanRun mutual exclusion and atomic pending-operation consumption.

Prevents interleaved WhatsApp sends and duplicate execution callbacks.

5

Cloud-path removal

Disable remote model fallback and remote route generation in production.

Enforces offline runtime and removes network dependency.

6

Input-gate behavior

Return structured refusal reasons and implement PASS, DROP_SILENT, REFUSE_SPOKEN.

Eliminates silent user-facing failure and unnecessary retry cycles.

7

Partial-result endpointing

Add onPartialResults, stable-partial detection and bounded early finalization.

Reduces unnecessary recognition waiting on complete commands.

8

Status event-driven flow

Replace eight status-flow fixed w
aits with accessibility-event transitions and one watchdog.

Removes mandatory sleeping between state transitions; actual savings depend on event arrival.

9

Window-event waiting

Replace polling sleeps with accessibility-event waiting.

Reduces repeated tree reads and idle waiting.

10

Intent-directed retrieval

Implement the per-intent retrieval contracts and indexed lookups.

Removes unrelated contact, app and route gathering.

11

Progressive widening

Add ring boundaries, cumulative evidence, shared eight-step counter and fixed acting floor.

Bounds expensive retrieval and prevents uncontrolled expansion.

12

Contact indexing

Build token-to-contact inverted indexes and query only relevant buckets.

Removes global contact iteration from ordinary lookups.

13

Tiered corrector

Add hot vocabulary, bounded edit-one generation, expanded frequent-word index, quantized bigrams and full-lexicon validity checking.

Removes full-dictionary request-path initialization and short-token edit-two explosions.

14

Memory indexing

Replace phrase-wide scans with intent-keyed exact lookup.

Makes memory retrieval proportional to relevant entries rather than all stored phrases.

15

Accessibility snapshot contract

Enforce 400-node and depth-12 ceilings, explicit INCOMPLETE, and two-read agreement.

Prevents unsafe conclusions from missing nodes and unbounded tree traversal.

16

Universal device-control gate

Implement the ordered money-screen, screen, package, target, agreement and confirmation checks.

Establishes one consistent safety boundary for all gestures.

17

Immutable plan and token

Freeze the serialized plan and implement the 120-second single-use token.

Prevents confirmation/execution mismatch and token reuse.

18

Action method discipline

Implement click-first, gesture fallback, ACTION_SET_TEXT, and separate opt-in keyboard-service scope.

Reduces unnecessary gesture complexity while retaining a general fallback.

19

Postcondition verification

Verify actual call, application, send and publication outcomes.

Prevents navigation success from being mistaken for operation success.

20

Route lifecycle

Enforce package, goal and signature keys; version invalidation and evidence-backed route promotion.

Prevents outdated routes from executing against changed interfaces.

21

Explorer production policy

Evaluate static routes against Explorer's broader behavior; retain Explorer as controlled tooling unless approved otherwise.

Reduces uncontrolled production interaction risk.

22

On-device measurement

Instrument the actual Oppo at the four execution checkpoints and the retrieval/text stages.

Replaces desktop estimates and unverified placeholders with actionable latency evidence.

3.1 Measurement requirements

The existing desktop timings must remain labelled as desktop measurements.

Do not describe them as Oppo performance.

Instrument these checkpoints:

Checkpoint

Start

End

Audio

Capture starts

Final transcript available

Understanding

Final transcript available

Intent and slots resolved

Retrieval

Retrieval begins

Required evidence ready

Execution

Confirmation accepted

Verified postcondition or terminal failure

Also record:

Partial endpointing time.

Corrector tier used.

Corrector candidate count.

Memory-mapped index access time.

Classifier invocation count.

Widening ring count.

Accessibility tree node count.

Accessibility read completeness.

Time between accessibility event and next action.

Confirmation display time.

User confirmation time.

Time spent waiting for actual UI changes.

Unknown outcome count.

Every measurement record must include:

Plain text
build_id
commit_id
session_id
device_id
stage
start_elapsed
end_elapsed
outcome
evidence_ids

Do not aggregate measurements from different builds as though they belong to the same implementation.

3.2 Acceptance tests for the highest-risk fixes

Fix

Required acceptance condition

Double classification

One utterance cannot produce two independent authoritative intent decisions.

S4

Opening the status confirmation screen produces no success-learning record.

S4

Cancelling a status produces no verified-success record.

S4

Only verified publication can produce VERIFIED_SUCCESS.

S3

Route observation carries the real session token, and a route counts once per distinct session.

Mutex

Two concurrent sends cannot enter execution simultaneously.

Offline

All production command paths complete without network access; unsupported commands terminate locally.

Progressive widening

Every widening increments the shared counter exactly once.

Confidence

No action executes below 0.70.

Text repair

A three- or four-character token never enters edit-distance-two candidate generation.

Contact resolution

All four existing name-refusal conditions remain effective.

Accessibility

An incomplete tree cannot establish target absence.

Money screen

Every gesture, including Back, is refused.

Confirmation

A token cannot execute a different plan or be consumed twice.

Send verification

An uncertain send becomes UNKNOWN, never an automatic retry.

PART 4 — THE DECISION THAT THE TWO OUTSIDE ANSWERS DID NOT MAKE INDEPENDENTLY

The decisive result of this merge is that understanding, retrieval, authorization and execution are four separate decisions, but they operate under one shared request state and one shared resource budget. A successful interpretation does not authorize an action; a successful retrieval does not prove identity; a confirmation does not remain valid after the underlying screen or target changes; and a successful navigation step does not prove that the intended operation occurred. The merge therefore connects progressive retrieval, the fixed 0.70 acting floor, the tiered Arabic text engine, immutable plans, one-shot confirmation tokens, the universal accessibility gate and verified postconditions into one enforceable execution contract. It also resolves the responsiveness-versus-safety tension: spend computation only when a narrower decision fails, spend time waiting only when an actual UI transition requires it, and never compensate for uncertainty by lowering a threshold or inventing evidence. The objective is not to make the agent act faster by guessing; it is to make it stop doing unnecessary work while remaining equally strict about what it is allowed to do.

---

## خلاصة بالعربي

الدمج طلع بحاجة واحدة ماحدش من الاتنين قالها لوحده: إن الفهم والبحث عن المعلومات والتصريح والتنفيذ أربع قرارات منفصلة، بس كلهم شغالين على نفس الحالة ونفس ميزانية الوقت. يعني ما ينفعش الجملة تتفهم صح يبقى مسموح التنفيذ، ولا الشاشة تلاقيها صح يبقى الهوية اتأكدت، ولا التأكيد يفضل صالح بعد ما الشاشة أو الهدف يتغير، ولا خطوة تنقّل نجحت يبقى العملية حصلت.

وكمان حل خلاف السرعة والأمان: اشتغل على أضيق حاجة الأول، ولو الثقة نزلت تحت 0.70 وسّع حلقة واحدة وقرر تاني، ولو لسه تحت العتبة اسأله، وما تنزّلش العتبة أبداً وما تخترعش دليل. الوقت اللي هيتوفر جاي من إننا نبطّل شغل مش محتاجينه، مش من إننا نتسرع ونخمّن.

الترتيب: نظّف الأخطاء الأول (التصنيف المكرر، S4 اللي بيسجل نجاح وهمي لما شاشة التأكيد تفتح، وS3 اللي طلع أصلاً متعمول: الجلسة الواحدة ما تتحسبش تلات جلسات) وبعدين تحسينات السرعة. والأرقام اللي في الملف كلها من الكود، ومفيش أي رقم سرعة متقاس على الموبايل بتاعك. ومفيش أي تغيير في التطبيق في الپاس ده، البيلدر هو اللي ينفّذ.
