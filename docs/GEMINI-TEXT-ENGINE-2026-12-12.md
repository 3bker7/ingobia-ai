# Gemini: the text correction engine, its own pass

12 December 2026. Model: `gemini-4-hydrogen` (Gemini 4 Hydrogen), thinking level High, Google AI Studio, one prompt and one answer, Google Search grounding on. Conversation: https://aistudio.google.com/prompts/1xzrueQnYg-q773fvv26p3a8Tbg2b4WGJ

Same brief as the ChatGPT pass, with the owner's 13:54 constraint built in from the start rather than added afterwards: free, correct, offline, fast, and no intervention from him, so no paid teacher, no key, no subscription, no account, nothing to configure. Nothing here is our own work and nothing has been merged into our documents.

**What it was given.** The engine as built today with its measured numbers: candidates only from a 1,298-word hot slice (count 20 or more), the full 16,215-word lexicon used only to validate by binary search, exact edit-1 only for tokens of five letters or fewer, three-letter tokens one edit only, only the top three sentences scored against a 15,181-bigram model, the rewrite bar at count 50 or more and a 2-nat gain, spelling variants never rewritten, an unchanged sentence returned character for character. Measured: 0 of 91 clean rewrites against 44 of 91 for the flat corrector, intent right 77 of 91, load 170 ms against 295 ms, repair on generated damage 5, 7 and 5 of 91 against 6, 9 and 0. Plus the hard limits (offline, under 200 MB, 3 GB Helio P22-class, commercial-use licences only, no heat, never introduce a word he did not say) and the same five questions.

**One caveat to carry.** This answer was produced with Google Search grounding, so its licence and size claims come from pages it read and cites, not from licence files we have opened. Every licence line in it is unverified until someone reads the source itself.

---

1. THE ALGORITHM
Diagnosis of Weaknesses in the Current Engine

The current engine’s measured behavior—0/91 clean rewrites, 77/91 clean-sentence intent accuracy, 170 ms load (189–341 ms desktop init per Stage 2 spec), and 5/91 dropped, 7/91 swapped, 5/91 doubled-letter repair on 16,215 words / 15,181 bigrams—stems from six concrete design flaws:

The <= 5-letter edit cap starves affixed Egyptian words. Egyptian Arabic attaches proclitics (الـ, بـ, هـ, و, فـ, لـ) and suffixes (ـلي, ـها, ـهم) directly to stems. Command nouns and inflected verbs routinely reach 6–10 letters (البلوتوث, الإعدادات, الواتساب, البطارية, ابعتلي). Any single-character error on words of 6+ letters receives zero candidates.

Double frequency gating (count >= 20 hot slice + count >= 50 rewrite floor) over a tiny corpus kills recall. In a 16,215-word vocabulary, count >= 50 restricts replacements to a few hundred ultra-common tokens. Valid command targets (e.g., المنبه, الوايفاي) cannot win a rewrite even when only one character is damaged.

Unweighted Levenshtein + flat +2 nats rewrite bar against a sparse 15,181-bigram table. Unseen bigrams force the model to compare floor penalties. An OOV token with a corrupted letter cannot clear +2 nats (~7.4× likelihood ratio) unless its neighbors happen to sit inside the 15,181 observed bigrams. Meanwhile, unweighted edit-1 treats unrelated consonants identically to Egyptian phonetic confusions (ت/ط, س/ص, د/ض, ز/ذ).

No split/join handling. A dropped space (افتحالواتساب) or inserted space (ال صوت) produces two or one OOV tokens that 1-to-1 token replacement can never repair, even though splitting/joining is permitted by the product rule.

Startup/request-path deserialization. Loading 16,215 words and 15,181 bigrams into heap objects in 170–341 ms stalls the first request and burns CPU/battery on Helio P22.

No separation of clean-normalization failures from spelling repair, and no calibrated [0, 1] confidence. Fourteen of 91 clean sentences fail intent downstream (77/91), indicating deterministic normalization/dialect-alias gaps, and the binary rewrite/no-rewrite output gives the 0.70 downstream floor no calibrated uncertainty signal.

Stage-by-Stage Target Architecture

Persistent Data & Inter-Command State

Static Prebuilt Binary Image (memory-mapped via mmap, read-only): ~5–8 MB total [estimate — unverified], well within the 200 MB app budget. Contains:

Tier 1 Hot Lexicon (~2,500 words: Egyptian command verbs, device phrases, closed-class proclitics/negations, default app terms) + Tier 1 Bigrams (~10,000 quantized entries).

Tier 2 Expanded Lexicon (~25,000–30,000 Egyptian + MSA words with 8-bit quantized log-unigram probabilities) + Tier 2 Quantized Bigrams (~60,000–100,000 pairs with Stupid Backoff / Kneser-Ney fallback weights) [estimate].

