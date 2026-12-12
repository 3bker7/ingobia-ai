# ChatGPT: the text correction engine, its own pass

12 December 2026. Model: the current ChatGPT on the free tier. Session: https://chatgpt.com/c/6b1d35bc-3dfc-83e8-b710-b3a739249200

This is a separate pass from the algorithm merge. It asks one question only: how should the Arabic text-correction engine be built, and where does its data come from. Nothing here is our own work and nothing has been merged into our documents.

**What it was given.** The engine as built today, with measured numbers rather than a design: candidates generated only from a 1,298-word hot slice (corpus count 20 or more); the full 16,215-word lexicon used only to validate a candidate by binary search; exact edit-1 variants only for tokens of five letters or fewer, tokens under three letters untouched, three-letter tokens one edit only; only the top three whole sentences scored against a 15,181-bigram model; the rewrite bar (replacement must be a common word, count 50 or more, and the sentence must gain at least 2 nats against what was heard; a spelling variant of the same word is never a rewrite; nothing rewritten means the sentence comes back character for character). Measured: clean-sentence rewrites 0 of 91 against 44 of 91 for the flat corrector; intent right 77 of 91; load 170 ms against 295 ms; repair on damage we generated ourselves, dropped letter 5 of 91, swapped letters 7 of 91, doubled letter 5 of 91, against 6, 9 and 0 for the flat corrector.

**Hard constraints given.** Offline at runtime, under 200 MB for the whole app, 3 GB RAM Helio P22-class phone, commercial-use licences only because the app will be sold, no sustained CPU or heat, and the rule that the engine may never introduce a word he did not say. Plus the five questions: the algorithm; where the deep data comes from with a licence named for every source; how to generate the rest lawfully; how to measure it so the number means something; and the order of work.

**One thing changed mid-pass.** At 13:54 the owner closed the data question in his own words: train it any way, as long as it is correct, completely free, accurate, offline too, and fast, without problems and without any intervention from him. That kills every route needing an account, a key, a paid service or anything he must set up. A second message carried that change, and the answer was revised for the data list, the generation route, the honest ceiling and the learning-from-use part. Both answers are below in order, verbatim.

---

## PART 1 — the answer to the first brief

Ingobia AI — Engineering specification for the Arabic text engine

My central recommendation: replace the current model of a conservative, sentence-level spell corrector with a bounded, provenance-preserving Egyptian Arabic transcript repair engine.

The distinction is important. This component is not supposed to understand what the user intended and then write a better command. It is supposed to recover the words the user actually supplied, using lexical, phonetic, morphological and contextual evidence, without manufacturing command content.

There are two separate objectives:

Recover genuine recognition and typing errors.

Avoid changing correct words, especially names, negation, recipients, numbers and action verbs.

The second objective is a hard safety constraint, not something to trade against a higher correction rate.

One important distinction throughout this answer:

Verified: supported by a published source, licence, or supplied measurement.

Measured: observed in the existing engine, according to your supplied figures.

Proposed: an engineering target, not an achieved result.

Unverified: requires checking the actual dataset, licence file, repository or device benchmark.

1. THE ALGORITHM
1.1 What the engine should become
Proposed architecture

Immutable input capture

Preserve the original transcript and its source.

Deterministic Arabic normalization

Produce a comparison representation without losing the original characters.

Critical-token and entity protection

Identify names, numbers, negation, actions, destinations and application identifiers.

Progressive candidate retrieval

Hot vocabulary first; expanded lexical index only when necessary.

Candidate evidence and ranking

Combine recognition confidence, edit evidence, phonetic compatibility, morphology and local language context.

Constrained sentence reconstruction

Rank complete alternatives without creating new command tokens.

Acceptance or abstention

Return a correction only when the evidence is sufficiently strong. Otherwise return the original transcript.

Output

One canonical sentence
One confidence value, correction provenance and an internal abstention reason.
1.2 Stage-by-stage specification

Stage A — Immutable input

Input:

Original speech recognizer output or manually typed string.

Optional recognizer token confidence, if actually exposed by the recognition engine.

Input source: speech or typing.

Maintain the exact original string.

Never overwrite it during normalization or repair.

This matters because a user must be able to recover the original transcript if the repair process makes a mistake.

Stage B — Deterministic normalization

Apply transformations in a controlled order:

Operation

	

Policy




Diacritics

	

Remove for matching




Tatweel

	

Remove for matching




Whitespace

	

Normalize




Alef variants

	

Fold in comparison representation




Ya / Alif Maqsura

	

Fold in comparison representation




Ta Marbuta / Ha

	

Fold only as a matching feature




Hamza

	

Maintain original and folded representations




Latin tokens

	

Preserve




Numbers

	

Preserve exact value and position




Negation

	

Protect




Original string

	

Never modify

Do not collapse every Arabic orthographic distinction into one irreversible representation.

For example, ة and ه can have different lexical consequences. Folding them is useful for candidate retrieval, not sufficient evidence for accepting a replacement.

Stage C — Critical-token protection

This stage should precede correction.

Mark:

Person names and possible recipient spans.

Application names.

Numbers, quantities and dates.

Times.

Negation markers.

Command verbs.

Destinations.

Identifiers such as account names and phone numbers.

Protection must be based on token positions and spans, not just a list of protected words.

A particularly important correction to the existing design:

A stranger's name may not exist in the contact database. Therefore, absence from the contact database is not evidence that a token is an ordinary Arabic word.

Use three classifications:

Known entity.

Possible entity.

Ordinary lexical token.

Only the third category should receive unrestricted lexical correction.

A possible entity with competing interpretations should remain unresolved.

Stage D — Progressive candidate retrieval

I would retain your two-tier approach, but change the retrieval mechanism.

Tier 1: Hot vocabulary

First attempt

Frequent Egyptian commands.

Egyptian function words.

Common verbs.

Common nouns.

Application labels.

Known device terminology.

Explicitly supplied contact aliases.

Tier 2: Expanded vocabulary

Conditional retrieval

Long-tail Egyptian words.

MSA fallback vocabulary.

Morphological forms.

Precomputed delete-1 index.

Bounded contextual alternatives.

Fallback: preserve the original token if neither tier produces defensible evidence.

The current 1,298-word hot slice is too restrictive to represent the operational language of a phone assistant.

However, I would not simply increase it to 20,000 and assume the problem is solved. The expanded vocabulary must be built from actual Egyptian usage and the application's command domain.

The 20,000-word and 50,000-bigram figures in your context extract are proposed dimensions, not demonstrated corpus coverage.

Candidate retrieval policy

Token condition

	

Proposed policy




Exact known word

	

Keep




Exact known alias

	

Keep and preserve entity identity




1–2 characters

	

No ordinary edit-distance correction




3–4 characters

	

One-edit retrieval only




5+ characters

	

Bounded delete-1 retrieval




Possible name

	

No silent lexical substitution




Critical token

	

No automatic semantic alteration




Unknown token

	

Preserve unless evidence is strong

The existing restriction of edit-1 generation to five characters or fewer is not well justified.

A longer word can contain a single recognition error just as easily as a short word. What matters is the candidate explosion and ambiguity, not an arbitrary five-character boundary.

Use a bounded index and per-token candidate limits instead.

Stage E — Candidate evidence

Each candidate should be evaluated using independent evidence:

Lexical frequency.

Edit operation plausibility.

Phonetic compatibility.

Morphological validity.

Local contextual probability.

Speech recognizer confidence, where available.

Entity ambiguity.

Command-domain compatibility.

