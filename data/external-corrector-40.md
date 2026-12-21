# External Arabic corrector against our engine, 40 Egyptian Arabic sentences

Measurement only. Nothing in this file is training data, and nothing from it goes into our dictionary or our tests.

Run 13 December 2026, about 21:00 EET.

## Method

- **The 40 sentences** are in his register: phone commands, dictated messages, status text, 3 to 6 words each. Each carries one or two errors his speech actually produces. No sentence comes from his messages, and no person is named except the placeholder name محمود, which is not a real contact.
- **External corrector:** https://tools.alhajda.com/proofread, used as an ordinary visitor through its own page. All 40 lines were pasted once, one press of its check button, no API call and no backend of theirs touched. It reported 32 corrections and the page exposes each one as original to replacement, which is what the table quotes.
- **Our engine:** the code the phone runs, compiled from the repo: Normalize.of() then Corrector.correct() with the tiered TextEngine loaded from the shipped assets (lexicon-words.tsv, bigrams.tsv, words-sorted.tsv, bigrams-sorted.tsv, hot-words.tsv, hot-index.tsv). Same 40 strings, same order.
- **How a line is scored:** for each corrupted word we ask whether the intended word came back. restored means the intended word is in the output. missed means the corrupted word is still there. wrong means the corrupted word is gone but a different word took its place. damage marks a word that was already right and got changed anyway.
- **ى against ي is counted as equal.** Our own normaliser collapses the two and neither form changes the command, so scoring them apart would flatter one side.
- **Caveat on our side:** the run had no device words, so his contact names and app labels got no protection. Here that touches only the name محمود, which came through untouched.

## Counts, per corrupted word (41 words across the 40 sentences)

| | restored | left as heard | changed to a different word |
|---|---|---|---|
| external site | 30 | 7 | 4 |
| our engine | 10 | 26 | 5 |

Sentences fully right with no other word touched: external 29 of 40, ours 7 of 40.

## The short list: error kinds they handle that we do not

From the table above, the kinds where the external site restored the word and we did not:

- **ة written as ه** in a word that is otherwise right: الفاتوره, الحاله, الشخصيه, المكالممه, رساله.
- **Split words rejoined**: ع لى, ما ما, الفا تورة, رساله ل محمود, الا عدادت, وصل ني.
- **Glued words split**: ورينيبروفايلي, ابعترسالة, شغلالمنبه, الفاتورةكام, انشرحالة.
- **Missing letters inside a word**: الكامرا, اليوتوب, جني, الساع, الصور (for الصورة).
- **Extra letters**: المننبه, محممود, المكالممه, الواتسس.
- **Letter substitutions in a word our corpus does not hold**: التطبيك, اصتل.

And the other direction, what we caught that they did not:

- **App-name aliases** (#1): الواتس into واتساب, which our normaliser does and they leave alone.
- **ق against ك inside a word we do hold** (#2): اكفل into اقفل.
- **A split app name** (#15): الفيس بوك into فيسبوك, but our output left a stray بوك behind it, so that one is a half win, not a clean one.
- Dialect ى/ي forms are a tie, not a win: our normaliser maps ى to ي for free and the site restored them too.

Two cases where neither side got the intended word: #14 مصرف for مصروف, where both left a real word that means something else, and #5 الصو, where the site wrote الصوت (sound) and we left it, while he meant الضو (light).

## Line by line

| # | error kind | what he said (corrupted) | what he meant | external corrector | external | our engine | ours |
|---|---|---|---|---|---|---|---|
| 1 | missing letters | افتح الواتس | افتح الواتساب | افتح الواتس | missed | افتح واتساب | restored |
| 2 | ق→ك | اكفل النور | اقفل النور | اكفل النور | missed | اقفل النور | restored |
| 3 | ق→ك | نزل التطبيك | نزل التطبيق | نزل التطبيق | restored | نزل التطبيك | missed |
| 4 | ت→ص | اصتل بمحمود | اتصل بمحمود | اتصل بمحمود | restored | اصتل بمحمود | missed |
| 5 | ض→ص | اطفي الصو | اطفي الضو | اطفي الصوت **damage: الصوت** | wrong | اطفي الصو | missed |
| 6 | س→ص | صجل مصروف خمسين جنيه | سجل مصروف خمسين جنيه | سجل مصروف خمسين جنيه | restored | سجل مصر وف خمس ين جنيه **damage: مصر وف خمس ين** | restored |
| 7 | ح→ه | هط منبه الصبح | حط منبه الصبح | اطفى منبه الصبح **damage: اطفى** | wrong | هط منبه الصبح | missed |
| 8 | ي→ى | الغى المنبه | الغي المنبه | الغى المنبه | restored | عالي المنبه **damage: عالي** | wrong |
| 9 | ي→ى | قول لمحمود انى جاي | قول لمحمود اني جاي | قول لمحمود انى جاي | restored | قول لمحمود اني جاي | restored |
| 10 | ة→ه | الفاتوره كام | الفاتورة كام | الفاتورة كام | restored | الفاتوره كام | missed |
| 11 | ق→ك | اتصل على الركم ده | اتصل على الرقم ده | اتصل بالرقم ده **damage: بالرقم** | wrong | اتصل علي الركم ده | missed |
| 12 | ى→ي | دور علي محمود | دور على محمود | دور على محمود | restored | دور علي محمود | restored |
| 13 | ى→ي dialect word | هاتلى الشاحن | هاتلي الشاحن | هاتلى الشاحن | restored | هات لي الشاحن **damage: هات لي** | wrong |
| 14 | و→ real word trap | ضيف مصرف جديد | ضيف مصروف جديد | ضيف مصرف جديد | missed | ضيف مصرف جديد | missed |
| 15 | split word | افتح الفيس بوك | افتح الفيسبوك | افتح الفيس بوك | missed | افتح فيسبوك بوك | restored |
| 16 | split + ة→ه | ابعت رساله ل محمود | ابعت رسالة لمحمود | ابعت رسالة لمحمود | restored | ابعت رساله ل محمود | missed |
| 17 | split word | رد ع لى محمود | رد على محمود | رد على محمود | restored | رد ع لي محمود | missed |
| 18 | split word | وصل ني بالواتس | وصلني بالواتس | وصلنى بالواتس | restored | وصل ني بالواتس | missed |
| 19 | split word | كلم ما ما | كلم ماما | كلم ماما | restored | كلم ما ما | missed |
| 20 | split word | اقرا الفا تورة | اقرا الفاتورة | اقرا الفاتورة | restored | اقرا الفاتوره **damage: الفاتوره** | wrong |
| 21 | split + missing | افتح الا عدادت | افتح الاعدادات | افتح الاعدادات | restored | افتح الا عد ادت **damage: عد ادت** | missed |
| 22 | glued words | ورينيبروفايلي | وريني بروفايلي | وريني بروفايلى | restored | ورينيبروفايلي | missed |
| 23 | glued words | ابعترسالة لمحمود | ابعت رسالة لمحمود | ابعت رسالة لمحمود | restored | ابعترسالة لمحمود | missed |
| 24 | glued words | شغلالمنبه | شغل المنبه | شغل المنبه | restored | شغل المنبه | restored |
| 25 | glued words | الفاتورةكام | الفاتورة كام | الفاتورة كام | restored | الفاتوره كام **damage: الفاتوره** | wrong |
| 26 | glued + ة→ه | انشرحالة صلي علي النبي | انشر حالة صلي على النبي | انشر حالة صلي على النبي | restored | انشرحالة صلي علي النبي | missed/restored |
| 27 | missing letter | افتح الكامرا | افتح الكاميرا | افتح الكاميرا | restored | افتح الكاميرا | restored |
| 28 | missing letter | ابعتلي اللوكشن | ابعتلي اللوكيشن | ابعتلى اللوكشن | missed | ابعت اللوكشن **damage: ابعت** | missed |
| 29 | missing letter | سجل مصروف خمسين جني | سجل مصروف خمسين جنيه | سجل مصروف خمسين جنيه | restored | سجل مصر وف خمس ين جني **damage: مصر وف خمس ين** | missed |
| 30 | missing letters | نبهني الساع سبع | نبهني الساعة سبعة | نبهنى الساعة سبع | missed | نبه الساع سبع **damage: نبه** | missed |
| 31 | missing letter | ابحث عن الصور | ابحث عن الصورة | ابحث عن الصور | missed | ابحث عن الصور | missed |
| 32 | missing + ة→ه | غير الصور الشخصيه | غير الصورة الشخصية | غير الصورة الشخصية | restored | غير الصور الشخصيه | missed |
| 33 | missing letter | افتح اليوتوب | افتح اليوتيوب | افتح اليوتيوب | restored | افتح ال يوتوب **damage: ال** | missed |
| 34 | missing letters | اتصل ع محمود | اتصل على محمود | اتصل بمحمود **damage: بمحمود** | wrong | اتصل ع محمود | missed |
| 35 | extra letter | شغل المننبه | شغل المنبه | شغل المنبه | restored | شغل المن نبه **damage: المن نبه** | wrong |
| 36 | extra letter | كلم محممود | كلم محمود | كلم محمود | restored | كلم محممود | missed |
| 37 | extra letter | اقفل المكالممه | اقفل المكالمة | اقفل المكالمة | restored | اقفل المكالممه | missed |
| 38 | extra letter | خلي الواتسس يفتح | خلي الواتس يفتح | خلى الواتس يفتح | restored | خلي الواتسس يفتح | missed |
| 39 | ى→ي dialect word | دلوقتى افتح الواتس | دلوقتي افتح الواتس | دلوقتى افتح الواتس | restored | دلوقتي افتح واتساب **damage: واتساب** | restored |
| 40 | ة→ه dialect | كده تمام انشر الحاله | كده تمام انشر الحالة | كده تمام انشر الحالة | restored | كده تمام انشر الحاله | missed |

## Error kinds, side by side

| error kind | words | external restored | ours restored | external wrong | ours wrong |
|---|---|---|---|---|---|
| missing letters | 3 | 0 | 1 | 1 | 0 |
| ق→ك | 3 | 1 | 1 | 1 | 0 |
| ت→ص | 1 | 1 | 0 | 0 | 0 |
| ض→ص | 1 | 0 | 0 | 1 | 0 |
| س→ص | 1 | 1 | 1 | 0 | 0 |
| ح→ه | 1 | 0 | 0 | 1 | 0 |
| ي→ى | 2 | 2 | 1 | 0 | 1 |
| ة→ه | 1 | 1 | 0 | 0 | 0 |
| ى→ي | 1 | 1 | 1 | 0 | 0 |
| ى→ي dialect word | 2 | 2 | 1 | 0 | 1 |
| و→ real word trap | 1 | 0 | 0 | 0 | 0 |
| split word | 5 | 4 | 1 | 0 | 1 |
| split + ة→ه | 1 | 1 | 0 | 0 | 0 |
| split + missing | 1 | 1 | 0 | 0 | 0 |
| glued words | 4 | 4 | 1 | 0 | 1 |
| glued + ة→ه | 2 | 2 | 1 | 0 | 0 |
| missing letter | 5 | 3 | 1 | 0 | 0 |
| missing + ة→ه | 1 | 1 | 0 | 0 | 0 |
| extra letter | 4 | 4 | 0 | 0 | 1 |
| ة→ه dialect | 1 | 1 | 0 | 0 | 0 |

## What they caught that we did not

- #3 ق→ك: they turned التطبيك into التطبيق; we left التطبيك
- #4 ت→ص: they turned اصتل into اتصل; we left اصتل
- #8 ي→ى: they turned الغى into الغي; we left الغى
- #10 ة→ه: they turned الفاتوره into الفاتورة; we left الفاتوره
- #13 ى→ي dialect word: they turned هاتلى into هاتلي; we left هاتلى
- #16 split + ة→ه: they turned رساله ل محمود into رسالة لمحمود; we left رساله ل محمود
- #17 split word: they turned ع لى into على; we left ع لى
- #18 split word: they turned وصل ني into وصلني; we left وصل ني
- #19 split word: they turned ما ما into ماما; we left ما ما
- #20 split word: they turned الفا تورة into الفاتورة; we left الفا تورة
- #21 split + missing: they turned الا عدادت into الاعدادات; we left الا عدادت
- #22 glued words: they turned ورينيبروفايلي into وريني بروفايلي; we left ورينيبروفايلي
- #23 glued words: they turned ابعترسالة into ابعت رسالة; we left ابعترسالة
- #25 glued words: they turned الفاتورةكام into الفاتورة كام; we left الفاتورةكام
- #26 glued + ة→ه: they turned انشرحالة into انشر حالة; we left انشرحالة
- #29 missing letter: they turned جني into جنيه; we left جني
- #32 missing + ة→ه: they turned الصور الشخصيه into الصورة الشخصية; we left الصور الشخصيه
- #33 missing letter: they turned اليوتوب into اليوتيوب; we left اليوتوب
- #35 extra letter: they turned المننبه into المنبه; we left المننبه
- #36 extra letter: they turned محممود into محمود; we left محممود
- #37 extra letter: they turned المكالممه into المكالمة; we left المكالممه
- #38 extra letter: they turned الواتسس into الواتس; we left الواتسس
- #40 ة→ه dialect: they turned الحاله into الحالة; we left الحاله

## What we caught that they did not

- #1 missing letters: we turned الواتس into الواتساب; they left الواتس
- #2 ق→ك: we turned اكفل into اقفل; they left اكفل
- #15 split word: we turned الفيس بوك into الفيسبوك; they left الفيس بوك

## Where a word that was already right got changed anyway

- #5 ض→ص: external changed الصوت; ours clean
- #6 س→ص: external clean; ours changed مصر وف خمس ين
- #7 ح→ه: external changed اطفى; ours clean
- #8 ي→ى: external clean; ours changed عالي
- #11 ق→ك: external changed بالرقم; ours clean
- #13 ى→ي dialect word: external clean; ours changed هات لي
- #20 split word: external clean; ours changed الفاتوره
- #21 split + missing: external clean; ours changed عد ادت
- #25 glued words: external clean; ours changed الفاتوره
- #28 missing letter: external clean; ours changed ابعت
- #29 missing letter: external clean; ours changed مصر وف خمس ين
- #30 missing letters: external clean; ours changed نبه
- #33 missing letter: external clean; ours changed ال
- #34 missing letters: external changed بمحمود; ours clean
- #35 extra letter: external clean; ours changed المن نبه
- #39 ى→ي dialect word: external clean; ours changed واتساب

## Appendix: the first site, and why the table is not from it

The first external corrector tried was https://www.arabiccorrection.com/, also through its own page as an ordinary visitor, one sentence at a time. It flags errors and lists candidate replacements for each flagged word, and it gave usable results for 8 sentences before it stopped me with a page saying the number of submissions allowed for this IP address had been exceeded, asking me to try again later. I did not retry it and did not work around it.

What it said on those 8, quoted from its own candidate lists (first three candidates each):

| # | corrupted word | its candidates | would have restored the word |
|---|---|---|---|
| 1 | الواتس | الواجس / الواتد / اللوات | no |
| 3 | التطبيك | التطبيق / التطبيع / التطبيخ | yes |
| 4 | اصتل | اتصل / اصلت / صالت | yes |
| 5 | الصو | الوص / ولصا / الصن | no |
| 6 | صجل | ضحل / لجص / سجل | yes |
| 8 | الغى | الغي / العي / ألغي | yes |
| 9 | انى / جاي | لمحمو دانى / حاي / جأى | no |
| 10 | الفاتوره | الفاتورة / ألفاتورة / آلفاتورة | yes |

That site is stricter than the one used for the full run: it flags a word and offers a list rather than rewriting the sentence, and for three of the eight its list did not contain the intended word at all.