Prebuilt SymSpell Delete-1 + Phonetic-Skeleton Index (hash/perfect-hash table mapping 1-character deletions and phonetic skeletons to integer word IDs).

Dynamic Inter-Command State (in RAM, persisted locally as compact binary, ~100–300 KB [estimate]):

Device Overlay: Installed Android app labels (Arabic + Latin + common Egyptian aliases) and device contact tokens/aliases + their phonetic keys, refreshed only when OS broadcasts app/contact changes.

Personal Adaptation Cache: Bounded LRU table (~2,000 entries [estimate]) of confirmed user vocabulary counts and confirmed personal ASR/typo error pairs (observed -> confirmed).

Per-Utterance State (UtteranceFeatures): originalText, canonicalText, token spans, extracted numbers, joiner positions, candidateNameSpans, repairs with provenance, critical-token flags, up to 3 canonical alternatives, tier used, correction status, and calibrated confidence 
∈
[
0
,
1
]
∈[0,1]
.

Stage 2.0 — Zero-Copy Map Access

Input: Incoming string from ASR or keyboard; existing mmap handles.

Decision: Ensure mmap pages are mapped; never parse text files or build hashmaps in Java/Kotlin heap at startup or per command.

Cost on Helio P22: < 1 ms once mapped; cold map open < 2 ms [estimate — unverified] (eliminating the 170–341 ms init cost).

Stage 2.1 — Deterministic Normalization & Critical-Span Tagging

Input: Raw string, Device Overlay, Egyptian normalization rules.

Operations (preserving originalText verbatim):

Unicode NFKC; strip diacritics (U+064B–U+065F, U+0670) and tatweel (ـ).

Whitespace normalization; tokenize into Arabic, Latin/English app tokens, numbers, and punctuation spans.

Dual-view Arabic normalization: Retain a surface-canonical form while computing a lookup key that folds أ/إ/آ -> ا, ى -> ي, ة -> ه, ؤ/ئ -> و/ي (if lookup matches a lexicon entry whose canonical spelling has ة, أ, or ى, adopt the lexicon form silently—per existing rule, orthographic folding alone never counts as a rewrite).

Number & Date/Time Normalization: Convert Eastern Arabic digits (٠-٩) to ASCII (0-9); tag numeric spans and Arabic number words (واحد..ألف) into numbers without altering their values.

Critical-Token & Name-Span Tagging: Tag spans as protected if they match:

Negation (مش, ما...ش, لا, بلاش, اوعى)

Number / Date / Time (الساعة, بكرة, النهارده, دقايق)

Known Action Verb (exact match in Tier 1 command verb list)

Known App / Destination (exact match in Device Overlay)

Candidate Person-Name Span (token immediately following contact triggers like اتصل بـ, كلم, رن على, ابعت لـ, رسالة لـ, اسأل, OR matching any contact token/phonetic key in Device Overlay).

Stops: Empty/non-linguistic input -> return unmodified with confidence 0.0.

Cost: < 0.5 ms [estimate — unverified].

Stage 2.2 — Split/Join Recovery & Tier 1 Fast Path

Input: Token stream, Tier 1 + Device Overlay + Full Lexicon validity index.

Decisions:

Lexicon Check: Check every token in Tier 1, Device Overlay, and the ~25k–30k Full Lexicon (O(1) minimal perfect hash or mmap offset binary search).

Boundary Split/Join (OOV recovery without adding new words):

Join: If two adjacent tokens 
(
𝑡
𝑖
,
𝑡
𝑖
+
1
)
(t
i
	​

,t
i+1
	​

)
 where at least one is OOV or < 3 letters concatenate into a single valid Tier 1/Overlay/Lexicon word (e.g., ال صوت -> الصوت, وا تس -> واتس), emit join candidate with channel cost 1.0 nats [design parameter].

Split: If an OOV token of length 
≥
4
≥4
 splits at position 
𝑘
k
 into two valid words 
(
𝑤
𝑎
,
𝑤
𝑏
)
(w
a
	​

,w
b
	​

)
—prioritizing Egyptian proclitic boundaries (ال, و, ف, ب, ل, ك, هـ) or verb+article (افتحالواتساب -> افتح + الواتساب)—emit split candidate with channel cost 1.2 nats [design parameter].

Tier 1 Candidate Generation (SymSpell Delete-1 + Swaps + Collapse + Phonetics):

Length < 3: Never edit (only eligible for join above).

Length 3–4: Edit-distance-1 only (never edit-2, enforcing Stage 2.2 rule).

Length >= 5: No upper length cap! Generate candidates in O(L) time using four fast lookups against Tier 1 + Device Overlay:

SymSpell Delete-1 intersection (catches 1 dropped letter, 1 extra letter, and 1 substituted letter in O(L) hashes without enumerating the alphabet).

Adjacent-transposition keys (
𝐿
−
1
L−1
 adjacent character swaps, catching swapped letters).

Run-length collapsed key (collapse consecutive duplicate letters اا -> ا, لل -> ل, catching doubled-letter typos/ASR glitches).

Egyptian Phonetic Skeleton key (collapses {ت,ط}, {س,ص,ث}, {د,ض}, {ز,ذ,ظ}, {ق,ا}, {ه,ة}, {ي,ى}), restricted to max 2 phonetic substitutions per token.

In-Vocabulary (IV) Real-Word Exception Handling (Fixing وعد الصوت -> زود الصوت safely):

Protected tokens (Negation, Number,
 Date, Time, Action, Destination, NameSpan) are never altered into another word.

Non-protected IV tokens are untouched by default (preserving 0/91 clean rewrites). Only if a non-protected IV token of length 
≥
3
≥3
 exhibits severe bigram anomaly on both sides (
log
⁡
𝑃
(
𝑤
𝑖
∣
𝑤
𝑖
−
1
)
<
𝜏
anom
logP(w
i
	​

∣w
i−1
	​

)<τ
anom
	​

 and 
log
⁡
𝑃
(
𝑤
𝑖
+
1
∣
𝑤
𝑖
)
<
𝜏
anom
logP(w
i+1
	​

∣w
i
	​

)<τ
anom
	​

) may it query Tier 1 only for a Tier 1 Action Verb within edit-1/phonetic-1, and that replacement must beat the original sentence by a strict real-word bar (>= +4.0 nats net of channel cost [design parameter]).

Early Stop: If all tokens are resolved in Tier 1 / Device Overlay (zero remaining OOVs and no unresolved critical ambiguity), skip Tier 2 and jump to Stage 2.5.

Cost: < 1.5 ms [estimate — unverified].

Stage 2.3 — Name Protection Gate

Input: Token spans, candidateNameSpans, Device Overlay, candidate replacements.

Decision: For any token inside a candidateNameSpan:

If the token is already a known contact or plausible person name and also has a competing common-word candidate (e.g., كرم vs كريم, رشا vs رشة), do not replace it with a common word.

Lock the token as UNRESOLVED_NAME, retain originalText for that span, and forward it to downstream contact resolution.

Cost: < 0.2 ms [estimate — unverified].

Stage 2.4 — Tier 2 Expanded Lexical Retrieval & Bounded Beam Decoding

Trigger: Only reached when Tier 1 leaves unresolved OOV tokens or unresolved non-critical contextual anomalies.

Input: Unresolved tokens + context window; mmap Tier 2 (~25k–30k lexicon, delete-1/phonetic index, ~60k–100k quantized bigrams).

Candidate Generation & Bounds (enforcing Stage 2.4 limits):

Run the same O(L) delete-1 / adjacent-swap / double-collapse / phonetic lookup against Tier 2.

Validate every candidate against the full lexicon; require minimum corpus frequency floor count >= 3 [design parameter] (to exclude web typos without starving valid words as count >= 50 did).

Rank per-token candidates by Noisy Channel Score and cap at <= 4 candidates per OOV token:

Score
(
𝑐
∣
𝑜
)
=
log
⁡
𝑃
unigram
(
𝑐
)
+
log
⁡
𝑃
channel
(
𝑜
∣
𝑐
)
Score(c∣o)=logP
unigram
	​

(c)+logP
channel
	​

(o∣c)

where 
log
⁡
𝑃
channel
(
𝑜
∣
𝑐
)
logP
channel
	​

(o∣c)
 assigns low penalty to orthographic/phonetic confusions (-0.8 nats), medium penalty to doubled/swapped/vowel edits (-1.2 nats), and higher penalty to arbitrary consonant edits (-2.5 nats) [design parameters, tuned on dev set].

Whole-Sentence Beam Decoding:

Score combinations with a 16-beam left-to-right Viterbi/beam pass using quantized bigram log-probabilities with Stupid Backoff (
log
⁡
𝑃
(
𝑤
𝑖
∣
𝑤
𝑖
−
1
)
=
log
⁡
(
0.4
)
+
log
⁡
𝑃
unigram
(
𝑤
𝑖
)
logP(w
i
	​

∣w
i−1
	​

)=log(0.4)+logP
unigram
	​

(w
i
	​

)
 when bigram unseen):

SentenceScore
(
𝑊
)
=
∑
𝑖
=
1
𝑛
[
log
⁡
𝑃
LM
(
𝑤
𝑖
∣
𝑤
𝑖
−
1
)
+
log
⁡
𝑃
channel
(
𝑜
𝑖
∣
𝑤
𝑖
)
]
SentenceScore(W)=
i=1
∑
n
	​

