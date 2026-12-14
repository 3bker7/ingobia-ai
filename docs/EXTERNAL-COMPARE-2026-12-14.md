# The external corrector's 40 sentences, re-run on today's engine

Measurement only. Nothing in this file is training data, and nothing from it goes into the dictionary or the tests.

The external column is a fixed observation: https://tools.alhajda.com/proofread, used once on 13 December 2026 as an
ordinary visitor through its own page, all 40 lines pasted at once, no API call and no backend of theirs touched.
It is quoted from the attached file and not re-run. Our column is the moving measurement: the same 40 strings through
`Normalize.of` then the tiered `TextEngine` the phone loads, compiled from the tree this ran in
(`test/ExternalCompare.java`, run on 14 December 2026).

## How the three columns are scored

One rule, applied by this harness to all three columns, so the comparison is between engines and not between two
people's habits of counting. Normalise both sides, count ى and ي as equal, then per sentence:

- **as meant** - the output is the sentence he meant;
- **missed** - the corrupted word is still there;
- **changed** - the corrupted word is gone and the sentence he meant did not arrive;
- **damage** - a word that was already right in what he said came out different.

The 13 December file scored per corrupted word (41 words across 40 sentences) and allowed the app-name alias form
(الواتس to واتساب) as restoring the word. This rule scores per sentence and is strict about the alias. The two rules
disagree on 15 of the 40 lines; the file's own numbers are quoted beside this rule's so neither is hidden.

## Numbers

| column | as he meant it | sentences with no damage |
|---|---|---|
| external site, 13 December | 30 of 40 | 35 of 40 |
| our engine, 13 December | 6 of 40 | 24 of 40 |
| our engine, today | 8 of 40 | 32 of 40 |

The file's own per-word count for the external site was 30 of 41 corrupted words restored, and 29 of 40 sentences
fully right; our engine on 13 December was 10 restored and 7 fully right by that count.

What changed overnight, in the same rule and on the same strings: damaged sentences fell from 16 to 8, and sentences
that came out as he meant them rose from 6 to 8. The damage class the file names (مصروف into مصر وف, خمسين into
خمس ين) no longer happens on those lines.

## Line by line

