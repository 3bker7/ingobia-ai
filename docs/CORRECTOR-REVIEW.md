# Corrector review — plan row 30, first round

Outside reader: Gemini, the same session, 14 December 2026, given `docs/CORRECTOR-REVIEW-PACKAGE.md` and none of the
source files. It answered, and it ended by asking for six files before it would put line numbers on anything. Its reply
follows verbatim; the second round, with the files, goes underneath when it lands.

What the first round is worth without the code: it read the measured numbers correctly and drew the same conclusion the
package did - 4 of 23 in-reach cases fixed, 0 of 9 out of reach, and the two thresholds (`MIN_GAIN`, `MIN_REWRITE_COUNT`)
named as the suspects. Everything with a line number in it is unverified until round two.

---

Gemini
New chat
Library
Images
Scheduled
Daily brief
More
Notebooks
New notebook
Ingobia AI - Egyptian Arabic intents (sourced)
WhatsApp route shapes (Android)
Messenger and Telegram route shapes (Android)
All notebooks
All
Antigravity SDK & Ollama
برومت نظام مطعم
تشغيل n8n محلياً
Ingobia AI Review
مراجعة خوارزمية إنگوبيا AI
Ingobia AI Review
Noor Al-Shaab Economy Launch Audit
تشخيص مشاكل مشروع نور الشعب
قراءة أشعة الأسنان
Missing Test Evaluation
Android Apps Lists
قوالب مسارات التطبيقات
خطط مسارات تطبيقات أندرويد
Android Assistant Architecture
Intent Model Refactoring
Android Voice Agent Architecture
Ingobia AI Review
Ingobia AI Review
Voice Assistant Architecture
Android Cloud Code Review
Voice App Review
Vosk Android Migration
Ingobia Code Review
Voice Engine Review
ثغرات حماية تابلت الوزارة
تقرير فحص اللعبة
Ahmed Nasr
Conversation with Gemini
You said Plan row 30: a review of the Arabic text corrector in an Android app called Ingobia AI. Below is the…

Plan row 30: a review of the Arabic text corrector in an Android app called Ingobia AI. Below is the package. The source files it names are not all supplied - ask for any file you need and I will paste it; work with what the package states and say which claims you cannot check. Answer with numbered findings: file and line where you have it, what it costs the user, the smallest change.




--- BEGIN PACKAGE ---




# Package for plan row 30: the corrector review




The text corrector is the part of the app that decides whether what it heard is what he said. Its whole risk is in one

sentence: changing a word he said into a word he did not.




## What is measured today




| measurement | number | where |

|---|---|---|

| his own 65 sentences, returned exactly as said | 65 of 65, zero damaged, asserted by a test | `data/his-correct.tsv`, `test/HisCorrectTest.java` |

| the external Arabic site against us, on 40 sentences in his register | site 30 of 40 as he meant them, ours 8 of 40; sentences with no damage: site 35, ours 32 | `docs/EXTERNAL-COMPARE-2026-12-14.md` |

| the kinds of mistake and whether we can reach them | 12 kinds; in reach 4 of 23 cases fixed, out of reach 0 of 9 (asserted) | `docs/…`, `test/MistakeTest.java`, plan row 54 |

| the score that decides a repair | one edit-distance gain of 2.30 nats, identical for a right repair and a wrong one | `docs/NEGATIVE-RESULTS.md` §1, plan row 117 |

| the split gate | not shipped: the count bar of 50 plus the pronoun guard already refuse every damage case in the set | `docs/NEGATIVE-RESULTS.md` §2 |




## What the corrector is allowed to do, in the tree




- `TextEngine.correct` is the pipeline; `Normalize` folds the text first; `Repair`, `Split` and `Protect` are the three

repair kinds that ship, and `Untrusted` is the list of words that must never be touched.

- The lexicon and bigram tables are the shipped `assets/`, not a downloaded model.

- Nothing in the corrector calls a network.




## What this review is asked




1. **The damage cases.** `docs/NEGATIVE-RESULTS.md` and the external comparison both name sentences where a right word

became a wrong one (مصروف into مصر وف, خمسين into خمس ين, الغي into عالي). Some are fixed; the question is whether the