[logP
LM
	​

(w
i
	​

∣w
i−1
	​

)+logP
channel
	​

(o
i
	​

∣w
i
	​

)]

Retain at most 3 leading canonical alternatives.

Stops: Exhausted repair budget (> 2 repaired tokens or > 16 beams), or no candidate clears OOV minimum floor (+0.5 nats over OOV penalty [design parameter]).

Cost: 2–6 ms when triggered [estimate — unverified]; 0 ms on Tier-1 hits.

Stage 2.5 — Acceptance Gate & Confidence Calibration

Input: Top <= 3 sentence hypotheses, provenance, critical-token flags.

Decision (Auto-Accept vs Retain Original):

Accept a repair automatically iff all four hold:

No protected token (Recipient, Negation, Number, Date, Time, Action, Destination, NameSpan) changed meaning.

No new verb, name, or recipient word was inserted (only 1-to-1 repair, 1-to-2 split, or 2-to-1 join).

Top-1 and top-2 hypotheses do not trigger competing actions within margin 
Δ
action
Δ
action
	​

 (e.g., < 1.5 nats [design parameter]).

Net score clears the OOV bar (>= +0.5 nats) or real-word IV bar (>= +4.0 nats).

Otherwise, retain the original token(s) and flag the uncertain span.

Confidence Calibration ([0, 1] output for the 0.70 downstream floor):

Compute calibrated probability via logistic regression (Platt scaling, 4 weights + bias fitted offline on a held-out dev split):

𝑐
=
𝜎
(
𝑤
0
+
𝑤
1
⋅
iv_ratio
+
𝑤
2
⋅
mean_lm_logp
+
𝑤
3
⋅
action_margin
−
𝑤
4
⋅
total_edit_cost
)
c=σ(w
0
	​

+w
1
	​

⋅iv_ratio+w
2
	​

⋅mean_lm_logp+w
3
	​

⋅action_margin−w
4
	​

⋅total_edit_cost)

Hard safety cap: If any UNRESOLVED_NAME, COMPETING_ACTION, or remaining OOV sits in a critical slot, clamp 
𝑐
≤
0.65
c≤0.65
 so downstream (>= 0.70) asks clarification rather than misfiring.

Cost: < 0.2 ms [estimate — unverified]. Total typical utterance latency: ~2–8 ms, zero sustained CPU or thermal load.

2. THE DEEP DATA

Because the app is sold closed-source with no paid licences, keys, subscriptions, or user accounts, every corpus must be audited on both packaging licence and underlying text rights. Frequency tables and quantized n-gram counts derived offline from permissive corpora do not ship raw copyrighted text inside the APK.