A possible scoring model is:

𝑆
(
𝑐
)
=
𝑤
𝑙
𝐿
(
𝑐
)
+
𝑤
𝑒
𝐸
(
𝑐
)
+
𝑤
𝑝
𝑃
(
𝑐
)
+
𝑤
𝑚
𝑀
(
𝑐
)
+
𝑤
𝑏
𝐵
(
𝑐
)
+
𝑤
𝑟
𝑅
(
𝑐
)
S(c)=w
l
	​

L(c)+w
e
	​

E(c)+w
p
	​

P(c)+w
m
	​

M(c)+w
b
	​

B(c)+w
r
	​

R(c)

Where:

𝐿
L: lexical evidence.

𝐸
E: edit evidence.

𝑃
P: phonetic evidence.

𝑀
M: morphological evidence.

𝐵
B: contextual bigram evidence.

𝑅
R: recognizer evidence.

The weights must be learned or calibrated on held-out Egyptian command data. They should not be selected because they make a few examples look good.

Crucially, these scores rank candidates; they do not establish permission to change a critical token.

Stage F — Sentence reconstruction

This is where I would change the current design most substantially.

Your existing system scores only the top three complete sentences. That makes an early retrieval mistake difficult to recover from.

Use a bounded beam search:

Maximum four candidates per uncertain token.

Maximum sixteen partial sentence hypotheses.

Preserve the original sentence as a permanent hypothesis.

Reject any hypothesis that violates token provenance.

Retain the best three alternatives for ambiguity analysis.

These are proposed starting limits, not measured optimal values.

The sentence score should use more than bigrams. Your 15,181-bigram model is too small to distinguish many legitimate Egyptian expressions, particularly commands involving app-specific terminology.

Use bigrams as one signal, not as the authority.

Stage 
G — Acceptance

I recommend a two-gate acceptance policy.

Gate 1: hard constraints.

A candidate must:

Preserve the command's supplied content.

Preserve the number and identity of critical spans.

Avoid creating a new recipient, action, destination or negation.

Have valid repair provenance.

Avoid unresolved entity ambiguity.

Gate 2: statistical confidence.

Proposed initial calibration targets:

Condition

	

Initial target




Corrected sentence posterior confidence

	

≥0.95




Difference from second-best candidate

	

≥0.15




Critical-token ambiguity

	

Zero permitted




Downstream intent threshold

	

Unchanged at 0.70

These values are engineering starting hypotheses, not established optima. They must be calibrated against held-out data.

The 0.95 value is deliberately more conservative than the downstream 0.70 acting threshold. A text engine should not spend the entire downstream safety margin.

Do not confuse the current 2-nat score improvement with a 95% probability. A language-model score difference is not automatically a calibrated probability.

Stage H — Abstention

If the engine cannot confidently repair a token:

Return the original token.

Preserve its uncertainty internally.

Do not substitute the most common word.

Allow the downstream system to request clarification if necessary.

An unchanged transcript is a valid output, not an algorithm failure.

1.3 The hard provenance rule

The most important addition is a provenance invariant.

Every output token must have a traceable relationship to the input:

Original token retained.

Characters repaired within an original token.

Adjacent original tokens joined.

One original token split into multiple lexical tokens.

Original tokens reordered, if the supported repair model permits it.

There must be no free-standing token with no source span.

However, a subtle point: if splitting one token creates two words, the system must demonstrate that the split is a plausible segmentation of the original characters. It cannot use the split to manufacture a missing verb or recipient.

This is stronger than merely requiring every candidate word to exist in the dictionary.

1.4 What is wrong with the current design?

Current design

	

Problem

	

Required change




1,298 candidate words

	

Weak Egyptian and domain coverage

	

Build a measured domain-specific vocabulary




Full lexicon binary search

	

Validates candidates but cannot retrieve missing candidates

	

Separate retrieval from validation




Edit-1 only up to five characters

	

Arbitrary length boundary

	

Bounded length-aware retrieval




Three sentence candidates

	

Early candidate loss

	

Bounded beam search




15,181 bigrams

	

Sparse contextual coverage

	

Expand and measure context data




2-nat rewrite rule

	

Uncalibrated acceptance evidence

	

Calibrated confidence and candidate margin




No explicit name protection in the measured design

	

Stranger names can become common words

	

Entity ambiguity gate




No independent confidence calibration

	

Score does not equal probability

	

Held-out calibration

1.5 State carried between commands

Persist only information with a defensible operational purpose:

Stable vocabulary and lexical index.

Application names.

User-authorized contact aliases.

Device terminology.

Calibrated model parameters.

Versioned normalization rules.

Per-command temporary state:

Original transcript.

Canonical transcript.

Token offsets.

Candidate alternatives.

Repair provenance.

Critical-token flags.

Recognition confidence.

Tier used.

Acceptance or abstention reason.

Do not carry previous command text into the next command as language evidence. This could create unintended personalization and cross-command contamination.

1.6 Expected device cost

The current 170 ms is a supplied measurement, but its device, warm/cold status and measurement methodology are not specified. It must not be treated as a verified Helio P22 result.

My proposed runtime budget is:

Stage

	

Proposed latency budget




Normalization

	

2 ms




Token classification

	

3 ms




Hot retrieval

	

5 ms




Expanded retrieval

	

10 ms




Candidate scoring

	

10 ms




Beam reconstruction

	

10 ms




Final validation

	

2 ms




Total target

	

42 ms

Unverified targets

These are design budgets, not benchmark results. Measure on the actual Android 9 device, including cold start, warm start and worst-case token count.

The engine should not load or initialize a large language model at runtime.

2. THE DEEP DATA
2.1 First principle: separate four different kinds of data

A text engine needs more than a large Arabic dictionary.

Data type

	

What it teaches




Lexical corpus

	

Which words exist and how frequently they occur




Egyptian language corpus

	

How Egyptians actually formulate expressions




Command corpus

	

How people instruct a phone




Error corpus

	

How real speech recognition and typing errors look

A corpus containing millions of formal Arabic news words may improve dictionary coverage but still fail on:

افتحلي الواتس

ابعت لمحمد رسالة

خلي الصوت واطي

متبعتش الرسالة

اقفل النت

شغل وضع الطيران

These are different language distributions.

2.2 Sources with identifiable licensing

The following is a source assessment, not a claim that every dataset is immediately suitable for redistribution inside a commercial application.

A. Mozilla Common Voice — Arabic

CC0-1.0
commons.wikimedia.org

Latest identified release: Scripted Speech 27.0.

Dataset size: 3.30 GB.

Recorded speech: 158.27 hours.

Clips: 136,832.

Speakers: 1,679.

Language: Arabic, not an Egyptian-only corpus.

Commercial use: CC0 permits commercial use without attribution.

Restrictions: do not attempt speaker identification; do not rehost or redistribute the dataset itself.

Assessment: useful for Arabic speech and transcription research, but weak evidence for Egyptian phone-command language. The complete downloaded corpus is not appropriate for the 200 MB app budget. Use selected, legally processed training material offline during development, not the full recordings in the application. 
Mozilla Data Collective
+2

Verified release metadata; exact Egyptian dialect proportion is not established.

B. MADAR — Multi-Arabic Dialect Applications and Resources

Licence verification required

Includes Egyptian Arabic among multiple regional dialects.

Contains parallel conversational and travel-domain material.

Published dataset scale is approximately 12,000 sentence translations across 25 city varieties; exact downloadable release composition must be checked.

Licence: unverified for the exact release.

