# Ready-made Arabic text correction: what exists, what it costs, what fits

12 December 2026. Search done at Ahmed's 14:11 request: link a ready-made model if one is free and commercially licensed, and if it cannot be used, learn its logic from it.

Rule applied throughout: a licence counts only if I read it at the source (the licence file or the repository statement), not from a summary page or a blog. Where I could not read it, the entry says so instead of guessing. Nothing below was measured on the phone; sizes marked with a dagger are published or estimated figures, not measurements of ours.

## The table

| # | What it is | Licence, read at source | Size as shipped | Runtime | Egyptian? | Better than ours? |
|---|---|---|---|---|---|---|
| 1 | **Hunspell** (spell checker engine, C++) | MPL 1.1 / GPL 2.0 / LGPL 2.1, triple licence, read in `license.hunspell` in the repo | engine ~1 MB; Arabic dictionary separate, see 2 | native C++, needs a per-ABI build (NDK) or a JNI wrapper | only if the dictionary is Egyptian; most Arabic Hunspell dictionaries are MSA | no on his commands; the affix idea is worth borrowing |
| 2 | **Arabic Hunspell dictionaries** (Ayaspell and forks) | Ayaspell states a GPL/LGPL/MPL triple licence on its own site; I could not fetch the repo file in this pass, so **unverified** | a few MB † | data only, used by 1 | MSA, not Egyptian | no: it corrects spelling, not mishearing, and cannot know his names |
| 3 | **SymSpell** (symmetric-delete fuzzy lookup, C#/Java/Python ports) | **MIT**, read in `LICENSE` in the repo | library tiny; a dictionary is the cost, ~5 to 20 MB † for Arabic word lists | pure code, no runtime dependency; the Java port runs on Android as is | language-neutral: it finds near words, it does not know Arabic | not as a whole; **its delete-1 index is the one thing worth borrowing** |
| 4 | **LanguageTool** (grammar and style checker, Java) | **LGPL 2.1**, read in `COPYING.txt` in the repo | core plus language modules, hundreds of MB with all languages †; Arabic rules are few | JVM, heavy for a 3 GB phone inside a 200 MB app | no: its Arabic support is thin and MSA | no |
| 5 | **pyarabic** (Arabic text utilities: normalization, affix handling) | **GPL 3.0**, read in `LICENSE` in the repo | small, a Python package | Python: cannot run inside an Android app without a Python runtime | MSA utilities, no Egyptian | no as a library (GPL and Python), but its normalization rules are readable and cheap to re-implement |
| 6 | **CAMeL Tools** (NYU Abu Dhabi Arabic toolkit: morphology, dialects) | **MIT**, read in `LICENSE` in the repo | the toolkit is small; its morphology databases are tens of MB † | Python | yes for dialect identification and MSA morphology | no as a library (Python), but MIT means its data and logic can be borrowed lawfully |
| 7 | **ByT5** (Google byte-level seq2seq, used for spelling correction in research) | **Apache 2.0**, read in the model card on Hugging Face | byt5-small is 300M parameters †, roughly 1.2 GB in float32 and still far over budget quantized | needs an inference runtime (ONNX or TFLite) and RAM a 3 GB phone will not spare next to the rest of the app | multilingual, weak on Egyptian dialect | no: it is bigger than the whole app budget, and its corrections cannot be explained token by token |
| 8 | **AraBART** (Arabic seq2seq, CAMeL Lab; used in Arabic correction research) | licence not read: the model card fetch failed in this pass, **unverified** | ~370M parameters † | same problem as 7 | MSA | no for the same reason, and it would need a fine-tune we cannot afford to run |
| 9 | **ONNX / TFLite Arabic correction models** on model hubs | none found in this pass with a licence I could read and a size that fits | unknown | ONNX Runtime Mobile or TFLite are viable runtimes | unknown | not established; the honest state is "not found", not "does not exist" |

## What each one actually is, and the catch

**Hunspell** is the engine behind most desktop spell checkers: a word list plus an affix file describing prefixes and suffixes, so one root covers many forms. That affix model is exactly the thing our engine lacks and the thing that starves affixed Egyptian words: الـ، بـ، و، فـ، لـ on the front and ـها، ـهم، ـلي on the back. Its licence is a triple licence, so LGPL 2.1 is available and linking it into a closed app is possible under LGPL terms (dynamic linking, notice, and the user's ability to relink), which is work but not a wall. Its dictionaries are the weak part: the Arabic ones are MSA and none I could read is Egyptian, and a spell checker cannot know that «زود» was heard as «وعد».

**SymSpell** is the closest thing to what we already built. Its idea is precomputed deletes: for every dictionary word you store all strings obtained by deleting up to two characters, so a lookup is a hash hit instead of an edit-distance scan. Our engine does edit-1 generation against a hot slice at request time; SymSpell does the same work once, offline, into an index. The licence is MIT, read at source, so the code is free to use in a closed commercial app, and a Java port exists. The catch is that SymSpell has no Arabic in it at all: no affixes, no phonetics, no Egyptian. What it gives us is a faster index shape for the candidate lookup we already do, not better knowledge.

**LanguageTool** is a rule-based grammar and style checker for many languages, Java, LGPL 2.1. Its Arabic coverage is thin and MSA, and the whole engine plus language data is heavy for this device. Nothing here for us.

**pyarabic** and **CAMeL Tools** are Python toolkits, so neither can ship inside the app. pyarabic is GPL 3.0, which rules out closed-source use of its code. CAMeL Tools is MIT, so its logic and its dialect knowledge can be read and re-implemented lawfully, which is a different and cheaper thing than shipping it.

**ByT5 and AraBART** are the research answer to correction: a sequence-to-sequence model that reads a corrupted sentence and writes a corrected one. ByT5-small is Apache 2.0 (read on the model card) and AraBART's licence is unverified here. Both fail on size before anything else: 300M and 370M parameters are larger than the entire app budget, and quantized they still need RAM and inference time a Helio P22 will not give. They also fail our central rule: a model that rewrites a sentence can introduce a word he did not say, and we cannot prove it did not.

## The judgement

**Link: nothing.** No ready-made component replaces the engine we have, and none should be shipped inside the app. The two candidates that could lawfully be linked (SymSpell MIT, Hunspell under LGPL) bring no Arabic knowledge with them, so linking them buys a library and no accuracy.

**Borrow: three things, all logic rather than code.**
1. SymSpell's delete-1 index shape, precomputed offline, to replace request-time edit-1 generation over the hot slice. It is the same candidates, found faster, and it fits the existing design instead of replacing it.
2. Hunspell's affix model, as a rule table of Egyptian proclitics and suffixes, so an affixed word can be recognized without every form being in the corpus. This is the flaw Gemini named and our own numbers show.
3. CAMeL Tools' dialect knowledge under MIT, read for Egyptian-specific normalization rather than imported as a dependency.

**Not worth it:** LanguageTool, ByT5, AraBART, pyarabic. Two are the wrong size, one is the wrong language variety, and one is the wrong licence.

**The honest limit of this search:** I read five licences at source (Hunspell, SymSpell, LanguageTool, pyarabic, CAMeL Tools) and one model card (ByT5). Ayaspell's dictionary licence, AraBART's licence, and any ONNX or TFLite Arabic correction model remain unverified, and the sizes marked † are published or estimated figures, not measurements on this phone. Anyone acting on this should open those files first.

## خلاصة بالعربي

دوّرنا على أي حاجة جاهزة للتصحيح بالعربي تكون مجانية وترخيصها يسمح باستخدام تجاري. اللي اتأكدنا من ترخيصه بقراءة الملف نفسه: Hunspell (MPL/GPL/LGPL)، SymSpell (MIT)، LanguageTool (LGPL)، pyarabic (GPL-3)، CAMeL Tools (MIT)، وByT5 (Apache 2.0). واللي ما قدرناش نقراه: ترخيص قاموس Ayaspell وAraBART، وأي موديل ONNX أو TFLite للتصحيح بالعربي.

النتيجة: مفيش حاجة نربطها. اللي ينفع نربطه قانونياً (SymSpell وHunspell) مش معاه عربي أصلاً، فالربط مش هيجيب دقة. اللي معاه عربي (ByT5 وAraBART) أكبر من ميزانية التطبيق كله، وكمان بيقدر يكتب كلمة هو مش قالها، وده ممنوع عندنا.

اللي يستاهل ناخد منه المنطق: طريقة SymSpell في بناء فهرس الحذف مرة واحدة أوفلاين بدل ما نولّد بدائل كل أمر، ونموذج السوابق واللواحق بتاع Hunspell عشان الكلمات الإيجبتي اللي عليها الـ وبـ وـها تتعرّف من غير ما كل صيغة تبقى في الكوربس، ومعرفة CAMeL Tools باللهجات لأن ترخيصها MIT.