class is closed or whether those were individual patches. Name any remaining path in `TextEngine`, `Repair`, `Split`

or `Protect` where a word the corpus knows can still be replaced.

2. **The thresholds.** `MIN_GAIN = 2.0`, `MIN_REWRITE_COUNT = 50`, `HOT_MIN_COUNT = 20`, `AFFIX_STEM`, the edit budget.

For each: is it justified by a measurement in the tree, or is it a number someone chose? A threshold with no evidence

behind it is a decision nobody can review.

3. **What it refuses that it should not.** The measured cost of the cautious settings: the kinds we do not reach and the

legal repairs the score refuses. Which of those would a person notice as the app being deaf?




Answer with numbered findings: the file and line, what it costs him, and the smallest change. Where a claim in this

package does not hold against the code, say so plainly - two reviews in this project have been misled by a claim of

mine, and both corrections were worth more than the findings.




--- END PACKAGE ---

Gemini said

Here is the review based strictly on the package provided, separating verified findings from the unverified claims that require the actual source and documentation files.

Part 1: Claims I Cannot Check (Missing Files)

You did not attach any source files, tests, or markdown docs. Because the code is missing, I cannot verify the following claims in your package and need you to paste the corresponding files to audit them:

The threshold values and their origins: You ask whether MIN_GAIN = 2.0, MIN_REWRITE_COUNT = 50, HOT_MIN_COUNT = 20, AFFIX_STEM, and the edit budget are justified by measurements or chosen arbitrarily. I cannot verify if these values match what is actually in the tree, nor where they are defined, without TextEngine.java, Repair.java, Split.java, and Protect.java.

Whether the damage class is closed: You state that some damage cases (مصروف → مصر وف, خمسين → خمس ين, الغي → عالي) are fixed and ask if remaining paths can still replace known corpus words. Without the implementation of TextEngine.java, Repair.java, Split.java, Protect.java, Normalize.java, and Untrusted.java, I cannot trace the execution order, check if Protect and Untrusted run before or after Repair/Split, or verify if known lexicon words are exempted from edit-distance replacement.

The split gate & negative results: You claim the split gate was "not shipped" because "the count bar of 50 plus the pronoun guard already refuse every damage case in the set" (docs/NEGATIVE-RESULTS.md §2), and that one edit-distance gain of 2.30 nats is identical for a right and wrong repair (docs/NEGATIVE-RESULTS.md §1). I need docs/NEGATIVE-RESULTS.md to verify those measurements and check if the code in Split.java actually implements the exact pronoun guard and count bar described.

The benchmark and test assertions: I cannot verify the 65/65 pass rate, the 8/40 vs. 30/40 comparison, or the 4/23 in-reach vs. 0/9 out-of-reach breakdown without docs/EXTERNAL-COMPARE-2026-12-14.md, test/HisCorrectTest.java, test/MistakeTest.java, and the referenced docs/… mistake taxonomy file.

Part 2: Numbered Findings (From the Package Data)

Even without the source code, the measurements and parameters stated in your package reveal four concrete defects:

1. Unigram frequency gain (2.30 nats) is blind to semantic/syntactic fit

File & Line: docs/NEGATIVE-RESULTS.md §1 (exact line unverified; file not provided).

What it costs the user: The corrector treats a right repair and a wrong repair identically (2.30 nats gain). When a spoken word is misrecognized as a valid, high-frequency word—or when a rare valid word is close in edit distance to a very common word (e.g., الغي → عالي)—the score cannot distinguish an actual ASR error from a valid word in context. The user either gets valid words corrupted into common words or gets stuck with unfixed ASR hallucinations.

Smallest change: Stop using raw unigram log-probability gain alone for 1-edit repairs; require a positive bigram context score (assets/ bigram table) against the preceding or following token before allowing Repair to overwrite a token that already exists in the lexicon.

2. High recall failure on the user's register (8/40 vs. 30/40)

File & Line: docs/EXTERNAL-COMPARE-2026-12-14.md (exact line unverified; file not provided).