Assessment: potentially useful for Egyptian lexical and phrase coverage, especially everyday expressions. It is not a real mobile-command corpus, and its parallel sentences should not be mistaken for natural command frequencies.

Do not incorporate it into a commercial release until the exact release's licence and redistribution rights have been established.

C. Labari — Egyptian Arabic speech

Commercial licence advertised

Variety: Egyptian Arabic, native recordings in Egypt.

Audio: 16 kHz mono.

Includes speech, transcription and language annotation.

Licence: commercial AI use is advertised.

Size: unknown from the source information retrieved.

Price and redistribution rights: unverified.

Assessment: unusually relevant to the dialect and speech-error problem. Obtain the actual commercial agreement, dataset manifest, sample size, speaker diversity and explicit derivative-model rights before purchase. 
Labari Voice

D. Egyptian Dialect Corpus (EDC)

Licence unknown

Size: 218,149 words.

File size: 2,024 KB.

Variety: Egyptian Arabic.

Collection: Facebook.

Licence: Unknown in the repository information retrieved.

Commercial closed-source use: not established.

Assessment: interesting for colloquial vocabulary and informal spelling, but Facebook collection does not automatically grant commercia
l redistribution rights. Do not incorporate it into the commercial product without obtaining permission. 
TaghreedT/EDC: Egyptian Dialect Corpus · GitHub

E. Dataflare Arabic Dialect Corpus

MIT declared

Size: 212,000 rows, approximately 27.7 MB.

Variety: seven Arabic dialect groups, including Egyptian.

Licence: MIT, according to the dataset card.

Commercial use: permitted by MIT, subject to its attribution and notice conditions.

Sources: transcribed media and public archives.

Mobile commands: not its stated purpose.

Error annotations: not established.

Assessment: a useful candidate for vocabulary and contextual expansion. However, the dataset card does not establish a complete rights audit of all upstream material. MIT on the repository does not automatically resolve third-party rights in every source document. Require provenance verification before production use. 
Datasets at Hugging Face
+1

F. ArSyra Egyptian Arabic

Non-commercial

Size: 14,166 records.

Variety: Egyptian Arabic.

Licence: CC BY-NC-SA 4.0.

Commercial use: not permitted under this licence.

Intended use: Egyptian dialect NLP, classification and generation.

Assessment: linguistically interesting, but the NC restriction disqualifies this release for the commercial application. A separate commercial licence is needed. 
Datasets at Hugging Face

G. ArSyra Social Media Pack

Non-commercial

Size: 23,864 records.

Variety: seven dialect groups, including Egyptian, across 17 countries.

Licence: CC BY-NC-SA 4.0.

Commercial use: prohibited by the published preview licence.

Domain: social media, slang, code-switching and sentiment.

Assessment: useful for informal-language research, not for commercial integration under the preview licence. The provider advertises separate commercial licensing. That is a possible procurement route, not permission under the current licence. 
Datasets at Hugging Face

H. MADAR

Research only

The exact release documentation establishes:

Corpus-26: 2,000 source sentences translated into 25 city dialects, plus MSA.

Corpus-6: 12,000 sentences covering Cairo and four other selected cities, plus MSA.

Egyptian coverage: Cairo and Alexandria/Aswan in the broader city collection.

Source domain: Basic Traveling Expression Corpus, translated into dialects.

Licence: MADAR's own research and evaluation licence.

The licence explicitly prohibits sublicensing, further distribution and modification. Commercial licensing must be requested separately.

Assessment: excellent research material for dialect vocabulary and parallel comparisons, but not a freely reusable commercial corpus. It is also travel-oriented rather than mobile-command-oriented. 
CAMeL Lab
+1

I. Arabic Gigaword

LDC agreement

Size: approximately 391.6 million words.

Files: 319.

Compressed size: approximately 1.1 GB.

Uncompressed size: approximately 4.3 GB.

Variety: Modern Standard Arabic.

Domain: newswire.

Licence: LDC User Agreement for Non-Members.

Commercial closed-source use: requires examination of the applicable LDC agreement and acquisition terms; it is not an unrestricted open corpus.

Assessment: useful for MSA lexical coverage and general language statistics, but poorly matched to Egyptian voice commands. Do not mistake its size for useful command coverage. 
Linguistic Data Consortium

J. Tatoeba

CC BY 2.0 FR

Full multilingual export: 13,537,806 sentences.

Languages: 429 language codes.

Licence: CC BY 2.0 FR.

Commercial use: permitted with attribution and compliance with the licence.

Arabic-specific sentence count: unknown from the retrieved release information.

Variety: mixed, with Arabic sentences; Egyptian representation not established.

Domain: example and translated sentences, not mobile commands.

Assessment: supplementary sentence material, not a core Egyptian command corpus. Preserve attribution and the contributor-level source information when using redistributed sentences. 
Datasets at Hugging Face
+1

K. NADI / ADI-20 Micro

Upstream audit required

Dataset size: approximately 21.8 GB.

Examples: 77,821, including 67,015 training and 10,806 validation examples.

Variety: 20 Arabic varieties, including Egyptian and MSA.

Licence displayed on the Hugging Face dataset card: MIT.

Task: dialect identification using audio.

Commercial use: the displayed MIT licence is permissive, but the rights and restrictions of the underlying ADI-17 and ADI-20 source datasets must also be checked.

Assessment: potentially useful for speech-dialect research, but not a text correction corpus and nowhere near suitable for inclusion in the mobile package. 
Datasets at Hugging Face
+1

L. SPIRAL Arabic spelling-error corpus

Access and licence unknown

Publication: 2022.

Corpus size: unknown from the repository information retrieved.

Licence: unknown.

Availability: dataset under request.

Error types: morphological, phonetic, physical, permutation, keyboard, deletion, spacing and diacritics.

Assessment: one of the most relevant research directions for the error model. Its reported experiments include several error categories, but the reported F1 figures are not evidence of performance on Egyptian mobile commands. Obtain the actual corpus and commercial rights before use. 
GitHub

2.3 What the data inventory actually tells us

There is a major gap between the available Arabic resources and your application.

Requirement

	

Current evidence




Egyptian vocabulary

	

Available, but fragmented




Egyptian natural phrasing

	

Available in several resources




Egyptian mobile commands

	

Insufficient verified coverage




App names

	

Must be collected independently




Contact names

	

Must be user-authorized and local




Messaging commands

	

Requires a purpose-built dataset




Android status wording

	

Requires a purpose-built dataset




Real ASR mistakes

	

Requires paired audio and human transcripts




Real typing mistakes

	

Requires consented natural typing samples




Egyptian misspelling annotations

	

No sufficiently verified commercial source established

My conclusion: there is no verified, unrestricted, ready-made Egyptian Arabic corpus in this research that solves the whole problem.

The mistake would be to combine several large Arabic datasets, calculate their bigrams and call the result an Egyptian voice-command language model.

That would increase the vocabulary while potentially worsening the language distribution.

3. GENERATING THE REST LEGITIMATELY

This is where I would invest the most effort.

You do not need a giant pretrained language model inside the Android application. You need a legally usable, high-quality training collection that can be converted into a small deterministic retrieval and scoring system.

3.1 The teacher-model route

The teacher runs during development, not on the phone.

Recommended teacher: Qwen3-4B
Apache 2.0
Commercial use
Open weights

Licence verified against the Qwen model repository and model card.

unsloth.ai

Why I would start here:

The Qwen3 family is released under Apache 2.0.