A. Free & Commercially Usable Corpora
Corpus	Licence & Commercial Terms	Size	Variety	Domain Fit (Commands / Apps / Messaging / Typos)
FineWeb-2 (arz_Arab)	ODC-By 1.0 (attribution; Common Crawl ToU; ODC-By governs compilation, underlying web text copyrighted—use for aggregate frequencies/n-grams, do not ship raw text)[1][2]. No account/key needed.	345,040,810 words / 853,290 docs (2.92 GB uncompressed, paper)[3][4]; HF README reports 439.9M words / 1.41M docs[5][6].	Egyptian Arabic (arz)[3][5].	Strong for everyday Egyptian lexicon, messaging phrasing, informal spelling variants. Weak on mobile commands/app names; needs frequency/noise filtering.
Egyptian Arabic Wikipedia (arzwiki)	CC BY-SA 4.0 & GFDL[7][8]. Commercial use allowed with attribution; to avoid ShareAlike obligations on bundled text, extract only aggregate word/bigram statistics rather than shipping raw text.	~1.6M+ pages, ~80M words (Sept 2024 snapshot)[9].	Egyptian Arabic (arz) (mixed with MSA loanwords).	Poor for commands/messaging/misspellings. Major caveat: dominated by bot-generated stub articles (places, bios)[10]; must filter short stubs heavily.
Tatoeba (arz & ara)	CC BY 2.0 FR (some CC0)[11][12]. Commercial use permitted with attribution; no account.	1,607 sentences (arz)[11]; larger MSA (ara) pool [exact count unverified].	Egyptian Arabic (arz) + MSA.	Short conversational sentences (good for pronouns/messaging); too small for coverage, no app names or misspellings.
AOSP (values-ar strings.xml)	Apache License 2.0[13][14]. Commercial closed-source permitted with Apache notice.	Thousands of Android UI/system strings across frameworks/base, Settings, Dialer, Contacts, Clock [exact word count unverified].	MSA (standard Android Arabic).	Direct hit for mobile commands, settings, messaging/status wording (Wi-Fi, Bluetooth, alarm, battery, volume). Requires Egyptian mapping.
Unicode CLDR (ar, ar_EG)	Unicode License v3[15][16]. Commercial closed-source permitted with notice.	Compact structured locale data (numbers, dates, times, units, currencies) [exact token count unverified].	MSA + Egypt locale (ar_EG)[15].	Direct hit for critical number/date/time spans and Egyptian formatting.
The Arabic E-Book Corpus (Hallberg 2025, Hindawi unrestricted subset)	CC BY 4.0 (specifically filtered to books under unrestricted licences)[17][18]. Commercial use permitted with attributio
n.	1,745 books, 81.5M words (76.5M tokens, 3.63M sentences)[18][19].	MSA (includes some 20th-c. Egyptian plays/dialogue).	Clean literary/dialogue MSA; weak for mobile commands, app names, or real misspellings.
Arabic Wikipedia (arwiki) & Wiktionary (arwiktionary)	CC BY-SA 4.0 & GFDL[7][20]. Same statistical-extraction rule as arzwiki.	arwiki: ~2.27–10.6 GB text [current token count unverified][21][22]; arwiktionary: 460,000+ entries[23].	MSA (+ limited dialect entries in Wiktionary).	Good MSA base lexicon & morphological check; weak for Egyptian commands, app names, or misspellings.
HPLT v2 / v3	CC0 1.0 on packaging/compilation (underlying web crawl subject to third-party rights / takedown)[24][25].	Multi-terabyte multilingual crawl (v2: 8T tokens total; v3: ~13.5T non-English tokens; Arabic-only count [unverified])[24][26].	Mixed Arabic (v2 aggregates Arabic under macrolanguage rather than separating arz)[27].	Secondary MSA/web supplement; inferior to FineWeb-2 arz for Egyptian-specific isolation.
Mozilla Common Voice (ar, v27.0)	CC0 1.0[28] (caveat: check if Mozilla Data Collective download requires free account creation; if so, skip under strict no-account rule[29]).	158.27 h recorded (93.34 h validated), 136,832 clips, 1,801,562 text sentences[28].	Mostly MSA read speech[30].	Clean short read sentences; minimal Egyptian dialect, no commands/typos.
ArzEn-ST	CC BY 4.0 stated on arXiv/paper[31] (actual dataset download licence [unverified separately]—verify repository LICENSE before use; base ArzEn is CC BY-NC).	12 hours spontaneous interview transcripts [exact word count unverified][32][33].	Egyptian Arabic–English code-switched[34].	Useful for Egyptian+English code-switching patterns; no mobile commands/typos.
B. What CANNOT Be Used and Why

LDC CALLHOME Egyptian Arabic & Arabic Gigaword: Paid / LDC membership required (Gigaword $5k–$6k; CALLHOME commercial use requires for-profit LDC membership)[35][36]. Violates free/no-subscription rule.

MADAR Corpus & Lexicon (12k sentences, 25 dialects incl. Cairo): Custom non-commercial research licence[37][38].

MGB-3 (16h Egyptian YouTube speech): Research-only / no stated commercial licence[30][35].

QADI (540,590 tweets; 67,783 EG): Packaging/IDs are Apache 2.0, but requires Twitter/X hydration (paid API/account) and underlying tweets carry X TOS/copyright restrictions[39].

AOC (Arabic Online Commentary, ~108k–3M comments): ACL 2011 publication -> CC BY-NC-SA 3.0 (non-commercial) + scraped news comments[40][41].

Abu El-Khair (1.5B words): Scraped newspapers; listed as CC BY-NC-SA 4.0 on ResearchGate and unknown on HuggingFace[42][43].

Habibi (30k song lyrics, 3.5M words): Conflicting licences (CC BY-NC 4.0 at Lancaster vs CC BY 4.0 on HF) and third-party copyright on modern lyrics[44][45].

QALB-2014 / QALB-2015 (20.5k error-correction examples): Built on Al-Jazeera/AOC comments; commercial licence unknown / non-commercial (ACL 2014/2015 papers carry CC BY-NC-SA 3.0)[46][47].

OSCAR (2019–23.01): Gated access requiring HF account and manual approval/suspension notice[48][49].

DART (25k tweets) & ArEn (ArzEn base): DART has no explicit licence + Twitter origin[50]; ArzEn is CC BY-NC[51].

SHAMI (117,805 sentences): Apache 2.0[52], so commercially legal, but it is Levantine (Jordan/Palestine/Syria/Lebanon), not Egyptian—adding it would bias Egyptian commands toward Levantine words (شو, هيك, بدي).