What it costs the user: On 40 sentences in his actual speaking register, the corrector only gets 8 right (20%), compared to 30 right (75%) on the external site. Meanwhile, test/HisCorrectTest.java tests 65 already-correct sentences. Optimizing for zero damage on clean input while missing 80% of errors in his register makes the app appear deaf—it passes through broken ASR output untouched 32 times out of 40.

Smallest change: Lower MIN_GAIN (currently 2.0, below the 2.30 nats single-edit example) or MIN_REWRITE_COUNT (50) only for tokens that are Out-Of-Vocabulary (OOV) in assets/, while keeping the strict bar (>= 50 / 2.0) for tokens that are already valid lexicon words.

3. Over-cautious split threshold (MIN_REWRITE_COUNT = 50) blocks valid word-boundary fixes

File & Line: Split.java / docs/NEGATIVE-RESULTS.md §2 (exact line unverified; files not provided).

What it costs the user: Arabic ASR frequently merges short function words, prepositions, or particles with the following word (missing spaces). Requiring a bigram/rewrite count of 50 in a static, shipped assets/ table rejects valid two-word splits whenever either word is slightly uncommon in the corpus, leaving merged nonsense tokens unsplit.

Smallest change: In Split, bypass the MIN_REWRITE_COUNT = 50 bar when the unsplit input token is not in the assets/ lexicon (OOV) and both resulting split tokens are in the lexicon.

4. Unreachable mistake classes (9 of 32 cases structurally out of reach, plus 19 of 23 missed in-reach)

File & Line: test/MistakeTest.java and docs/… (exact lines unverified; files not provided).

What it costs the user: Out of 32 mistake cases tracked across 12 categories, 9 belong to mistake kinds the pipeline architecture cannot touch at all (0/9), and 19 of the remaining 23 in-reach cases still fail (only 4/23 fixed). Because TextEngine.correct relies strictly on static assets/ lexicon/bigram tables and single-token Repair/Split, multi-word phonetic confusions, dialectal morphology, and grammatical agreement errors are systematically dropped—forcing the user to manually retype messages.

Smallest change: Inspect the 19 failing in-reach cases in test/MistakeTest.java first; identify whether they fail due to Normalize stripping/folding characters prematurely or due to the MIN_GAIN = 2.0 / MIN_REWRITE_COUNT = 50 cutoffs, and add a targeted dialectal/phonetic normalization pass in Normalize before lowering thresholds.

Files Needed Next

Paste these files so I can verify every claim against the actual code and give you exact line numbers and diffs:

TextEngine.java, Normalize.java, Repair.java, Split.java, Protect.java, Untrusted.java

docs/NEGATIVE-RESULTS.md and docs/EXTERNAL-COMPARE-2026-12-14.md

test/MistakeTest.java and test/HisCorrectTest.java

---

# Round two: the files were sent

Round one ended with a list of files the reviewer said it needed. All seven were sent on 14 December 2026, in four messages, as plain text with the path above each file:

1. `src/ai/ingobia/voice/TextEngine.java`, the whole pipeline. The first paste was cut at line 498 of the reviewer's copy, so the rest of the file was sent as a second message (the reviewer named the cut itself: "the provided snippet of TextEngine.java ends mid-comment on editOne").
2. `Normalize.java`, `Repair.java`, `Split.java`.
3. `Protect.java`, `Untrusted.java`, `test/HisCorrectTest.java`.

Every claim below was checked against the tree before it was written here. The line numbers in the reviewer's answers are its own and are wrong in the tail of `TextEngine.java` (it cited `deletes`/`editOne` at 569-596 and said the file ends at 597; the file is 639 lines and those methods are at 613 and 620). Its descriptions of the code match, so the reading was real; the citations are re-derived here from the tree.

## The three questions, answered

**How does the corrector separate what it must not touch from what it may repair, and in what order does it try?** `TextEngine.correct` normalises each token, rejoins a name the recogniser split in two when the join is a device word (lines 216-231), then walks one order for every token: an opaque token (normalisation turned it into more than one word, e.g. `19:54` -> `19 54`) is carried through untouched; `device.match` replaces device words; a lexicon word that is not on the untrusted list is left alone (`count(t) > 0 && !Untrusted.has(t)`, line 224); an affixed form (`affixed`) is left alone; a protected token (`Protect.why`) is left alone. Only then does it try a 1-to-1 candidate repair (`candidates` then `pick`, gated by `t.length() <= LONG && t.length() >= MIN`), and only if that changes nothing does it try `joinWithNext`, and after that `splitToken` (lines 268-296).