Qwen3-4B specifically displays Apache-2.0 on its model card.

The licence allows commercial use, modification and redistribution subject to its terms.

It can act as a development-time Egyptian Arabic sentence generator and linguistic assistant.

It does not need to appear in the Android application. 
GitHub
+1

What the teacher should generate

Generate structured records, not free-form paragraphs.

For example:

Input type

	

Generated training material




Egyptian command

	

Alternative natural phrasings




App command

	

Common Egyptian wording




Messaging

	

Send, reply, delete, read, forward




Device settings

	

Sound, Wi-Fi, Bluetooth, airplane mode




Negation

	

Positive/negative minimal pairs




Numbers

	

Different spoken representations




Recognition errors

	

Plausible confusion candidates




Word boundaries

	

Joining and splitting examples




Names

	

No invented real contacts; use explicit
ly marked placeholders

The teacher should generate possibilities, not authoritative corrections.

Every generated record should contain:

Original teacher prompt.

Teacher model and version.

Generated sentence.

Intended semantic category.

Dialect label.

Whether a native speaker verified it.

Whether it was accepted or rejected.

Dataset source and applicable licence.

The critical limitation

A teacher can generate plausible Egyptian Arabic that Egyptians do not naturally say.

It can also generate commands that violate your central provenance rule.

For example, if given an incomplete sentence, it may supply a missing verb to make the sentence grammatical. That output must never become a positive training example for your correction engine.

The teacher must not be allowed to decide what the user meant.

3.2 What the teacher's licence means for its outputs

This distinction matters legally.

Teacher

	

Licence

	

Commercial implications




Qwen3-4B

	

Apache 2.0

	

Permissive model licence; observe notices and other applicable rights




Gemma

	

Google Gemma Terms of Use

	

Commercial use is possible subject to additional conditions




Llama 3.3

	

Llama 3.3 Community License

	

Commercial use subject to custom restrictions and obligations

Qwen: Apache 2.0 governs the model's licensed materials. It does not automatically establish that every generated sentence is free of third-party copyright claims. Do not treat a model licence as a blanket guarantee about output ownership.

Gemma: Google's terms explicitly state that Google claims no rights in generated outputs and that outputs are not considered Model Derivatives. However, distributing the model or its derivatives carries additional notice, agreement and use-restriction obligations. 
Gemma Docs
+1

Llama 3.3: this is the one I would avoid for your particular pipeline. Its community licence includes additional obligations, including a requirement to include Llama in the name of an AI model that is distributed if Llama outputs or results are used to train, fine-tune or otherwise improve it. It also imposes attribution requirements when distributing Llama materials. 
Meta Model API
+1

My choice is Qwen3-4B, subject to a separate legal review of training-data provenance and outputs.

3.3 Five lawful ways to generate your data

Method 1 — Native Egyptian speaker collection

Highest priority

Recruit native Egyptian speakers and ask them to perform realistic phone tasks.

Build the task catalogue around actual Android operations:

Open an application.

Find a contact.

Send a message.

Read a message.

Adjust sound.

Change connectivity.

Check device status.

Cancel an operation.

Correct a previous instruction.

Collect both the exact intended utterance and the actual spoken audio.

Obtain written consent and an explicit commercial data-use agreement covering recording, transcription, model training and derived datasets.

You can establish a CC0 release or a separately drafted commercial licence, provided the contributor agreements genuinely grant the necessary rights.

This produces the most valuable dataset because the language is tied to actual device operations.

Method 2 — Real typing mistakes

Recruit speakers to type commands naturally on Android keyboards.

Do not tell them to make mistakes.

Capture:

Original intended command.

Actual typed text.

Corrections made by the user.

Keyboard language.

Whether autocorrect changed the text.

Whether the user accepted or rejected that change.

This is essential because human typing errors differ from artificial edit-distance errors.

Method 3 — ASR error collection

Record native speakers saying commands and obtain human-verified transcripts.

Run the actual speech recognition engine used by Ingobia AI.

Store three separate things:

Spoken reference transcript.

Recognizer output.

Human-verified alignment and error classification.

This produces real errors from the actual recognition system.

It is much more relevant than generating random letter substitutions.

Method 4 — Synthetic corruption

This is the cheapest way to expand training examples.

Start with legally usable, verified Egyptian commands and create controlled variants:

Character deletion.

Character duplication.

Adjacent character swap.

Phonetic confusion.

Word-boundary corruption.

Hamza variation.

Alef and Ya variation.

Common keyboard-neighbour errors.

Arabic-English code-switching corruption.

Keep each corruption's ground truth and exact operation.

However, synthetic corruption must be a separate benchmark category. It cannot be counted as proof of real-world accuracy.

Method 5 — Domain-specific phrase generation

Give Qwen a structured catalogue of Android operations and ask it to generate alternative Egyptian formulations.

For example:

Open WhatsApp.

Open the settings.

Turn off Wi-Fi.

Send a message.

Read the last message.

Lower the volume.

Have Egyptian speakers validate the generated sentences.

Importantly, the generator may produce several natural ways to express the same command, but the correction engine must never use the intended operation to add missing content to the original transcript.

3.4 What should actually enter the commercial engine?

I would create four separate development datasets.

Dataset

	

Content

	

Production use




Egyptian lexical

	

Words and frequency

	

Yes, after rights verification




Egyptian command language

	

Human-verified commands

	

Yes




Error pairs

	

Original and naturally corrupted text

	

Yes, after verification




Teacher-generated

	

Synthetic language examples

	

Only after validation

The teacher's model itself does not need to be distributed.

The resulting lexical lists, bigrams, confusion tables and small statistical parameters can be packaged in the app, provided the source licences permit the relevant use and distribution.

3.5 The resulting data pipeline
Licensed Egyptian data
Data provenance registry
Native speaker collection
Teacher-generated candidates
Native speaker validation
Real ASR and typing errors
Deduplication andnormalization
Train / validation / testseparation
Vocabulary and frequencytables
Delete-1 index
Quantized contextual model
Error confusion statistics
Offline Android package
3.6 Storage and runtime implications

The teacher route costs no runtime resources on the phone.

The development-time corpus may be gigabytes, but that is not a reason to ship it.

Only ship:

Required vocabulary.

Frequency counts.

Compact retrieval index.

Contextual statistics.

Small confusion tables.

Version and provenance metadata.

I would establish a proposed allocation of 20 MB maximum for the entire text-engine data package, leaving the remaining application budget for other components.

That is a proposed budget, not a measured compressed index size. If it cannot be met, reduce redundant statistics and vocabulary before increasing the package budget.

4. MEASUREMENT THAT MEANS SOMETHING

This is arguably the most important part of the entire project.

Your existing 91-example test has a serious methodological problem.

You created the damage yourself, then measured whether the engine repaired that damage.

That measures performance on your corruption rules. It does not establish performance on actual Egyptian users.

4.1 Build three independent test sets

Test A — Clean natural commands

False correction test

Collect real commands that are already correct.

The engine must leave them unchanged.

Include unusual names, unusual phrases, short words and perfectly valid sentences that are uncommon in the training corpus.

Test B — Naturally damaged commands

Real repair test

Collect actual recognizer output and natural typing errors, with human-verified ground truth.

The engine must repair what is genuinely damaged.

Test C — Synthetic damage

Diagnostic test only

Apply controlled corruption to clean sentences.

This measures individual repair mechanisms, but must
 never be mixed into the headline real-world repair score.

4.2 How large should the test set be?

My proposed first serious benchmark:

Test group

	