Third-party HF "Egyptian mega-collections" (e.g., EAMC): Often stamp Apache 2.0 on a bundle containing CC BY-NC or scraped tweet/lyric datasets (ArzEn, NADI, songs)[53]—classic licence laundering; unusable without auditing every sub-source.

(Note on SANAD: Mendeley Data v2 lists CC BY 4.0[54] for 194,797 MSA news articles[55], but because the text was scraped from news sites and is formal MSA news, it adds little beyond FineWeb-2 + Hindawi + Wikipedia.)

3. GENERATING THE REST LEGITIMATELY

No free, commercially cleared corpus covers Egyptian mobile commands, Android app names, or real ASR/typing errors. To close that gap offline with zero keys, accounts, or paid models:

Deterministic Domain Command & Morphology Expansion (App Sentences + AOSP + CLDR):

Author a compact Egyptian command grammar covering every supported Ingobia AI intent, combining:

Egyptian imperative/request verbs (افتح, شغل, اقفل, علي, وطي, زود, قلل, اتصل بـ, كلم, رن على, ابعت, اضبط, فكرني, وريني) × Egyptian negation/clitic inflections (افتحلي, شغله, متفتحش, متتصلش) × polite/colloquial particles (لو سمحت, يا عم, ممكن, عايز).

AOSP values-ar settings/action concepts mapped to Egyptian (الواي فاي / الوايفاي, البلوتوث, السطوع / الإضاءة, البطارية, المنبه, الرسايل).

Popular app names in both Arabic transliterations and Latin (واتساب, واتس اب, واتس, فيسبوك, فيس, يوتيوب, انستجرام, تيك توك).

CLDR ar_EG numbers, times, dates, and de-identified synthetic contact-slot markers (<CONTACT>) so bigrams around name slots (اتصل بـ <CONTACT>) are learned without leaking common nouns into names.

Mix these generated command n-grams with normalized, short-sentence conversational slices of FineWeb-2 arz and Tatoeba arz (weighting in-domain command bigrams higher than general web bigrams).

Rule-Based & Statistical Error Generation (Forward Noisy Channel):

Apply two explicit corruption models to clean sentences from (1) to estimate channel costs and tune thresholds:

Egyptian ASR Confusion Model: Weighted substitutions (ق↔ء/أ, ث↔س/ت, ذ↔ز/د, ظ↔ز/ض, ت↔ط, د↔ض, س↔ص, ه↔ة, ي↔ى), weak-vowel drops/doublings (ا، و، ي), dropped initial hamza (اتصل -> تصل), and space omissions/insertions across proclitics (افتحالواتس, ال صوت).

Arabic Mobile Keyboard Model: Soft-keyboard neighbor adjacency (ض↔ص, ث↔ق, ف↔غ, ع↔ه, خ↔ح, ش↔س, ي↔ب, ت↔ن, م↔ك, و↔ز), single-character deletion, double-tap insertion, and adjacent transposition.

Self-derived ASR Confusion Table (completely free & offline): Run Ingobia's own bundled offline ASR engine in batch on clean read recordings made by the builder/team (or CC0 MSA/Egyptian clips) to count the actual recognizer’s character/word confusions—replacing guessed weights with measured ones.

Open-Weights Local LLM Alternative (and Why to Be Cautious):

Free, Apache-2.0 open-weights models (e.g., Qwen2.5-7B-Instruct / 14B-Instruct [licence verified in training ecosystem; check specific model card before use]) can be downloaded and run offline on a developer machine with no API key, subscription, or account.

Limits: Needs developer GPU hardware (violates "fast without problems" if run on modest hardware), and 7B–14B open models frequently mix Levantine/Gulf forms into Egyptian unless strictly filtered. It is not needed for a 25k-word / 100k-bigram text-repair engine; if used at all to paraphrase seed commands, outputs must be audited against the Egyptian lexicon before inclusion.

How Far This Goes, Where It Stops, and What It Cannot Produce:

Reaches: Near-complete coverage of device command grammar, Egyptian clitics, app/setting variants, and common phonetic/keyboard errors.

Stops / Cannot produce:

True in-the-wild acoustic noise distributions (car/street/TV background noise interacting with the recognizer's acoustic model on diverse Egyptian speakers).

Spontaneous long-tail Egyptian slang, sarcasm, and regional Upper-Egypt/Delta expressions not present in templates or FineWeb-2.

Genuine human fast-typing abbreviations and creative code-switching habits (نت, مسج, فويس).

4. MEASUREMENT THAT MEANS SOMETHING
Building a Reviewer-Proof Test Set

Testing
 repair on damage you injected yourself only verifies that your decoder inverts your own corruption script. Replace the 91-sentence synthetic test with a strictly held-out ~850–1,250 utterance benchmark [recommended sample size; yields ~±2.5–3.3% 95% confidence intervals vs ~±9–10% at N=91] split across three independent tracks (plus a separate ~250-utterance dev split for tuning weights and fitting Platt calibration):

Track A — Real On-Device ASR Transcripts (~400–600 utterances):

Script ~300–400 realistic Egyptian command intents (covering all intents, clitics, negations, numbers/times, English/transliterated apps, and name-triggering commands).

Have 6–10 native Egyptian speakers (varied gender, age, and accents—Cairo, Delta, Alexandria, Upper Egypt) speak them naturally (plus paraphrased unscripted variants) into a Helio P22-class Android 9 phone in both quiet and noisy (TV/street) environments, logging the actual offline ASR output paired with ground-truth text and intent.

Track B — Real Hand-Typed Noisy Input (~250–350 utterances):

Have native Egyptian testers thumb-type ~250–350 commands rapidly on an Android soft keyboard with autocorrect disabled, capturing real fat-finger slips, missed spaces, doubled letters, and colloquial spelling sloppiness.

Track C — Clean & Adversarial "Do-Not-Touch" Regression (~200–300 utterances):

Clean commands (must remain untouched).

Adversarial traps: Stranger names 1 edit from common words (كرم/كريم, رشا/رشة, مراد/مرات, باسم/باسل, أمل/عمل), negation flips (متفتحش/تفتحش), numbers (ستة vs سنة), and out-of-domain queries containing unseen nouns/verbs where the engine must abstain or output < 0.70 confidence.

What to Report Alongside Repair Rate

Never report a single blended accuracy number. Report stratified metrics per track (A, B, C):

Clean-Sentence Unwanted Rewrite Rate (False Positive Rewrites on Track C clean; target < 1–2%).

Critical-Token / Name-Protection Violation Rate (how often a name, negation, number, or verb was silently altered; target 0% on Track C adversarial).

Downstream End-to-End Outcomes at the 0.70 Floor:

Correct Auto-Execution (>= 0.70)

Safe Abstention / Clarification (< 0.70)

Wrong Auto-Execution (>= 0.70) — the highest-severity safety metric (target < 2–3%).

Confidence Calibration: Expected Calibration Error (ECE) and precision of the >= 0.70 bucket.

Helio P22 Hardware Profile: Init time, p50/p95/p99 per-command latency, mmap + RSS memory footprint, and thermal/CPU stability over 100 consecutive commands.

The Honest Ceiling

On his own commands and Ingobia's app domain: With a clean 25k–30k Egyptian+domain lexicon, 60k–100k bigrams, phonetic/delete-1 candidate retrieval, and name protection, the engine can realistically reach ~85–93% intent accuracy [estimate — unverified] on clean and realistically noisy ASR/typed commands, with < 1% clean rewrites and safe < 0.70 fallback on ambiguity.

On general open-domain Arabic: It will not reach the accuracy of a cloud search engine or LLM (expect ~50–70% [estimate — unverified] on arbitrary multi-clause prose, rare idioms, or heavily garbled open-world sentences). A compact bigram + bounded edit-1 model has only 1-word lookback and no deep semantic world model; its correct behavior on out-of-domain ambiguity is to drop confidence below 0.70 rather than guess.

5. THE ORDER
Step 1: Fix the Algorithm, Indexing, and Protection Gates (No New External Data Required)

Actions: Build the mmap binary table format; replace the <= 5 cap and brute edit-1 with SymSpell delete-1 + adjacent-swap + double-collapse + Egyptian phonetic skeleton; add proclitic/space split-join; add Name Protection & Critical-Token locking; replace count >= 50 + +2 nats with Noisy Channel scoring (low OOV bar, +4 nats real-word bar); fix the 14/91 clean normalization/alias gaps.

Expected Effect: Startup/init load drops from 170–341 ms to < 2 ms [estimate — unverified]; clean-sentence intent rises from 77/91 (~84.6%) toward ~93–97% [estimate — unverified]; single-error repair jumps from 5–7/91 (~5–8%) to ~60–75% [estimate — unverified] while preserving ~0/91 clean rewrites.

Step 2: Expand & Quantize the Commercial-Clean Corpus + Calibrate the 0.70 Floor

Actions: Ingest FineWeb-2 (arz_Arab) + Tatoeba (arz) + AOSP values-ar + CLDR (ar_EG) + app command grammar (and length-filtered arzwiki if needed) to expand from 16,215 words / 15,181 bigrams to ~25k–30k words and ~60k–100k quantized bigrams (~5–8 MB mmap). Collect the 850–1,250 real ASR/typed/adversarial test set (plus dev split) and fit Platt scaling for the 0.70 confidence output.

Expected Effect: Closes long-tail vocabulary starvation; lifts real ASR/typed in-domain repair to ~80–90% [estimate — unverified] and suppresses false >= 0.70 executions on unseen/name traps.

Step 3: Zero-Config On-Device Personalization

Actions (automatic, zero user setup, zero network):

Passive Device Sync: Sync installed app names and contact names/nicknames (+ phonetic keys) into the Device Overlay whenever Android notifies of app/contact changes.

Implicit Confirmation Learning: Maintain a small bounded on-device LRU cache (~2,000 entries, ~100 KB [estimate]) storing:

Personal phrase & alias priors: Incremented only when a command executes and is not cancelled/undone within a short window (or when he confirms/picks an option after a < 0.70 prompt).

Personal ASR/typo repair pairs: (heard_token -> confirmed_token) learned when he corrects a < 0.70 clarification prompt or repeats a failed command successfully.

Guardrails: Require >= 2–3 independent confirmations before boosting a personal repair pair; decay on user undo/cancel; never override Name Protection or insert a word he did not say.

Expected Effect: Adapts silently over weeks to his specific microphone, Egyptian accent, preferred app shortcuts (فيس, واتس), and frequent contacts with zero configuration.

What to Deliberately NOT Do

Do NOT deploy an on-device neural transformer / BERT / T5 spellchecker on a 3 GB RAM Helio P22—it blows latency, battery, thermal, and memory margins and risks hallucinating unuttered words.

Do NOT apply edit-distance-2 to 3- or 4-letter Arabic tokens (causes false word collisions like زود -> وعد).

Do NOT ingest non-commercial, unhydrated-tweet, or unverified corpora (MADAR, MGB-3, AOC, QADI, CALLHOME, Abu El-Khair, Habibi, QALB, OSCAR) or un-audited HuggingFace mega-bundles with laundered licences.

Do NOT allow silent rewrites of protected critical tokens (names, recipients, negations, numbers, dates, times, action verbs, destinations).

Do NOT treat synthetic self-generated damage metrics as proof of real-world repair once Track A/B real-error data is available.

---

## خلاصة بالعربي (من عندنا، مش كلام الموديل)

چيميني بدأ بتشخيص ست مشاكل في المحرك الحالي: إن شرط الخمس حروف بيمنع تصحيح الكلمات الإيجبتي اللي عليها سوابق ولواحق (الـ، بـ، و، لـ، ـها، ـهم)، وإن شرطين للتكرار (20 و50) على كوربس صغير بيقتلوا الاسترجاع، وإن المسافة الواحدة بحساب عادي مع +2 nats على بيجرامات قليلة بتحيّد الموديل، وإن مفيش تعامل مع الكلمة اللي اتقسمت أو اتلزقت (افتحالواتساب)، وإن التحميل في أول الطلب بيعطّل أول أمر، وإن مفيش فصل بين التطبيع النضيف وبين التصحيح ولا ثقة معايرة.

وبعد كده إدّى خطة على مراحل: جدول ثابت على القرص بدل تحميل كائنات في الذاكرة، وبحث حذف-واحد على طريقة SymSpell مع قلب الحروف وتجميع المكرر والصوتيات الإيجبتي، وحماية الكلمات الحرجة (الأسماء والأرقام والأفعال والوجهات) قبل أي تصحيح، وثقة معايرة قبل بوابة 0.70.

وفي الداتا، فصل بين اللي ينفع واللي ما ينفعش: FineWeb-2 بالإيجبتي وويكيبيديا بالمصري وتاتويبا وAOSP وCLDR وHPLT وكومون فويس — كلهم بترخيص بيسمح بالاستخدام التجاري ومكتوب جنب كل واحد الترخيص والحجم والمصدر. واللي ما ينفعش: LDC لأنه مدفوع، وMADAR وMGB-3 وQALB وAOC وأبو الخير لأن تراخيصهم بحثية أو غير تجارية، وQADI لأنه محتاج توكن تويتر ودفع، وOSCAR لأنه محتاج حساب وموافقة.

والترتيب اللي اقترحه: الأول إصلاح الخوارزمية والفهرسة والحماية من غير داتا جديدة، والتاني توسيع الكوربس النضيف تجارياً ومعايرة عتبة 0.70، والتالت تعلم على الموبايل من غير أي إعداد منه (أسماء التطبيقات والجهات، وأزواج التصحيح اللي اتأكدت، بشرط تأكيدين أو تلاتة وتراجع لو رجع في كلامه).

تحذير واحد لازم يفضل مع النتيجة: چيميني استخدم بحث جوجل، فكل ترخيص وحجم في إجابته محتاج حد يفتح المصدر نفسه ويتأكد منه قبل ما نعتمد عليه.