**What stops a rewrite?** Four bars, in `pick`: the chosen word must not fold to the same word he said (a spelling swap is not a correction); `Inflection.refuses` blocks a change that moves grammar (feminine to masculine, person of the verb); `count(chosen) < MIN_REWRITE_COUNT` (50) is refused; and a sentence gain below `MIN_GAIN` (2.0 nats) is refused. The gain bar is the one that is skipped for an untrusted token, because for that token the count is itself the damage. Lines 381-391.

**Why can a known word still be repaired, and what does the untrusted list change?** The known-word gate is `count(t) > 0 && !Untrusted.has(t)` (line 224), so a word on `assets/untrusted.tsv` does not get the "known, leave it" pass. For such a token `candidates` raises the edit distance from 1 to 2 (when the token is longer than three characters) and `pick` drops the gain bar; the count bar still applies, so the replacement still has to be common.

## Round-one claims, checked

Confirmed by the tree:

- The hot tier proposes and the full lexicon only answers "is this a word". `candidates` uses the deletion index and verifies against `count(w) > 0`; the long tail never proposes.
- His own spelling comes back for every token the engine did not repair, and the trailing mark is lifted and restored (`trailingMark`, `ownList`).
- App names and their one-edit neighbourhoods are excluded from splitting (`setAppWords` builds `APP_WORDS` and `APP_NEAR` from `deletes` and `editOne`; `isAppWord` checks both).
- A 1-to-1 repair is tried before a join or a split.
- `Normalize` folds alif forms, drops tatweel, harakat, dagger alif and Quranic marks, keeps a decimal point between two digits, and rewrites only whole words from an explicit table. It does not stem, and the class says why.
- `Repair` refuses on ambiguity in both shapes: more than one near word (`near`) and more than one legal split (`split`).
- `Protect` shields numbers, device words, negations and recipients, and a recipient survives one object noun between the trigger and the name.
- `Untrusted` fails open: no file, nothing untrusted.
- `test/HisCorrectTest` enforces zero damaged sentences across `data/his-correct.tsv` with the untrusted list loaded, and asserts one misspelling still repairs.

Corrected by the tree:

- **The class document understated the length limit.** `TextEngine`'s Javadoc said "a token longer than six characters" is not corrected; the constant is `LONG = 12` and the guard is `t.length() <= LONG`. The document now refers to the constant instead of repeating a number, so it cannot drift again.
- **A duplicate in the negation list.** `Protect.NEGATIONS` listed `مش` twice (9 entries, 8 distinct). Removed. It changed nothing at run time, and a list with a word twice is a list nobody read carefully.
- **`affixed` does check a suffix with no prefix in front of it.** A round-one impression that it only looked at prefixed forms was wrong; the loop at the end of the method is the one that recognises شوفت, عرفت, عملت, and the comment above it says so.

## Notes that did not need a change

- `Untrusted.lines()` counts valid lines read, duplicates included, while `size()` counts distinct tokens. The log line uses `lines()` on purpose: it says what was read, not what was kept.
- `Split.REQUEST_VERBS` ends with a trailing comma. Valid Java, no effect.
- `editOne` inserts every alphabet character at every index, including the character already there, so a few duplicate strings land in the set. The set absorbs them; the cost is a few hash inserts on short tokens.
- `APP_WORDS` and `APP_NEAR` are static on `TextEngine`. The app builds one engine and one word list, so nothing shares state today. It is worth knowing before a second engine is built in the same process.

## What this review did not settle

`test/MistakeTest.java` was not part of this round, so the round-one finding about unreachable mistake classes (9 of 32 cases out of reach, 19 of 23 in-reach cases missed) is still the reviewer's reading of the package, not a checked number. The measured statement in the tree is `docs/EXTERNAL-COMPARE-2026-12-14.md`: 8 of 40 sentences came out as meant, 32 of 40 with no damage, on the same day and the same rule.