Minimum proposed size




Clean natural commands

	

1,000




Naturally damaged speech commands

	

1,000




Naturally damaged typed commands

	

500




Synthetic diagnostic examples

	

2,000




Critical-token challenge cases

	

600 per critical category

These are proposed sample sizes, not existing dataset sizes.

For critical-token challenges, test separately:

Names and recipients.

Negation.

Numbers and quantities.

Dates and times.

Action verbs.

Destinations and application names.

This gives a minimum of 3,600 critical-token challenge examples if each category receives 600 independent cases.

Why 600?

If zero harmful mutations occur in 600 independent cases, the approximate one-sided 95% upper confidence bound on the underlying failure rate is 0.5%, using the rule-of-three approximation.

That is much more meaningful than reporting zero failures in a few dozen examples.

It does not prove zero risk. It establishes a measurable bound under the test's sampling assumptions.

4.3 Who should supply the data?

Use speakers who are independent of the people who created the training data.

I would target:

Different Egyptian regions.

Different ages.

Different speaking speeds.

Different microphones.

Different background-noise conditions.

Different familiarity levels with Android.

Different natural command formulations.

A proposed collection target is at least 50 independent speakers, with 100 preferable.

The speaker count is a proposed design target, not a verified statistical guarantee.

Do not put the same speaker's sentences in training and test.

Do not let near-identical templates leak across the split.

Otherwise, the engine may appear to understand Egyptian Arabic when it is merely remembering familiar examples.

4.4 How to build ground truth

For every recorded example, store:

Field

	

Meaning




Sample ID

	

Unique test identity




Speaker ID

	

Anonymous participant identity




Audio reference

	

Original recording




Human transcript

	

What was actually spoken




ASR transcript

	

What the recognizer returned




Typed input

	

If applicable




Canonical reference

	

Approved text normalization




Error category

	

Deletion, substitution, swap, etc.




Critical spans

	

Name, number, negation, action




Expected repair

	

Human-verified correction




Source licence

	

Data permission




Split

	

Train, validation or test

For speech, use two independent transcribers and resolve disagreements with a third reviewer.

The human transcript must preserve what was said, not what the reviewer believes the speaker intended.

That distinction protects your central product rule.

4.5 Metrics that should be published

Do not report only repair success.

Report these metrics together:

Metric

	

What it demonstrates




Clean sentence preservation

	

Whether correct commands stay correct




Correction precision

	

How often accepted repairs are correct




Correction recall

	

How much genuine damage is recovered




Word Error Rate

	

Overall word-level discrepancy




Character Error Rate

	

Character-level discrepancy




False correction rate

	

Unnecessary changes to correct input




Critical-token mutation rate

	

Damage to names, actions and other protected spans




Abstention rate

	

How often the engine refuses to repair




Selective risk

	

Error rate among accepted corrections




Confidence calibration

	

Whether reported confidence means what it claims




Intent accuracy

	

Whether the downstream decision remains correct




Critical-slot accuracy

	

Whether names, numbers and actions survive




Latency

	

Runtime cost




Peak RAM

	

Memory pressure




CPU usage

	

Processing cost




Thermal behaviour

	

Sustained device impact

A particularly important metric is selective accuracy.

Suppose the engine repairs only 20% of damaged commands but achieves extremely high precision.

That may be a better safety profile than repairing 90% while frequently changing the user's meaning.

You need to report both the repair coverage and the error rate at that coverage.

4.6 Confidence must be calibrated

The engine currently has a 2-nat improvement requirement.

That is a scoring heuristic, not a probability.

For example:

A candidate may score much better because the language model strongly prefers a common phrase.

That does not prove that the speaker said that phrase.

A rare person's name may have a poor language-model score while being perfectly correct.

Use held-out data to calibrate the acceptance confidence.

I would report:

Brier score.

Expected Calibration Error.

Reliability diagram.

Accuracy by confidence bucket.

Error rate among automatically accepted corrections.

Error rate among abstentions and unresolved cases.

The reported confidence should be the estimated probability that the accepted canonical transcript is correct, not merely a normalized language-model score.

4.7 Proposed release gates

These are engineering acceptance targets, not measured achievements.

Gate

	

Proposed requirement




Clean sentence preservation

	

At least 99.5%




Critical-token corruption

	

Zero observed in the defined challenge suite




Automatic repair precision

	

At least 99%




Confidence calibration

	

Tested on an independent split




Runtime

	

p95 within 50 ms




Cold-start behaviour

	

No dictionary-loading stall




RAM

	

Measured peak within allocated application budget




Thermal

	

No sustained CPU load from text repair

The 99.5%, 99%, 50 ms and memory targets are proposed values. They need to be validated on the actual device and benchmark.

I would not approve a release based on average latency alone. p95 and p99 matter because the complaint is about commands that appear to freeze.

4.8 The report that would survive a sceptical reviewer

Publish a benchmark report with:

Dataset provenance and licences.

Number of speakers.

Number of commands.

Training/validation/test split methodology.

Error-category distribution.

Clean preservation results.

Real speech repair results.

Real typing repair results.

Synthetic corruption results, separately.

Critical-token safety results.

Confidence calibration.

Paired comparisons against the current engine.

Device latency and memory measurements.

Statistical confidence intervals.

All failed examples and their categories.

Compare the new engine against the existing 170 ms implementation and the flat corrector, using the same examples and hardware.

Do not compare one system on synthetic errors and another on natural errors.

That would invalidate the comparison.

5. THE ORDER — WHAT I WOULD DO FIRST, SECOND AND THIRD

I would not begin by expanding the lexicon or implementing a more complicated language model.

The order matters because better candidate generation without reliable ground truth can make the engine more confidently wrong.

First — Establish legal data and a real benchmark
Priority 1

Work:

Obtain the actual licences for every proposed corpus.

Eliminate non-commercial and unknown-rights sources from the production training pipeline.

Start collecting Egyptian commands from consenting native speakers.

Collect real speech-recognition output from the actual recognizer.

Collect naturally typed commands.

Build clean, damaged and critical-token benchmark splits.

Expected effect:

Establishes a real measurement baseline.

Identifies the most frequent real errors.

Prevents spending time optimizing artificial corruption.

Creates a commercially defensible data foundation.

Deliverable: a versioned Egyptian command dataset with source provenance, ground truth and independent test splits.

Second — Replace the retrieval and provenance mechanism
Priority 2

Work:

Keep the deterministic normalization stage.

Introduce explicit token and charac
ter provenance.

Implement critical-token protection before correction.

Replace the restrictive hot-slice-only candidate generation.

Introduce bounded delete-1 retrieval.

Introduce the expanded lexical tier.

Add morphological and phonetic evidence.

Keep the original sentence as a permanent candidate.

Implement bounded sentence reconstruction.

Do not introduce an LLM into the Android runtime.

Expected effect:

Better recovery of long-tail Egyptian words.

More opportunities to recover genuine letter deletion and substitution errors.

Fewer arbitrary name-to-word substitutions.

More predictable runtime and memory usage.

Deliverable: a deterministic, inspectable text engine with traceable repairs.

Third — Calibrate, test and freeze the acceptance policy
Priority 3

Work:

Train the compact frequency and contextual models using the approved corpus.

Calibrate confidence on validation data.

Select acceptance thresholds based on measured false corrections.

Test the independent benchmark.

Compare against the current engine.

Profile on the actual Android 9 / Helio P22 device.

Freeze the vocabulary and model version with checksums.

Expected effect:

Confidence becomes meaningful.

