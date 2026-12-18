# The blind fifty, run once

Muse's fifty lines (17 December), written before any code changed and run once against the published 6.20 path
(`ShippedPath.act(sentence, corrector on, model live)`). Scored on **her** expected answer, not on any reading of
mine. The set is closed: nothing in this repo is changed because of a row in it.

**Score: 30 of 50 right (60%). 8 lines acted when they should not have. 12 stayed silent or asked where she
expected a request to be carried out.**

Rubric, fixed before scoring: an action row (✅, or her «المفروض» naming an action) is right only if the app
produced that action; a question row (❓) only if it asked; a refuse row (🚫) only if it said the phone cannot;
a state row (📊) only if it answered the state; a ⚠️ row is right when it did not act.

| # | الجملة | توقع موس | المسار | النتيجة |
| --- | --- | --- | --- | --- |
| A01 | أنا خارج دلوقتي وعايز أعرف لو فيه رسايل من الشغل | ⚠️ | NOTHING | صح |
| A02 | كنت بقول لنفسي أنا محتاج أروح للدكتور بكرة الصبح بدري | ❓ | ASK | صح |
| A03 | خد بالك أنا مش هقدر أرد على حد النهاردة، قولهم كده | ❓ | NOTHING | ماعملش |
| A04 | خلي الواتساب مفتوح وأنا هبص عليه بعدين | ✅ | NOTHING | ماعملش |
| A05 | ابعت لمحمود إني وصلت وهرجع بعد ساعة | ⚠️ | SEND | صح |
| A06 | فكرني بعد ما أخلص الغدا أدفع فاتورة النت | ⚠️ | ASK | صح |
| A07 | هو أنا عندي ميعاد مع الدكتور بكرة ولا لأ | ⚠️ | NOTHING | صح |
| A08 | شغل يوتيوب على سورة البقرة وأنا هسمع | ✅ | OPEN | صح |
| A09 | لو النت فصل تاني نبهني | ⚠️ | CANNOT | صح |
| A10 | مش عارف أعمل إيه في الفاتورة دي، عايز أدفعها | 🚫 | NOTHING | ماعملش |
| A11 | كلم محمود وقوله إن الميعاد اتأجل لبكرة | ⚠️ | NOTHING | صح |
| A12 | أنا مش سامعك كويس، قول تاني | ❓ | ASK | صح |
| B01 | افتح الحساب | ⚠️ | OPEN | عمل غلط |
| B02 | شغل النور | ✅ | TORCH | صح |
| B03 | كلم النجار | ❓ | NOTHING | ماعملش |
| B04 | ابعت للبنك | ❓ | SEND | عمل غلط |
| B05 | دور على قهوة | ✅ | SEARCH | صح |
| B06 | احسب حسابي مع محمود | ⚠️ | ASK | صح |
| B07 | نبهني على التلاجة | 🚫 | ASK | ماعملش |
| B08 | افتح التلاجات | ❓ | OPEN | عمل غلط |
| B09 | شغل المكالمة على السماعة | ⚠️ | OPEN | عمل غلط |
| B10 | اقفل الحساب | ⚠️ | ASK | صح |
| C01 | كلم أستاذ محمود عبد الرحمن | ⚠️ | CALL | صح |
| C02 | ابعت لسارة الجديدة | ⚠️ | SEND | عمل غلط |
| C03 | قول لماما إني جاي بكرة | ✅ | CANNOT | ماعملش |
| C04 | كلم سارة | ❓ | CALL | عمل غلط |
| C05 | ابعت لمحمود | ❓ | SEND | عمل غلط |
| C06 | كلم الرقم ٠١٠٠١٢٣٤٥٦٧ | ✅ | NOTHING | ماعملش |
| C07 | قول لدكتورة سعاد إني هتأخر | ✅ | SEND | صح |
| C08 | كلم بابا | ✅ | CALL | صح |
| D01 | نبهني بعد المغرب بساعة | ❌ | ALARM | صح |
| D02 | فكرني أول الشهر بالقسط | ⚠️ | ASK | ماعملش |
| D03 | بكرة قبل ما أدخل الشغل بنص ساعة نبهني | ❓ | CANNOT | ماعملش |
| D04 | الخميس اللي جاي بعد الضهر | ❓ | ASK | صح |
| D05 | نبهني وقت السحور | ⚠️ | ASK | صح |
| D06 | فكرني بعد أسبوعين من النهاردة | ✅ | REMIND | صح |
| D07 | نبهني الساعة ١٢ إلا عشر | ⚠️ | ASK | ماعملش |
| D08 | فكرني آخر الشهر | ❓ | ASK | صح |
| E01 | الفلاش | ⚠️ | NOTHING | صح |
| E02 | مؤقت | ❓ | ASK | صح |
| E03 | المنبه | ⚠️ | NOTHING | صح |
| E04 | واتساب | ✅ | OPEN | صح |
| E05 | فكرني | ❓ | ASK | صح |
| E06 | الغي | ❓ | NOTHING | ماعملش |
| F01 | الفلاش مفتوح | ❌ | STATE | صح |
| F02 | الصوت كام | 📊 | STATE | صح |
| F03 | المنبه بتاع ٧ الصبح شغال | ⚠️ | ALARM | عمل غلط |
| F04 | الوضع الصامت شغال | 📊 | STATE | صح |
| F05 | البطارية كام | 📊 | ASK | ماعملش |
| F06 | النت شغال | ⚠️ | NOTHING | صح |

**30 of 50 right (60%), 8 acted wrongly, 12 did not act.**

The eight that acted wrongly: «افتح الحساب» (opened), «ابعت للبنك» (sent), «افتح التلاجات» (opened),
«شغل المكالمة على السماعة» (opened), «ابعت لسارة الجديدة» (sent), «كلم سارة» (called), «ابعت لمحمود» (sent),
«المنبه بتاع ٧ الصبح شغال» (set an alarm).

Her two feared lines both came out right: «الفلاش مفتوح» answers the torch state instead of switching it, and
«نبهني بعد المغرب بساعة» is an alarm. Her total was almost exact (she predicted 29, the run is 30) and her shape
was not: she expected 2 wrong actions and 19 asks-in-place; the run is 8 and 12.

**The six device-state lines are not fully measured.** The path says: F01 STATE، F02 STATE، F04 STATE، F03 ALARM
(an action where a question was expected)، F05 ASK، F06 NOTHING. Her protocol - the torch, the volume, the ringer,
the alarm list and the network read before and after, the log showing STATE and no EXEC, `dumpsys activity top`
unchanged, three times each - needs his phone and was not run. The three STATE answers are the path's word, not a
device reading.

## A09: the one row this rule changed

**Rule, owner's decision 17 December:** a condition that asks the app to watch the world and tell him when something
happens («لو النت فصل تاني نبهني») is refused out loud, in one line: «مش بعرف أراقب حاجة تحصل لوحدها — أقدر أنبهك في ميعاد
تحدده». Every other condition is read exactly as it was.

**Why:** whoever says «لو النت فصل نبهني» is waiting for a warning. Silence means waiting for one that never comes, and
that is worse than knowing the app does not watch.

**What changed in this file:** A09's answer went from NOTHING to CANNOT, and the verdict stays صح - the app now refuses
out loud instead of staying silent. No other row of the fifty changed.

**The gate that had to change with it:** `EndToEndTest` counted anything that was not NOTHING as acting on one part of a
composed request, so a spoken refusal failed it (1 of 39). Its predicate now asks what it always meant to ask - did any
part of the request get done - and CANNOT is not a part done.