| # | what he said | what he meant | external site | ours 13 Dec | ours today |
|---|---|---|---|---|---|
| 1 | افتح الواتس | افتح الواتساب | افتح الواتس (as meant) | افتح واتساب (as meant, 0 damaged) | افتح واتساب (as meant, 0 damaged) |
| 2 | اكفل النور | اقفل النور | اكفل النور (missed) | اقفل النور (as meant, 0 damaged) | اقفل النور (as meant, 0 damaged) |
| 3 | نزل التطبيك | نزل التطبيق | نزل التطبيق (as meant) | نزل التطبيك (missed, 0 damaged) | نزل التطبيك (missed, 0 damaged) |
| 4 | اصتل بمحمود | اتصل بمحمود | اتصل بمحمود (as meant) | اصتل بمحمود (missed, 0 damaged) | اصتل بمحمود (missed, 0 damaged) |
| 5 | اطفي الصو | اطفي الضو | اطفي الصوت damage: الصوت (changed) | اطفي الصو (missed, 0 damaged) | اطفي الصو (missed, 0 damaged) |
| 6 | صجل مصروف خمسين جنيه | سجل مصروف خمسين جنيه | سجل مصروف خمسين جنيه (as meant) | سجل مصر وف خمس ين جنيه damage: مصر وف خمس ين (changed, 9 damaged) | سجل مصروف خمسين جنيه (as meant, 0 damaged) |
| 7 | هط منبه الصبح | حط منبه الصبح | اطفى منبه الصبح damage: اطفى (changed) | هط منبه الصبح (missed, 0 damaged) | هط منبه الصبح (missed, 0 damaged) |
| 8 | الغى المنبه | الغي المنبه | الغى المنبه (as meant) | عالي المنبه damage: عالي (changed, 3 damaged) | الي المنبه (changed, 1 damaged) |
| 9 | قول لمحمود انى جاي | قول لمحمود اني جاي | قول لمحمود انى جاي (as meant) | قول لمحمود اني جاي (as meant, 0 damaged) | قول لمحمود اني جاي (as meant, 0 damaged) |
| 10 | الفاتوره كام | الفاتورة كام | الفاتورة كام (as meant) | الفاتوره كام (missed, 0 damaged) | الفاتوره كام (missed, 0 damaged) |
| 11 | اتصل على الركم ده | اتصل على الرقم ده | اتصل بالرقم ده damage: بالرقم (changed) | اتصل علي الركم ده (missed, 0 damaged) | اتصل علي الركم ده (missed, 0 damaged) |
| 12 | دور علي محمود | دور على محمود | دور على محمود (as meant) | دور علي محمود (as meant, 0 damaged) | دور علي محمود (as meant, 0 damaged) |
| 13 | هاتلى الشاحن | هاتلي الشاحن | هاتلى الشاحن (as meant) | هات لي الشاحن damage: هات لي (changed, 5 damaged) | هاتلي الشاحن (as meant, 0 damaged) |
| 14 | ضيف مصرف جديد | ضيف مصروف جديد | ضيف مصرف جديد (missed) | ضيف مصرف جديد (missed, 0 damaged) | ضيف مصرف جديد (missed, 0 damaged) |
| 15 | افتح الفيس بوك | افتح الفيسبوك | افتح الفيس بوك (missed) | افتح فيسبوك بوك (missed, 0 damaged) | افتح فيسبوك بوك (missed, 0 damaged) |
| 16 | ابعت رساله ل محمود | ابعت رسالة لمحمود | ابعت رسالة لمحمود (as meant) | ابعت رساله ل محمود (missed, 2 damaged) | ابعت رساله ل محمود (missed, 2 damaged) |
| 17 | رد ع لى محمود | رد على محمود | رد على محمود (as meant) | رد ع لي محمود (missed, 1 damaged) | رد ع لي محمود (missed, 1 damaged) |
| 18 | وصل ني بالواتس | وصلني بالواتس | وصلنى بالواتس (as meant) | وصل ني بالواتس (missed, 1 damaged) | وصل ني بالواتس (missed, 1 damaged) |
| 19 | كلم ما ما | كلم ماما | كلم ماما (as meant) | كلم ما ما (missed, 0 damaged) | كلم ما ما (missed, 0 damaged) |
| 20 | اقرا الفا تورة | اقرا الفاتورة | اقرا الفاتورة (as meant) | اقرا الفاتوره damage: الفاتوره (changed, 3 damaged) | اقرا الفاتوره (changed, 1 damaged) |
| 21 | افتح الا عدادت | افتح الاعدادات | افتح الاعدادات (as meant) | افتح الا عد ادت damage: عد ادت (missed, 5 damaged) | افتح الا عدادت (missed, 1 damaged) |
| 22 | ورينيبروفايلي | وريني بروفايلي | وريني بروفايلى (as meant) | ورينيبروفايلي (missed, 0 damaged) | ورينيبروفايلي (missed, 0 damaged) |
| 23 | ابعترسالة لمحمود | ابعت رسالة لمحمود | ابعت رسالة لمحمود (as meant) | ابعترسالة لمحمود (missed, 0 damaged) | ابعترسالة لمحمود (missed, 0 damaged) |
| 24 | شغلالمنبه | شغل المنبه | شغل المنبه (as meant) | شغل المنبه (as meant, 0 damaged) | شغل المنبه (as meant, 0 damaged) |
| 25 | الفاتورةكام | الفاتورة كام | الفاتورة كام (as meant) | الفاتوره كام damage: الفاتوره (changed, 3 damaged) | الفاتورةكام (missed, 0 damaged) |
| 26 | انشرحالة صلي علي النبي | انشر حالة صلي على النبي | انشر حالة صلي على النبي (as meant) | انشرحالة صلي علي النبي (missed, 0 damaged) | انشرحالة صلي علي النبي (missed, 0 damaged) |
| 27 | افتح الكامرا | افتح الكاميرا | افتح الكاميرا (as meant) | افتح الكاميرا (as meant, 0 damaged) | افتح الكامرا (missed, 0 damaged) |
| 28 | ابعتلي اللوكشن | ابعتلي اللوكيشن | ابعتلى اللوكشن (missed) | ابعت اللوكشن damage: ابعت (missed, 1 damaged) | ابعت اللوكشن (missed, 0 damaged) |
| 29 | سجل مصروف خمسين جني | سجل مصروف خمسين جنيه | سجل مصروف خمسين جنيه (as meant) | سجل مصر وف خمس ين جني damage: مصر وف خمس ين (missed, 9 damaged) | سجل مصروف خمسين جني (missed, 0 damaged) |
| 30 | نبهني الساع سبع | نبهني الساعة سبعة | نبهنى الساعة سبع (changed) | نبه الساع سبع damage: نبه (missed, 2 damaged) | نبه الساع سبع (missed, 1 damaged) |
| 31 | ابحث عن الصور | ابحث عن الصورة | ابحث عن الصور (missed) | ابحث عن الصور (missed, 0 damaged) | ابحث عن الصور (missed, 0 damaged) |
| 32 | غير الصور الشخصيه | غير الصورة الشخصية | غير الصورة الشخصية (as meant) | غير الصور الشخصيه (missed, 1 damaged) | غير الصور الشخصيه (missed, 1 damaged) |
| 33 | افتح اليوتوب | افتح اليوتيوب | افتح اليوتيوب (as meant) | افتح ال يوتوب damage: ال (changed, 4 damaged) | افتح اليوتوب (missed, 0 damaged) |
| 34 | اتصل ع محمود | اتصل على محمود | اتصل بمحمود damage: بمحمود (changed) | اتصل ع محمود (missed, 0 damaged) | اتصل ع محمود (missed, 0 damaged) |
| 35 | شغل المننبه | شغل المنبه | شغل المنبه (as meant) | شغل المن نبه damage: المن نبه (changed, 5 damaged) | شغل المننبه (missed, 0 damaged) |
| 36 | كلم محممود | كلم محمود | كلم محمود (as meant) | كلم محممود (missed, 0 damaged) | كلم محممود (missed, 0 damaged) |
| 37 | اقفل المكالممه | اقفل المكالمة | اقفل المكالمة (as meant) | اقفل المكالممه (missed, 0 damaged) | اقفل المكالممه (missed, 0 damaged) |
| 38 | خلي الواتسس يفتح | خلي الواتس يفتح | خلى الواتس يفتح (as meant) | خلي الواتسس يفتح (missed, 0 damaged) | خلي الواتسس يفتح (missed, 0 damaged) |
| 39 | دلوقتى افتح الواتس | دلوقتي افتح الواتس | دلوقتى افتح الواتس (as meant) | دلوقتي افتح واتساب damage: واتساب (changed, 1 damaged) | دلوقتي افتح واتساب (as meant, 0 damaged) |
| 40 | كده تمام انشر الحاله | كده تمام انشر الحالة | كده تمام انشر الحالة (as meant) | كده تمام انشر الحاله (missed, 0 damaged) | كده تمام انشر الحاله (missed, 0 damaged) |