False corrections become measurable.

Runtime becomes predictable.

Improvements can be demonstrated rather than asserted.

Deliverable: a release candidate with reproducible acceptance results.

What I would deliberately NOT do

Proposed approach

	

Decision

	

Reason




Put Qwen or another LLM inside the app

	

Reject

	

Runtime and thermal cost




Increase the dictionary blindly

	

Reject

	

Vocabulary size does not equal dialect coverage




Use MSA news as the primary Egyptian model

	

Reject

	

Wrong language distribution




Use edit-distance two on short words

	

Reject

	

Excessive ambiguity




Automatically correct names using common-word frequency

	

Reject

	

Recipient corruption




Generate missing verbs from context

	

Reject

	

Violates the product invariant




Treat teacher output as ground truth

	

Reject

	

Synthetic plausibility is not linguistic verification




Use synthetic errors as the headline benchmark

	

Reject

	

Measures the generator, not real users




Increase the rewrite threshold until the engine looks accurate

	

Reject

	

Can conceal poor retrieval




Load the full dictionary for every command

	

Reject

	

Unnecessary startup and memory cost




Carry previous commands into future language scoring

	

Reject

	

Cross-command contamination

Final engineering decision
The recommended Ingobia text engine
Recommended direction

Architecture: deterministic, bounded, provenance-preserving lexical correction.

Language foundation: Egyptian-first, MSA supplementary.

Data acquisition: native Egyptian commands + real ASR errors + real typing errors + legally cleared corpora.

Teacher: Qwen3-4B during development only.

Retrieval: hot vocabulary + expanded delete-1 index.

Context: compact, measured Egyptian language statistics.

Safety: immutable input, critical-token protection, no unsupported token creation.

Decision: calibrated automatic acceptance or abstention.

Runtime: offline, no network dependency, no generative model.

Proposed data allocation: maximum 20 MB, subject to actual index measurements.

The most important unresolved issues

I would explicitly keep these open rather than pretending they are solved:

Commercial data rights: MADAR, EDC and several attractive Egyptian resources are not currently cleared for your intended use.

Real Egyptian command coverage: no sufficiently large, independently verified commercial command corpus has been established here.

Teacher-output quality: Qwen's Egyptian dialect quality for your exact domain requires human evaluation.

Confidence calibration: the proposed thresholds have not been measured.

Hardware performance: the proposed 42–50 ms targets have not been demonstrated on the actual phone.

Storage: the proposed 20 MB data allocation requires a real compressed-index build.

My final judgement

Your existing engine has one genuinely good characteristic: it would rather leave a sentence alone than replace it with a plausible but unsupported alternative.

Do not lose that characteristic while trying to improve its repair rate.

But the current engine is also too dependent on a small vocabulary and a sparse bigram model. Its conservatism is partly an architectural achievement and partly a consequence of insufficient data.

The solution is not to make it more aggressive.

It is to give it better Egyptian evidence, better candidate retrieval, explicit provenance and statistically defensible acceptance decisions.

The success criterion should be: recover more real errors while keeping the rate of harmful changes demonstrably low.

That is the engine worth shipping.

---

## PART 2 — the answer after the constraint changed (free, no account, no teacher, no intervention)

Ingobia AI — Revised data and learning strategy

The new constraint changes the architecture of the data pipeline substantially.

No teacher account, no API key, no cloud GPU, no subscription, no external service, and no owner setup.

I would remove Qwen3-4B from the implementation plan entirely. Although its model licence permits commercial use, obtaining and running it during development would still introduce a setup and resource dependency that the owner has now rejected.

There is also an important distinction:

Training data can be downloaded once by the development team, legally, without requiring the owner to configure anything.

Runtime learning must happen entirely on the phone, without downloading anything or asking the owner to configure it.

The engine should therefore have two independent learning mechanisms:

Offline development-time statistical construction.

On-device incremental personalization.

Neither requires a generative teacher.

2. REVISED DATA LIST — FREE AND COMMERCIAL-USE ONLY

I am applying a stricter filter than simply looking for the word MIT on a dataset page.

A dataset needs:

A named commercial-permitting licence.

A publicly identifiable release.

Sufficient information about its contents.

No known non-commercial restriction.

A provenance assessment before commercial incorporation.

A. Eligible candidates

1. Arabic Dialect Corpus — fr3on

MIT
350K+

Published v1.1 dataset entries; exact current row count requires manifest verification.

Egyptian and Saudi colloquial Arabic.

Natural text collected from YouTube discussions.

Published licence: MIT.

Commercial use, modification, redistribution and sublicensing explicitly permitted by its dataset documentation.

Includes dialect-labelled text.

No verified mobile-command or ASR-error annotations.

Use: Egyptian vocabulary, informal expressions and contextual statistics.

Limitation: upstream content provenance and contributor rights need an audit. MIT is the declared dataset licence, not independent proof that every collected YouTube comment was licensed by its original author.

fr3on/arabic-dialect-corpus at ab270e9
+2

Download size: exact current release size unverified.

2. Dataflare Arabic Dialect Corpus

MIT
221,593

Rows; published download size 27.7 MB.

Egyptian, Gulf, Levantine, Maghrebi and Iraqi.

Contains dialect-labelled utterances and topics.

MIT licence.

Commercial use permitted under the declared licence.

No demonstrated real spelling-error pairs.

No demonstrated Android command coverage.

Use: supplementary dialect vocabulary and contextual statistics.

Limitation: source aggregation includes transcribed media and public archives. Source-by-source rights are not established by the MIT declaration alone. Do not treat the whole dataset as legally cleared until that audit is complete.

Datasets at Hugging Face
+2

3. Egyptian Arabic-English Parallel Corpus

CC BY 4.0
404,010

Published records; 1,051,924 sentences stated in its dataset documentation; approximately 448 MB.

Egyptian Arabic with English translations.

1,800 topics.

CC BY 4.0.

Commercial use and modification permitted with attribution.

Includes everyday-life topics.

No established mobile ASR-error annotations.

Use: supplementary Egyptian phrase and vocabulary coverage.

Limitation: translation-oriented material is not equivalent to naturally spoken phone commands. Its size also exceeds the application's entire 200 MB budget, so it must remain a development-time resource. Audit the provenance and rights of contributed source material before commercial deployment.

Datasets at Hugging Face
+2
B. Not admitted into the production data pipeline

These are excluded deliberately, even if their linguistic quality is attractive.

Dataset

	

Licence

	

Why excluded




1.9M Egyptian Corpus

	

CC BY-SA 4.0

	

ShareAlike obligations conflict with the desired clean proprietary-data pipeline; synthetic and Reddit-source provenance also needs review




ArSyra

	

CC BY-NC-SA 4.0

	

Non-commercial restriction




MADAR

	

Research licence

	

Commercial redistribution not established




EDC

	

Unknown

	

No verified commercial licence




SPIRAL

	

Unknown

	

No verified commercial licence




Common Voice Arabic

	

CC0-1.0

	

Licence is suitable, but not an Egyptian-specific text corpus; useful only as a separate speech resource, not the core text-data source




Labari

	

Commercial licence

	

Not free; excluded under the new rule




Masri 100h

	

CC BY-NC 4.0

	

Non-commercial restriction

For the 1.9M corpus, the published figures are 1,922,049 samples and approximately 648 MB. Its CC BY-SA 4.0 terms permit commercial use, but impose ShareAlike obligations on adapted material. I would not introduce that licensing complexity into this product without a specific legal review. 
Datasets at Hugging Face
+1

