---

**Editor's note, added 12 December 2026. This note is ours; it is not part of the model's answer, and the answer below it is left exactly as it was written.**

The lexicon figures in this answer (216,097 words and 311,795 bigrams, sometimes written 216k / 311k) are wrong. They are the byte sizes of the two lexicon files, not the number of entries. The real counts are 16,215 words and 15,181 bigrams. The figure was handed to the model in our input, so the error is ours and not the model's.

The prose is left untouched on purpose: a record that quietly changes is worth less than one that shows its correction. Any argument in this answer that rests on the larger figure is weaker than it reads at that size, and wherever a count of entries drives a cost estimate (hundreds of thousands of Java objects, candidate generation over 216k words), the work described is smaller than stated.

---

# ChatGPT: the complete algorithm, verbatim

12 December 2026. Model: the current ChatGPT on the free tier. Everything below the line is its output, unedited, kept
in its own file and never merged into our documents without a separate decision.

Two sessions. Part 1 is the answer to the full brief with the standalone algorithm report as input
(https://chatgpt.com/c/6b1d1815-a3a0-83e8-9e43-e2ba0ec745bf). Part 2 is the answer to the two follow-up questions the owner added at 12:57 and 12:58, progressive widening and
the text engine (https://chatgpt.com/c/6b1d29ba-fa3c-83ea-b1f6-6cb6aeab3351).

The brief for part 1: "Give me (1) a complete algorithm of your own, stage by stage, with decisions, thresholds, stops,
state and where it differs from ours and why; (2) code-level improvements with the cost each saves or the failure it
prevents; (3) your reasoning, and what you would measure to know you were wrong; (4) the retrieval question answered
directly: which retrieval shape suits a voice command on a weak phone, what the index is built from, and how the
confidence floor stays intact without gathering everything."

---

## Part 1 — the complete algorithm


1. COMPLETE ALGORITHM — Proposed Architecture

Recommendation: replace the eager-resolution pipeline with a bounded, intent-directed, evidence-first pipeline.

The central design change is:

Understand the request first. Retrieve only the evidence needed for that request. Resolve ambiguity explicitly. Freeze the resulting plan. Revalidate its critical evidence immediately before execution.

Do not make every sentence pass through every subsystem. Do not let a faster classifier compensate for expensive retrieval. Do not lower confidence thresholds to improve responsiveness.

The proposed architecture has 12 stages.

1.1 Pipeline overview

A0 — Capture and session identity

One utterance → one immutable session ID

A1 — Input integrity gate

Reject invalid, stale, muted and self-generated input

A2 — Normalisation and lightweight extraction

Canonical text, tokens, numbers, candidate slots

A3 — Intent routing

Deterministic grammar → classifier if necessary → abstention

A4 — Intent-specific retrieval

Retrieve only the required indexed evidence

A5 — Entity and slot resolution

Resolve contact, app, destination or content

A6 — Evidence and ambiguity evaluation

Confidence, consistency, missing evidence and safety

A7 — Immutable execution plan

Freeze exact target, action, consequence and evidence IDs

A8 — Human confirmation

One explicit confirmation naming the consequence

A9 — Pre-execution revalidation

Token, session, target identity and evidence freshness

A10 — Bounded execution

One serialized operation, explicit step budget, no blind retries

A11 — Postcondition verification and learning

Verified success, verified failure or unknown outcome
1.2 Stage-by-stage specification
A0 — Capture and session identity

Decision: Is this audio input associated with a currently active capture session?

Produce:

Plain text
SessionContext {
    sessionId: Long
    startedAtElapsed: Long
    state: CAPTURING | COMPLETE | CANCELLED
    utteranceSequence: Long
}

Rules:

Allocate the ID once when capture starts.

Never allocate another ID during observation, recognition callbacks or screen reads.

Every asynchronous callback carries the original session ID.

A callback from an old session cannot modify the current session.

A completed session is immutable.

Stop: Missing session, cancelled capture, or stale callback.

Difference: Session identity becomes a system-wide invariant, not an attribute reconstructed by individual services.

A1 — Input integrity gate

Retain all six existing refusal reasons. Do not replace them with one undifferentiated confidence score.

Apply them in this order:

Check

	

Decision




Session

	

Valid active session?




Stale

	

Session ID matches?




Muted

	

Assistant speech or grace period?




Thin

	

At least 3 non-space characters?




Ghost

	

Known hallucination exact match?




Own words

	

Contains assistant-generated speech?

The first failing predicate determines the reason.

Important improvement: Refusals must be audible, short and specific.

Examples:

«مش سامع طلب واضح.»

«استنى، أنا لسه بتكلم.»

«الكلام ده قديم، قول طلبك تاني.»

A refusal must not silently trigger another recognition attempt.

Stop: Any failed predicate.

A2 — Normalisation and lightweight extraction

Generate one immutable UtteranceFeatures object.

Plain text
UtteranceFeatures {
    originalText
    canonicalText
    tokens[]
    tokenHashes[]
    numbers[]
    joinerPositions[]
    candidateNameSpans[]
    hasEnglishTokens
}

Keep the original text because normalization must never destroy the user's actual spoken meaning.

Perform:

Diacritic and tatweel removal.

Controlled character folding.

Whitespace normalization.

Tokenization.

Numeric extraction.

Name-span detection.

Compound-command boundary detection.

Do not run dictionary-wide spelling correction here.

Threshold: No additional fuzzy repair unless an intent candidate has already been identified.

A3 — Intent routing

This is where I would change the current design most significantly.

Use three distinct mechanisms:

First: deterministic grammar.

If the grammar identifies an unambiguous supported intent and its required slots are syntactically present, accept the grammar result.

Second: sparse classifier.

Run the 630,961-byte model when:

Grammar returns UNKNOWN.

Grammar finds multiple plausible intents.

A known grammar pattern is incomplete.

The utterance contains supported colloquial or mixed-language patterns that the grammar cannot resolve.

Third: abstention.

The classifier may return:

Plain text
IntentDecision {
    intent
    probability
    runnerUp
    margin
    source
    requiresClarification
}

Use a calibrated per-class probability, not an uncalibrated raw weighted sum.

Initial operating thresholds:

Intent category

	

Initial acceptance floor




Read-only intent

	

0.70




External action

	

0.70




Compound plan

	

0.70 per component




Unknown or unsupported

	

Abstain

These are starting deployment thresholds, not evidence that the existing model is calibrated.

Margin: Do not retain the arbitrary 2% margin as the sole ambiguity criterion. Start with a class-specific calibrated probability floor and validate whether an additional margin improves rejection of ambiguous utterances.

A probability floor alone does not guarantee the winner is distinguishable from the runner-up.

For example:

Plain text
CALL       0.74
OPEN_APP   0.73

This should not become an accepted call merely because 0.74 exceeds 0.70.

Initial policy: require both the class floor and a validated minimum separation. The separation must be measured on held-out ambiguous examples.

Stop: No candidate passes both conditions.

A4 — Intent-specific retrieval

This stage replaces eager global gathering.

Build immutable local indexes at installation, startup or controlled data refresh.

Each intent gets an explicit retrieval contract:

Intent

	

Required retrieval




CALL

	

Contact candidates, dialability evidence, call permission state




OPEN_APP

	

Installed application index




WA_MESSAGE

	

Contact candidates, WhatsApp identity and chat evidence




WA_STATUS

	

WhatsApp package and status-route evidence




SEARCH

	

Current application and search-control evidence




CALCULATOR

	

Numeric expression only




CLOCK / ALARM

	

Time expression and required scheduling evidence




NOTES

	

Note content and operation type




REMINDER

	

Reminder content and time evidence

An important distinction:

Retrieval returns evidence, not permission to act.

A contact match does not mean a call is authorized. A known WhatsApp route does not mean a message can be sent.

An empty retrieval result remains empty. It must not silently widen to unrelated indexes.

A5 — Entity and slot resolution

Resolve only slots required by the selected intent.

For example, OPEN_APP must not retrieve contacts or WhatsApp routes.

For CALL:

Extract the spoken name span.

Query the contact prefix index.

Rank candidates using exact normalized name, alias and token-prefix matches.

Return at most three candidates for disambiguation.

Verify the selected candidate's number.

Check permission and dialability.

For OPEN_APP:

Query exact alias.

Query canonical application label.

Query a unique partial match.

Query the bounded fuzzy index.

Ask if more than one candidate remains.

Do not automatically select the first fuzzy result.

For WA_MESSAGE:

Resolve the person.

Resolve the WhatsApp account/chat identity.

Extract the message body separately.

Bind the body to the exact resolved recipient.

Verify chat identity again before the irreversible press.

Stop: Missing, contradictory or ambiguous required slots.

A6 — Evidence and ambiguity evaluation

Use a single decision evaluator over explicit predicates.

Plain text
DecisionEvidence {
    intentEvidence
    slotEvidence[]
    targetEvidence
    packageEvidence
    routeEvidence
    confidence
    evidenceTimestamp
    evidenc
eIds[]
}

Retain the existing floors:

Irreversible: 0.70.

Read-only: 0.40.

Do not confuse classifier confidence with evidence confidence. A classifier can be highly certain that the user wants to send a message while the recipient remains ambiguous.

Require both:

Sufficient intent confidence.

Sufficient evidence for every required slot and target.

The existing ethics layer remains a hard independent gate.

Stop: Any failed predicate. No fallback to the highest-ranked unsafe candidate.

A7 — Immutable execution plan

Create an immutable plan.

Plain text
ExecutionPlan {
    planId
    sessionId
    intent
    action
    target
    content
    consequence
    confidence
    evidenceIds[]
    packageName
    routeVersion
    createdAtElapsed
    expiresAtElapsed
}

Serialize the plan once.

The confirmation screen and executor must use the same serialized plan representation.

A plan is invalid if:

The session changes.

The plan expires.

The target identity changes.

Its required evidence becomes invalid.

The application version changes in a way that invalidates its route.

Stop: Plan cannot be frozen consistently.

A8 — Human confirmation

Show the exact consequence.

Examples:

«هتتصل بمحمد أحمد. أأكد؟»

«هبعت الرسالة دي لمحمد أحمد على واتساب. أأكد؟»

«هنشر الحالة دي على واتساب. أأكد؟»

No countdown should be presented as if it were a required thinking delay.

The user can confirm immediately.

A confirmation must be a real user action, not a timer expiration or recognition of unrelated speech.

Stop: No explicit confirmation before expiry.

A9 — Pre-execution revalidation

Use both an expiring confirmation token and immediate evidence revalidation.

Plain text
ConfirmationToken {
    planId
    sessionId
    planHash
    expiresAtElapsed
    consumed
}

Initial expiry: 120 seconds, preserving the current limit.

Before execution:

Verify token is valid.

Verify token is unused.

Verify plan hash matches.

Verify target and package identity.

Verify critical screen evidence.

Verify required permission.

Atomically consume token.

The confirmation token must be single-use.

A10 — Bounded execution

One execution coordinator serializes external operations.

Plain text
IDLE
  -> VALIDATING
  -> EXECUTING
  -> VERIFYING
  -> COMPLETE | FAILED | UNKNOWN

No second send may enter while the first send is active.

Keep the existing limits:

Maximum 8 steps.

Maximum 1 clarification.

Maximum 1 navigation retry where safe.

No blind retry of irreversible actions.

20-second total request ceiling.

Replace fixed sleeps with bounded condition-based waiting where the existing Android accessibility/event mechanisms support it.

A11 — Postcondition verification and learning

Use three outcomes:

Outcome

	

Meaning

	

Learning




VERIFIED_SUCCESS

	

Actual intended postcondition observed

	

May learn




VERIFIED_FAILURE

	

Failure evidence observed

	

May update failure statistics




UNKNOWN

	

Insufficient evidence

	

Never learn success

For WhatsApp status, opening the composer is not successful posting.

For WhatsApp message, pressing send is not sufficient proof of delivery.

Learning must be based on verified outcomes, not on navigation success.

2. CODE-LEVEL IMPROVEMENTS

The objective is to remove unnecessary work, not to weaken checks.

2.1 A0 — Session management

Current defects: Observation creates a new session (S3). Asynchronous callbacks can potentially operate on the wrong request.

Changes:

Introduce one immutable SessionContext.

Pass its ID explicitly to recognition, accessibility observation, routing and execution.

Maintain a single current-session reference.

Reject callbacks whose session ID differs.

Make completion and cancellation terminal states.

Do not let observation create sessions.

Suggested implementation:

Java
final class SessionContext {
    final long id;
    final long startedAtElapsed;
    final long utteranceSequence;

    SessionContext(
        long id,
        long startedAtElapsed,
        long utteranceSequence
    ) {
        this.id = id;
        this.startedAtElapsed = startedAtElapsed;
        this.utteranceSequence = utteranceSequence;
    }
}

Prevents Cross-session contamination and incorrect learning.

2.2 A1 — Gate

Replace scattered refusal conditions with an ordered gate returning structured results.

Java
enum RefusalReason {
    NO_SESSION,
    STALE,
    MUTED,
    THIN,
    GHOST,
    OWN_WORDS
}

final class GateResult {
    final boolean accepted;
    final RefusalReason reason;
}

Changes:

Compile the hallucination list into a hash set.

Normalize assistant-generated phrases once, not on every request.

Use a bounded recent speech-history buffer.

Return the first refusal reason.

Speak the refusal once, then terminate the request.

Savings: Avoid repeated string comparisons, redundant normalization and repeated recognition after a refusal.

Failure prevented: Infinite-looking listen/refuse/retry cycles.

2.3 A2 — Normalisation

Create a single canonicalization function used by:

Parser.

Classifier.

Contact lookup.

Application aliases.

Memory.

Ghost detection.

Do not normalize independently in every subsystem.

Use:

Plain text
CanonicalUtterance {
    original
    normalized
    tokens
    tokenCount
    numbers
    spans
}

Use integer token IDs or hashes after vocabulary lookup.

Do not run the 216,097-word [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above] corrector at application startup.

More importantly, delete the lazy full dictionary initialization from the request path.

If fuzzy correction is necessary:

Retrieve candidates using known tokens and intent anchors.

Generate corrections from that bounded vocabulary.

Permit one correction.

Recalculate the intent score.

Reject if the correction creates competing interpretations.

Savings: Eliminates a potentially very expensive first-use operation on the wrong thread.

2.4 A3 — Classifier

Keep the 630 KB sparse linear model. I would not replace it with a larger neural model.

However, change the inference contract.

Current:

Plain text
all sentence tokens
    -> weighted scores
    -> winner
    -> threshold and margin

Proposed:

Plain text
canonical tokens
    -> sparse feature IDs
    -> class score array
    -> calibration
    -> top two candidates
    -> threshold and ambiguity check
    -> decision

Code-level changes:

Precompute feature-to-class weights in a compact representation.

Store the vocabulary as a compact hash/index structure.

Avoid allocating temporary strings for every feature.

Precompute IDF values.

Precompute class calibration parameters.

Calculate only the scores needed by the 16 classes.

Keep top-two tracking during scoring rather than sorting the complete class array.

Cache model initialization for the process lifetime.

One important issue: a weighted score normalized to 0–1 is not automatically a probability.

Calibrate it on held-out Egyptian colloquial audio transcripts, including incomplete and ambiguous utterances.

Do not ship a new threshold until the calibration dataset has been evaluated.

The current 0.45 versus 0.55 discrepancy must be resolved against the actual model artifact and production configuration. I cannot establish which value is shipped from the report alone.

2.5 A4 — Retrieval indexes

This is the most important architectural optimization.

Replace global scans with intent-specific indexes.

Recommended index structures

Data

	

Structure

	

Lookup




Contact names

	

Token prefix trie

	

Prefix




Contact aliases

	

Hash map

	

Exact




App names

	

Hash map

	

Exact




App aliases

	

Hash map

	

Exact




App fuzzy names

	

Bounded candidate index

	

Near match




Memory phrases

	

Intent-keyed hash map

	

Exact




Routes

	

Composite hash key

	

Package + goal




Screen knowledge

	

Signature-keyed map

	

Exact signature




Intent-to-role rules

	

Fixed arrays

	

Intent ID

Use integer identifiers instead of repeatedly passing full strings.

For example:

Plain text
Inten
tId: CALL = 1
EntityType: CONTACT = 1

ContactIndex:
    normalizedToken -> contactIds[]

RouteIndex:
    packageId + goalId -> routeIds[]

RoleIndex:
    intentId -> allowedRoleIds[]
Contact index

Build a token-to-contact inverted index.

For a contact named «محمد أحمد»:

Plain text
محمد -> [contact_17]
أحمد -> [contact_17]
محمد أحمد -> [contact_17]

A query for «اتصل بمحمد» retrieves the matching bucket rather than testing every contact.

For multiword names, intersect the relevant candidate sets and verify the original normalized name before returning results.

Important: common names can produce large posting lists. Put a maximum candidate budget on retrieval, but do not truncate before ambiguity is established. If the bounded search cannot establish uniqueness, ask the user.

Never interpret an incomplete result as proof that only one person exists.

App index

Build an alias index from installed application labels and explicitly maintained aliases.

Example:

Plain text
واتساب -> com.whatsapp
واتس -> com.whatsapp
الواتس -> com.whatsapp

The installed label and package identity remain authoritative. Aliases are discovery aids, not proof that an application is installed.

Rebuild or invalidate the index when the installed application inventory changes.

Route index

Use:

Plain text
(packageName, goalId, screenSignature)

The package and goal identify the route family. The signature identifies the applicable screen state.

A route from a different signature must not silently become executable merely because the package matches.

2.6 A5 — Memory

The existing memory lookup across every stored phrase is unnecessarily expensive.

Replace it with:

Plain text
MemoryKey {
    intentId
    normalizedPhraseHash
}

And:

Plain text
MemoryEntry {
    key
    slotTemplate
    evidenceIds
    confidence
    version
}

Rules:

Exact phrase lookup only at first.

Retrieve only the selected intent's memory.

Do not replay a previous action if its target or slots differ.

Never let memory bypass current evidence retrieval.

Invalidate entries whose referenced application, contact or route has changed.

Keep memory subordinate to current user intent.

A previously successful request is not authorization to repeat an external action.

Delete: Memory-before-intelligence as an unconditional execution shortcut.

2.7 A6 — Accessibility screen retrieval

The current implementation reads the entire screen tree for every step.

Replace that with two levels.

Level 1: compact screen snapshot

Read the


---

## Part 2 — progressive widening, and the text engine

The two questions put to it: (A) how the widening is triggered without paying the full cost, what the widening order
should be, and how the confidence floor stays fixed while the retrieved set grows; (B) what the text engine should be
built from on a weak offline phone, how it scores its own confidence, and how it should fail when the text is
unintelligible.


A. PROGRESSIVE WIDENING
1. Trigger widening without paying the full retrieval cost

Implement retrieval as a staged, lazy-loading cascade. Do not scan or score the complete index on every command.

Execution procedure:

The intent classifier (36 μs) identifies the intent and produces:

Required entity type.

Required fields.

Initial retrieval scope.

Whether the action is read-only or irreversible.

Retrieve only the first narrow slice using an indexed lookup.

Calculate confidence using the evidence retrieved.

If confidence meets the applicable floor, stop retrieval.

If confidence is below the floor, widen by exactly one ring.

Retrieve only the additional candidates introduced by that ring.

Recalculate confidence against the combined evidence.

Stop when confidence passes, the widening budget expires, or eight total execution steps are consumed.

Important: Widening is an execution step, not a free background operation.

Maintain these counters:

Plain text
execution_steps = 0
widening_count = 0
max_execution_steps = 8
max_widening_rings = 3

Every retrieval:
    execution_steps += 1

Every widening:
    execution_steps += 1
    widening_count += 1

Stop if:
    execution_steps >= 8
    OR widening_count >= 3

The counters must be shared across retrieval, interpretation, and confirmation preparation. No component gets its own independent eight-step allowance.

Cache index metadata and ring boundaries at startup. Load candidate records only when their ring is requested.

2. Widening order

Use semantic proximity, not arbitrary index expansion.

PROPOSED RETRIEVAL RINGS

Ring 0 — Exact intent slice

First

Exact intent, entity type, requested operation, and relevant fields.

Example: WhatsApp → send message → recipient.

Ring 1 — Immediate semantic neighbors

Alternative phrasing, equivalent labels, Arabic dialect variants, common aliases, and adjacent UI nodes.

Ring 2 — Contextual neighbors

Current screen context, nearby controls, relevant recent interaction state, and related entities.

Ring 3 — Broader relevant index

Remaining candidates of the required entity type, filtered by intent compatibility and available context.

Why this order:

Ring 0 minimizes latency and false matches.

Ring 1 captures vocabulary variation without loading unrelated records.

Ring 2 uses actual application context to resolve ambiguity.

Ring 3 provides the broadest recovery opportunity without scanning unrelated application domains.

Never widen into unrelated entity types merely because confidence is low.

3. Keep the confidence floor fixed

The critical distinction is between candidate-set size and evidence quality.

Do not calculate confidence as a normalized probability over the currently retrieved candidates.

For example, this is unsafe:

Plain text
confidence = candidate_score / sum(all_candidate_scores)

Adding candidates changes the denominator and can change confidence without improving the evidence.

Instead, use a fixed, calibrated evidence model:

Plain text
confidence =
    calibrated_probability(
        input_match,
        intent_compatibility,
        entity_identity,
        required_field_evidence,
        contextual_consistency
    )

Properties:

The scoring function is identical across rings.

Missing evidence does not automatically become positive evidence.

New candidates can improve or weaken the decision.

Candidate count does not directly affect confidence.

Calibration is performed against held-out examples of correct and incorrect decisions.

For each irreversible action:

Plain text
accept if confidence >= 0.70

For read-only actions:

Plain text
accept if confidence >= 0.40

The floor never changes during widening.

Additional safeguard: confidence must refer to the actual proposed action, not merely the similarity of the retrieved item.

For example, correctly identifying a WhatsApp contact does not establish that the user intended to send a particular message.

B. THE TEXT ENGINE
1. What to build it from

Build a lightweight, deterministic, offline hybrid correction engine. Do not introduce a large language model as the mandatory input-processing component.

The existing corrector is a useful lexical foundation:

216,097 words. [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above]

311,795 bigrams. [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above]

189 ms lazy load.

Currently disabled because its acceptance criterion relies on word count.

The problem is not necessarily its dictionary size. The problem is its decision architecture.

Recommended architecture:

1. Raw input

Vosk transcript or typed text, including partial input.

2. Arabic normalization

Normalize Unicode, punctuation, whitespace, Alef variants, and common orthographic variation without destroying meaningful distinctions.

3. Token repair

Detect merged words, split words, dialect variants, recognition substitutions, and Arabic-English boundaries.

4. Candidate generation

Existing dictionary + bigrams + bounded edit distance + phonetic alternatives + application vocabulary.

5. Contextual scoring

Rank alternative token sequences using local language evidence and command semantics.

6. Decision gate

Accept canonical sentence, request clarification, or reject unintelligible input.

Recommended components:

Component

	

Implementation




Lexicon

	

Existing 216K-word dictionary [sic: figures are file byte sizes; real counts 16,215 words and 15,181 bigrams, see note above]




Language model

	

Existing bigrams, supplemented with compact trigrams if useful




Spelling repair

	

Bounded Damerau-Levenshtein




Speech repair

	

Weighted Arabic phonetic confusion rules




Segmentation

	

Character-boundary alternatives for merged/split words




Dialect

	

Compact Egyptian dialect lexicon and equivalence rules




English

	

Preserve Latin tokens and known app/product names




Context

	

Current screen, previous conversational turn, and active intent

Use a commercial-use-compatible licence for every imported resource, including training data and derived dictionaries. Maintain a licence manifest.

Keep the entire application, models, dictionaries, and assets under 200 MB.

For the weak device:

Memory-map or load dictionary structures lazily.

Use compact integer token IDs.

Use bounded candidate generation.

Avoid unrestricted edit-distance searches.

Avoid repeatedly loading the 189 ms dictionary initialization.

Cache recent corrections.

Never run expensive correction continuously on every partial speech frame.

The correction engine should operate on completed phrase segments, with lightweight incremental processing while speech is arriving.

2. Confidence scoring: sentence or token?

Use both, but make the token the primary unit of uncertainty.

A sentence-level average is unsafe because a single incorrectly repaired name or negation can invalidate the whole command.

For each token, calculate:

Plain text
token_confidence =
    calibrated_probability(
        recognizer_evidence,
        lexical_validity,
        phonetic_similarity,
        local_language_context,
        dialect_match,
        application_context
    )

Then calculate sentence confidence using a calibrated sequence-level model that considers:

Lowest-confidence critical token.

Token-level confidence distribution.

Grammatical consistency.

Meaning preservation.

Command-level semantic consistency.

Whether competing interpretations produce different actions.

Do not simply multiply all token probabilities: token errors are correlated.

Acceptance rules:

Condition

	

Decision




High token confidence, coherent sentence

	

Accept




One uncertain noncritical token

	

Attempt bounded repair




Uncertain name, number, recipient, negation, or action

	

Ask




Two plausible interpretations with different outcomes

	

Ask




Sentence meaning changes after correction

	

Reject automatic correction




No defensible candidate

	

Ask

I recommend initially using these thresholds as calibration targets, not claiming they are validated probabilities:

Plain text
Noncritical token:       >= 0.85
Critical token:          >= 0.95
Sentence-level:          >= 0.90
Critical a
mbiguity:      clarification required

The final floor must be tied to the cost of a wrong interpretation, not dictionary coverage or the number of words recognized.

For example:

Correcting «افتح الواتس» into «افتح واتساب» is low-risk.

Changing «ابعت» into «ما تبعتش» is critical.

Changing «سمر» into «سلمى» changes recipient identity and must not happen silently.

Important separation: linguistic confidence is not action authorization. A perfectly understood command still needs to pass the action's existing confidence threshold and confirmation policy.

3. Failure behavior when text is unintelligible

The engine must have three explicit terminal states:

Plain text
ACCEPTED
CLARIFICATION_REQUIRED
UNINTELLIGIBLE

Never manufacture a canonical sentence from insufficient evidence.

Decision procedure:

Attempt normalization.

Generate a bounded number of candidate repairs.

Rank candidates.

Check whether the leading interpretation is sufficiently separated from alternatives.

Check critical tokens independently.

If a safe interpretation exists, return the canonical sentence.

If ambiguity remains, ask one short question.

If no reliable interpretation exists, request repetition and stop.

Do not repeatedly run the same correction process on unchanged input.

Do not enter an automatic listening-correction-listening loop.

Suggested Egyptian Arabic responses:

Low-quality recognition

The words are partially recognizable.

«معلش، ممكن تعيد آخر جزء؟»

Two possible meanings

The engine has two plausible interpretations.

«تقصد تبعت الرسالة ولا تحفظها؟»

Uncertain recipient

The recipient cannot be identified reliably.

«تقصد سمر ولا سلمى؟»

Genuinely unintelligible

No defensible interpretation exists.

«معلش، مش سامع الكلام كويس. قول طلبك تاني براحتك.»

The engine should ask about only the uncertain portion, not force the elderly user to repeat the entire command unnecessarily.

Final implementation invariant:

Plain text
Never convert uncertainty into certainty.

Never silently change:
- Negation
- Recipient
- Quantity
- Date or time
- Action
- Destination

One clarification per unresolved decision.
No repeated automatic retries.
No execution using an unconfirmed critical repair.

This keeps the engine predictable, offline, resource-bounded, and suitable for an Android 9 device with 3 GB RAM.