Important legal distinction: a permissive dataset licence does not automatically clear copyright in scraped upstream material. The two MIT candidates are promising, not automatically production-cleared.

C. My actual production recommendation

Start with:

fr3on Egyptian-labelled text, after provenance review.

Dataflare Egyptian-labelled text, after provenance review.

The application's own original, authorized sentence inventory.

Original sentences created specifically for Ingobia AI.

The parallel corpus is optional. I would not make the engine dependent on it.

No MSA news corpus is necessary for the first release. MSA can be supplementary through the application's own command terminology and carefully verified lexical resources.

3. GENERATING DATA WITHOUT A TEACHER

The replacement is a combination of deterministic linguistic rules, statistical learning and the application's own sentence inventory.

This will not produce the same linguistic breadth as a large teacher model. It does not need to.

3.1 Four sources of generated training material

Source 1 — The application's own sentence inventory

This is the highest-value source.

Construct a catalogue from every operation Ingobia AI actually supports.

For example:

Operation

	

Egyptian expressions




Open application

	

افتح واتساب، شغل واتساب، ادخل على واتساب




Send message

	

ابعت رسالة، ابعتلي رسالة، بعت رسالة




Lower volume

	

وطي الصوت، قلل الصوت، نزل الصوت




Disable Wi-Fi

	

اقفل الواي فاي، افصل الواي فاي




Read message

	

اقرأ الرسالة، اقرا آخر رسالة

These are illustrative examples, not measured corpus entries.

Every expression must have an authoring record and a known domain operation.

Generate controlled variations:

Different pronoun attachments.

Common Egyptian contractions.

Different spellings.

Optional particles.

Word joining and splitting.

Common word-order variations.

Arabic-English application-name combinations.

Do not generate variations that introduce an additional action or recipient.

Source 2 — Rule-based Arabic morphology

Build a finite rule inventory for:

Common prefixes.

Common suffixes.

Pronoun attachments.

Definite article attachment.

Preposition attachment.

Common conjunction attachment.

Common Egyptian colloquial contractions.

Valid token boundaries.

The rules should generate retrieval candidates, not declare them correct.

For example, the engine can recognize that an unfamiliar token may contain an attached preposition. It should not assume that every similar-looking substring is a valid word.

Source 3 — Statistical error models

Build confusion tables from:

Actual observed errors in the selected speech recognizer.

Actual typed errors collected from usage.

Synthetic character corruption for controlled development tests.

Orthographic variants in licensed Egyptian text.

Maintain separate confusion statistics for speech and typing.

For example:

Error mechanism

	

Statistical information




Character deletion

	

Which characters are frequently omitted




Character duplication

	

Which characters are frequently repeated




Character substitution

	

Which characters are confused




Character transposition

	

Which adjacent characters are swapped




Word segmentation

	

Which boundaries are frequently lost




Phonetic substitution

	

Which sound confusions occur in ASR

Do not assign probabilities merely because two Arabic characters look similar.

They must be supported by observed data or clearly labelled initial heuristics.

Source 4 — Language statistics

Build:

Word-frequency tables.

Character n-grams.

Word bigrams.

Command-specific phrase frequencies.

Application-name frequencies.

Contextual token probabilities.

Use separate frequency models for:

General Egyptian text.

Ingobia command language.

User-specific vocabulary.

The application-domain model should receive the strongest contextual influence when the command clearly belongs to that domain.

3.2 How much can synthetic generation produce?

There is no defensible universal number of unique useful Egyptian sentences that these methods can generate.

A combinatorial generator can produce millions of strings, but most would be redundant, unnatural or semantically invalid.

I would measure the generated collection using:

Unique normalized sentences.

Unique word sequences.

Native-speaker acceptance rate.

Duplicate ratio.

Valid command-operation coverage.

Critical-token coverage.

Out-of-domain contamination.

A million generated strin
gs are not necessarily better than ten thousand verified natural commands.

3.3 The statistical engine's learning objective

Use the following evidence hierarchy:

Evidence priority

Verified real command/error pairs

Highest weight.

Verified Egyptian corpus

Strong lexical and contextual evidence.

Application-authored phrases

Strong domain-specific evidence.

Locally learned user corrections

Personalized evidence with confidence controls.

Synthetic rule-based variants

Candidate-generation evidence, not ground truth.

The important restriction is that synthetic examples must never dominate real observations merely because they are more numerous.

3.4 Where generation stops

There are things this approach cannot honestly provide:

Understanding arbitrary Egyptian conversations.

Reliable correction of unfamiliar proper names.

Accurate interpretation of every regional dialect.

Robust correction of arbitrary unseen words.

Human-level semantic reconstruction.

General-purpose language understanding comparable to a large search or language system.

It can be excellent at a narrower task: recognizing the vocabulary and expressions used by the actual phone operations.

4. THE HONEST ACCURACY CEILING

I would explicitly separate three performance domains.

Domain A — Known Ingobia commands

Highest achievable accuracy

This includes known applications, known operations, common phrases, supported device settings and verified user vocabulary.

Because the vocabulary and possible operations are bounded, the system can achieve strong performance without a generative model.

Expected direction: high accuracy, subject to real benchmark results.

Domain B — Familiar Egyptian everyday language

Moderate to strong, variable

Performance depends on how well the licensed Egyptian corpora represent the user's vocabulary, region and writing style.

Unseen expressions and ambiguous morphology will remain difficult.

Expected direction: useful, but less reliable than the command domain.

Domain C — General Arabic

Limited

This includes uncommon vocabulary, unfamiliar dialects, arbitrary conversation, unusual names, literary Arabic and expressions outside the collected material.

Expected direction: substantially below large general-purpose language systems and search engines.

I would not publish numerical accuracy predictions for these domains before running the benchmark.

There is no measured evidence yet that justifies claiming a particular percentage.

The most important point:

A specialized offline engine can outperform a much larger general system on its own restricted command vocabulary, but it cannot inherit the general language coverage of that system.

That is an acceptable engineering trade-off.

5. LEARNING FROM THE OWNER'S USE — AUTOMATICALLY

This needs special treatment.

The owner wants the system to learn without configuring it. That is achievable, but learning must not become a mechanism for silently changing future commands.

I recommend a completely local, incremental personalization layer.

5.1 What it learns

The engine maintains four small local stores.

Store

	

Information learned




User vocabulary

	

Repeated unfamiliar words




User phrase statistics

	

Frequently used expressions




ASR confusion statistics

	

Repeated recognition errors




Personal aliases

	

Names and words the user has established through normal use

All information stays on the device.

No account, synchronization service, network connection or setup wizard is required.

5.2 How it learns without asking the owner to configure anything

Use ordinary interactions as feedback.

Event A — The user edits a transcript

Suppose the recognizer repeatedly produces one spelling and the user naturally changes it to another.

Record:

Previous text.

Edited text.

Token alignment.

Number of occurrences.

Whether the edit is consistent.

This is strong learning evidence.

Event B — The user repeats a correction

If the same transformation appears repeatedly, increase its local confidence.

A single occurrence should not immediately establish a permanent rule.

Event C — The user enters a new name

If the user manually corrects a recipient or selects a known contact, store the association locally.

Never automatically convert an arbitrary unknown name into a common word.

Event D — The user rejects an interpretation

If the user cancels and rephrases a command, record the rejected candidate as weak negative evidence.

Do not assume the cancellation proves the transcript was wrong. The user may have changed their mind.

5.3 A critical distinction: successful execution is not transcript confirmation

Suppose the system hears:

"ابعت لمحمد رسالة"

And successfully opens the messaging application.

That does not prove the recipient resolution was correct.

Execution success is not a valid training label for every preceding text decision.

Similarly, a user saying "نعم" confirms the proposed action, not necessarily every character in the canonical transcript.

Only use signals that actually support the specific correction being learned.

5.4 Local learning algorithm

Maintain an evidence record for each learned mapping:

Source token.

Corrected token.

Occurrence count.

Positive evidence count.

Negative evidence count.

Context category.

Critical-token classification.

Last observed occurrence.

Confidence.

Model version.

A proposed promotion policy:

Evidence

	

Action




One observed edit

	

Temporary candidate




Repeated consistent edits

	

Increase confidence




Conflicting edits

	

Preserve ambiguity




User-selected contact

	

Store entity alias




Repeated independent confirmations

	

Eligible for personalized retrieval




Critical-token conflict

	

Never silently promote

The exact promotion counts and confidence thresholds must be calibrated; they are not measured.

5.5 Preventing memory poisoning

This is essential.

A bad recognition event must not permanently corrupt the vocabulary.

Implement:

Separate global vocabulary from user vocabulary.

Separate temporary candidates from promoted mappings.

Keep negative evidence.

Apply decay to weak evidence.

Maintain a reversible local change log.

Never allow learned mappings to bypass critical-token protection.

Never automatically learn a new action verb from an ambiguous sentence.

5.6 Storage and processing

Use a small local database or compact indexed files.

No model retraining is necessary.

Update only:

Counts.

Confusion probabilities.

Phrase frequencies.

User-specific lexical entries.

This is incremental statistical adaptation, not neural-network training.

It requires no GPU, no network and no cloud service.

Fully offline learning

The learning process should run after command completion or during idle time, with small bounded updates rather than continuous background computation.

A proposed initial limit is 5 MB for personalization storage. This is an engineering allocation, not a measured requirement.

5.7 Reset and rollback

The system must be able to discard a bad learned mapping.

Keep a versioned local learning history so the personalization layer can roll back without reinstalling the application.

The global language model should remain immutable during normal use.

That gives you a stable baseline and prevents the owner’s individual usage from gradually damaging general command recognition.

6. FIRST, SECOND AND THIRD MOVE

Under the new restriction, I would change the implementation order.

FIRST — Build the legal data foundation

1

Actions:

Audit the fr3on MIT dataset's upstream sources.

Audit Dataflare's upstream sources.

Retain the CC BY 4.0 parallel corpus as optional development material after provenance review.

Build the application's own Egyptian command inventory.

Establish a permanent licence and source manifest.

Expected effect: a defensible commercial data foundation without accounts, paid services or model dependencies.

Exit condition: every in
cluded external text record has a documented source and commercial-use basis.

SECOND — Build the offline statistical engine

2

Actions:

Construct the Egyptian vocabulary.

Build morphological and segmentation rules.

Generate bounded synthetic corruption.

Build character confusion statistics.

Build word and character n-gram models.

Implement provenance-preserving candidate retrieval.

Implement critical-token protection.

Expected effect: stronger command-domain recognition and repair without any generative model.

Exit condition: the engine can be built entirely offline from the approved data package and application-owned sentence inventory.

THIRD — Add local personalization and benchmark

3

Actions:

Record natural transcript edits.

Learn repeated user-specific vocabulary.

Learn actual ASR confusion patterns.

Introduce rollback and evidence decay.

Run clean, natural-error and synthetic-error benchmarks separately.

Profile on the actual Android device.

Expected effect: recognition gradually adapts to the owner's language without configuration or external services.

Exit condition: improvements are demonstrated on held-out commands, with no increase in critical-token corruption.

7. Final decision and unresolved risks

Requirement

	

Decision




Paid teacher

	

Removed




Free GPU account

	

Not required




API keys

	

None




Runtime internet

	

None




Owner configuration

	

None




Development data

	

Free, licence-cleared resources




Language generation

	

Rules and statistical combinations




Personal learning

	

Local incremental statistics




General-purpose LLM

	

Not included




Commercial closed-source distribution

	

Subject to source-specific licence compliance

What remains unverified

The upstream rights of the fr3on dataset.

The upstream rights of Dataflare.

The precise current fr3on release size and row count.

The usefulness of the parallel corpus for natural Egyptian commands.

The actual number of real ASR errors the engine can learn from during normal usage.

Whether the personalization layer produces measurable accuracy gains without increasing false corrections.

Actual RAM, storage, latency and thermal measurements on the target device.

One important limitation concerning zero intervention

There is one thing I would not promise dishonestly:

The engine can learn automatically from ordinary usage, but it cannot reliably discover the correct spelling of every new word if it receives no evidence distinguishing the correct form from the incorrect one.

Repeated recognition of the same mistake is not proof that it is correct.

Therefore, automatic learning must be conservative. It should improve known patterns, not manufacture certainty.

My final recommendation: build a small Egyptian command specialist, not a miniature general-purpose language model.

The owner's commands, the application's actual vocabulary, licensed Egyptian text and locally accumulated corrections are enough to build a useful offline system. They are not enough to reproduce the general Arabic intelligence of a large language model.

That limitation should be accepted explicitly rather than concealed behind inflated dataset sizes or synthetic training numbers.

---

## خلاصة بالعربي (من عندنا، مش كلام الموديل)

شات جي بي تي قال إن المحرك الحالي محافظ زيادة عن اللزوم، والسبب إن الداتا رقيقة، وإن المطلوب مش "مصحح إملائي" بسيط لكن محرك بيرجّع الجملة اللي سمعها ويصلّحها مع إنه يسيب أثر لكل تغيير عمله، ويحمي الكلمات الحرجة (الأسماء والأرقام والتطبيقات) إنها ما تتغيرش.

في الداتا: معظم الكوربسات الكويسة للإيجبتي إما مش متاح لها استخدام تجاري (زي MADAR والـLDC) أو ترخيصها مش واضح، فبتطلع بره الحسبة مهما كانت حلوة. اللي فضل تراخيصه بتسمح بالاستخدام التجاري: fr3on وDataflare وكوربس إيجبتي-إنجليزي متوازي وكوربس 1.9 مليون كلمة، وكلهم مكتوب جنبهم إن حقوق المصدر نفسه لسه محتاجة تدقيق.

وفي الجانب التاني: بمجرد ما اتقفل باب المدرس المدفوع والحسابات، شات جي بي تي شال موديل Qwen من الخطة خالص، وقال ابنِ الغلطات صناعيًا بالقواعد والإحصاء من كلامه هو ومن مفردات التطبيق ومن النص الإيجبتي المرخّص، وإن ده يوصل لحد معيّن وبعد كده يقف.

وقال الحد بصراحة: على أوامره هو ومجال التطبيق الدقة تقدر تبقى قوية، لكن على العربي العام مش هتوصل لدقة محرك بحث، وده لازم يتقبل مش يتخبى ورا أرقام منفوخة. والتعلم من استخدامه يبقى على الموبايل وبتحفظ شديد: يتعلم الأنماط اللي شافها كتير، وما يخترعش تصحيح لكلمة جديدة من غير دليل.

والترتيب اللي اقترحه: الأول أساس داتا قانوني وتراخيصه موثقة، والتاني المحرك الإحصائي أوفلاين، والتالت التعلم من استخدامه مع قياس على الموبايل نفسه، وكل خطوة ليها شرط خروج واضح.
