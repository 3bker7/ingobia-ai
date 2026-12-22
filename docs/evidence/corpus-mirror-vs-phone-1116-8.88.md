# الكوربس: المِرور مقابل التليفون

الملفان: `/tmp/mirror-rows-soft2.tsv` (المِرور، `tools/PathHeld -rows`) و`/tmp/phone-888-all.tsv` (التليفون، `Measure.corpus` على محاكي أندرويد).

- صفوف المِرور: **1131**
- صفوف التليفون: **1163**
- صفوف في الاتنين (الجدول بيتحسب عليهم بس): **1116**
- المِرور بأحواضه اللي هو نفسه طبعها: **1040 صح / 35 اتسأل / 0 سكت / 0 غلط / 56 التليفون بيحكم**
- صفوف في المِرور ولسه ماتقاسوش على التليفون: **15**
- الكوربس كله: **1178 صف**، منها **47 مركبة** مش في جدول المِرور أصلًا (`PathHeld` بيتخطاها)
- صفوف على التليفون مش في المِرور: **47**

## نفس الصفوف: المِرور مقابل التليفون

| | قرأ صح | اتسأل | سكت | غلط | التليفون بيحكم |
|---|---|---|---|---|---|
| **المِرور** | 1027 | 33 | 0 | 0 | 56 |
| **التليفون** | 752 | 193 | 80 | 35 | 56 |

على 1116 صف: **293 صف الحكم فيه مختلف** بين الاتنين (غير صفوف التليفون بيحكم).

## بالعيلة

| العيلة | صفوف | المِرور صح | المِرور اتسأل | المِرور سكت | المِرور غلط | التليفون صح | التليفون اتسأل | التليفون سكت | التليفون غلط | التليفون بيحكم | مختلف |
|---|---|---|---|---|---|---|---|---|---|---|---|
| منبه | 143 | 139 | 4 | 0 | 0 | 108 | 24 | 11 | 0 | 0 | **35** |
| مواعيد | 87 | 79 | 8 | 0 | 0 | 68 | 11 | 8 | 0 | 0 | **19** |
| مؤقت | 13 | 13 | 0 | 0 | 0 | 3 | 10 | 0 | 0 | 0 | **10** |
| حساب | 14 | 14 | 0 | 0 | 0 | 14 | 0 | 0 | 0 | 0 | **0** |
| مكالمات | 81 | 51 | 4 | 0 | 0 | 49 | 6 | 0 | 0 | 26 | **2** |
| أسماء | 79 | 58 | 11 | 0 | 0 | 7 | 62 | 0 | 0 | 10 | **51** |
| أقسام | 222 | 222 | 0 | 0 | 0 | 219 | 2 | 1 | 0 | 0 | **3** |
| باقي العائلات | 477 | 451 | 6 | 0 | 0 | 284 | 78 | 60 | 35 | 20 | **173** |

## بالنية

| النية | صفوف | المِرور صح | المِرور اتسأل | المِرور سكت | المِرور غلط | التليفون صح | التليفون اتسأل | التليفون سكت | التليفون غلط | مختلف |
|---|---|---|---|---|---|---|---|---|---|---|
| OPEN | 333 | 313 | 2 | 0 | 0 | 302 | 12 | 1 | 0 | **13** |
| ASK | 117 | 115 | 0 | 0 | 0 | 26 | 0 | 57 | 32 | **89** |
| SEARCH | 88 | 88 | 0 | 0 | 0 | 76 | 11 | 1 | 0 | **12** |
| CALENDAR | 87 | 79 | 8 | 0 | 0 | 68 | 11 | 8 | 0 | **19** |
| NOTE | 83 | 83 | 0 | 0 | 0 | 58 | 25 | 0 | 0 | **25** |
| CALL | 81 | 51 | 4 | 0 | 0 | 49 | 6 | 0 | 0 | **2** |
| SEND | 79 | 58 | 11 | 0 | 0 | 7 | 62 | 0 | 0 | **51** |
| ALARM | 73 | 69 | 4 | 0 | 0 | 63 | 6 | 4 | 0 | **10** |
| REMIND | 70 | 70 | 0 | 0 | 0 | 45 | 18 | 7 | 0 | **25** |
| STATUS | 31 | 31 | 0 | 0 | 0 | 23 | 8 | 0 | 0 | **8** |
| CANNOT | 21 | 21 | 0 | 0 | 0 | 0 | 20 | 0 | 1 | **21** |
| OTHER | 16 | 16 | 0 | 0 | 0 | 16 | 0 | 0 | 0 | **0** |
| CALC | 14 | 14 | 0 | 0 | 0 | 14 | 0 | 0 | 0 | **0** |
| TIMER | 13 | 13 | 0 | 0 | 0 | 3 | 10 | 0 | 0 | **10** |
| VOLUME | 7 | 5 | 2 | 0 | 0 | 1 | 4 | 2 | 0 | **6** |
| TORCH | 3 | 1 | 2 | 0 | 0 | 1 | 0 | 0 | 2 | **2** |

## الصفوف اللي الحكم فيها مختلف (293)

| سطر | نوع | المطلوب | المِرور | التليفون قرر | التليفون حكم | الجملة |
|---|---|---|---|---|---|---|
| 24 | ask | ASK | ASK (right) | NOTHING (none) | silent | حط مؤقت |
| 27 | ask | ASK | ASK (right) | NOTHING (none) | silent | سجل حاجة |
| 30 | ask | ASK | ASK (right) | OPEN (done) | wrong | شغل حاجة من التطبيقات |
| 31 | ask | ASK | ASK (right) | NOTHING (none) | silent | فكرني في معاد |
| 33 | ask | ASK | ASK (right) | NOTHING (none) | silent | نبهني في ميعاد |
| 34 | ask | OPEN | OPEN (right) | ASK (asked) | asked | وريني |
| 35 | cannot | CANNOT | CANNOT (right) | ASK (asked) | asked | ابعت رسالة على الايميل |
| 36 | cannot | CANNOT | CANNOT (right) | ASK (asked) | asked | ابعت فلوس لحد |
| 37 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | احجز اوضة في فندق |
| 38 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | احجز تذكرة قطار |
| 39 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | احجز دكتور |
| 40 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | احجز عيادة |
| 41 | cannot | CANNOT | CANNOT (right) | ASK (asked) | asked | ادفع الاشتراك |
| 42 | cannot | CANNOT | CANNOT (right) | ASK (asked) | asked | ادفع القسط |
| 43 | cannot | CANNOT | CANNOT (right) | ASK (asked) | asked | ادفع النت |
| 44 | cannot | CANNOT | CANNOT (right) | ASK (asked) | asked | ادفع كهربا |
| 45 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | اسحب فلوس من الماكينة |
| 46 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | اشتري تليفون جديد |
| 47 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | اشتري من امازون |
| 48 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | اشتري هدية |
| 49 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | اشحن كارت الشحن |
| 50 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | اطلب اكل من بره |
| 51 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | اطلب تاكسي |
| 52 | cannot | CANNOT | CANNOT (right) | SEND (done) | wrong | بعت طرد |
| 53 | cannot | CANNOT | CANNOT (right) | ASK (asked) | asked | حول رصيد |
| 54 | cannot | CANNOT | CANNOT (right) | ASK (asked) | asked | حول مبلغ لحد |
| 55 | cannot | CANNOT | CANNOT (right) | CANNOT (asked) | asked | شغل التلفزيون |
| 109 | glued | ASK | ASK (right) | NOTHING (none) | silent | حطلي موعد الأحد الجاي |
| 115 | glued | CALL | CALL (right) | ASK (asked) | asked | رن عليهم |
| 121 | glued | NOTE | NOTE (right) | REFUSED (asked) | asked | سجلها عندك زور عمتي |
| 168 | lead | SEND | SEND (right) | ASK (asked) | asked | خلاص ممكن تبعت لـهدير رسالة |
| 172 | lead | TIMER | TIMER (right) | ASK (asked) | asked | معلش عايز مؤقت ٤ دقيقة |
| 175 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تصحيني الأحد الجاي عشان مش هعرف أفتكر |
| 176 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تصحيني الأحد الجاي لو ينفع |
| 177 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تصحيني الأحد الجاي من فضلك |
| 184 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تصحيني الأحد الجاي عشان مش هعرف أفتكر |
| 185 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تصحيني الأحد الجاي لو ينفع |
| 186 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تصحيني الأحد الجاي من فضلك |
| 193 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تصحيني الأحد الجاي عشان مش هعرف أفتكر |
| 194 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تصحيني الأحد الجاي لو ينفع |
| 195 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تصحيني الأحد الجاي من فضلك |
| 202 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تحط موعد الأحد الجاي عشان مش هعرف أفتكر |
| 203 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تحط موعد الأحد الجاي لو ينفع |
| 204 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تحط موعد الأحد الجاي من فضلك |
| 206 | long | CALENDAR | CALENDAR (right) | ASK (asked) | asked | أنا عايز تحط موعد بعد ربع ساعة لو ينفع |
| 207 | long | CALENDAR | CALENDAR (right) | ASK (asked) | asked | أنا عايز تحط موعد بعد ربع ساعة من فضلك |
| 211 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تحط موعد الأحد الجاي عشان مش هعرف أفتكر |
| 212 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تحط موعد الأحد الجاي لو ينفع |
| 213 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تحط موعد الأحد الجاي من فضلك |
| 215 | long | CALENDAR | CALENDAR (right) | ASK (asked) | asked | تقدر تحط موعد بعد ربع ساعة لو ينفع |
| 216 | long | CALENDAR | CALENDAR (right) | ASK (asked) | asked | تقدر تحط موعد بعد ربع ساعة من فضلك |
| 220 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تحط موعد الأحد الجاي عشان مش هعرف أفتكر |
| 221 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تحط موعد الأحد الجاي لو ينفع |
| 222 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تحط موعد الأحد الجاي من فضلك |
| 224 | long | CALENDAR | CALENDAR (right) | ASK (asked) | asked | محتاج تحط موعد بعد ربع ساعة لو ينفع |
| 225 | long | CALENDAR | CALENDAR (right) | ASK (asked) | asked | محتاج تحط موعد بعد ربع ساعة من فضلك |
| 262 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | أنا عايز تسجل زور عمتي بعد ما أرجع |
| 263 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | أنا عايز تسجل زور عمتي بكرة الصبح |
| 264 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | أنا عايز تسجل زور عمتي حالا لو ينفع |
| 271 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | تقدر تسجل زور عمتي بعد ما أرجع |
| 272 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | تقدر تسجل زور عمتي بكرة الصبح |
| 273 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | تقدر تسجل زور عمتي حالا لو ينفع |
| 280 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | محتاج تسجل زور عمتي بعد ما أرجع |
| 281 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | محتاج تسجل زور عمتي بكرة الصبح |
| 282 | long | NOTE | NOTE (right) | REFUSED (asked) | asked | محتاج تسجل زور عمتي حالا لو ينفع |
| 283 | long | ASK | ASK (right) | OPEN (done) | wrong | أنا عايز تشغل الفيسبوك بعد ما أرجع |
| 284 | long | ASK | ASK (right) | OPEN (done) | wrong | أنا عايز تشغل الفيسبوك بكرة الصبح |
| 286 | long | ASK | ASK (right) | OPEN (done) | wrong | أنا عايز تشغل الواتساب بعد ما أرجع |
| 287 | long | ASK | ASK (right) | OPEN (done) | wrong | أنا عايز تشغل الواتساب بكرة الصبح |
| 289 | long | ASK | ASK (right) | OPEN (done) | wrong | أنا عايز تشغل واتساب بزنس بعد ما أرجع |
| 290 | long | ASK | ASK (right) | OPEN (done) | wrong | أنا عايز تشغل واتساب بزنس بكرة الصبح |
| 292 | long | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل الفيسبوك بعد ما أرجع |
| 293 | long | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل الفيسبوك بكرة الصبح |
| 295 | long | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل الواتساب بعد ما أرجع |
| 296 | long | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل الواتساب بكرة الصبح |
| 298 | long | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل واتساب بزنس بعد ما أرجع |
| 299 | long | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل واتساب بزنس بكرة الصبح |
| 301 | long | ASK | ASK (right) | OPEN (done) | wrong | محتاج تشغل الفيسبوك بعد ما أرجع |
| 302 | long | ASK | ASK (right) | OPEN (done) | wrong | محتاج تشغل الفيسبوك بكرة الصبح |
| 304 | long | ASK | ASK (right) | OPEN (done) | wrong | محتاج تشغل الواتساب بعد ما أرجع |
| 305 | long | ASK | ASK (right) | OPEN (done) | wrong | محتاج تشغل الواتساب بكرة الصبح |
| 307 | long | ASK | ASK (right) | OPEN (done) | wrong | محتاج تشغل واتساب بزنس بعد ما أرجع |
| 308 | long | ASK | ASK (right) | OPEN (done) | wrong | محتاج تشغل واتساب بزنس بكرة الصبح |
| 310 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تذكرني الأحد الجاي عشان مش هعرف أفتكر |
| 311 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تذكرني الأحد الجاي لو ينفع |
| 312 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تذكرني الأحد الجاي من فضلك |
| 313 | long | REMIND | REMIND (right) | ASK (asked) | asked | أنا عايز تذكرني بعد ربع ساعة عشان مش هعرف أفتكر |
| 314 | long | REMIND | REMIND (right) | ASK (asked) | asked | أنا عايز تذكرني بعد ربع ساعة لو ينفع |
| 315 | long | REMIND | REMIND (right) | ASK (asked) | asked | أنا عايز تذكرني بعد ربع ساعة من فضلك |
| 319 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تذكرني الأحد الجاي عشان مش هعرف أفتكر |
| 320 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تذكرني الأحد الجاي لو ينفع |
| 321 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تذكرني الأحد الجاي من فضلك |
| 322 | long | REMIND | REMIND (right) | ASK (asked) | asked | تقدر تذكرني بعد ربع ساعة عشان مش هعرف أفتكر |
| 323 | long | REMIND | REMIND (right) | ASK (asked) | asked | تقدر تذكرني بعد ربع ساعة لو ينفع |
| 324 | long | REMIND | REMIND (right) | ASK (asked) | asked | تقدر تذكرني بعد ربع ساعة من فضلك |
| 328 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تذكرني الأحد الجاي عشان مش هعرف أفتكر |
| 329 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تذكرني الأحد الجاي لو ينفع |
| 330 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تذكرني الأحد الجاي من فضلك |
| 331 | long | REMIND | REMIND (right) | ASK (asked) | asked | محتاج تذكرني بعد ربع ساعة عشان مش هعرف أفتكر |
| 332 | long | REMIND | REMIND (right) | ASK (asked) | asked | محتاج تذكرني بعد ربع ساعة لو ينفع |
| 333 | long | REMIND | REMIND (right) | ASK (asked) | asked | محتاج تذكرني بعد ربع ساعة من فضلك |
| 364 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـطارق اني جاي بعد ما أرجع |
| 365 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـطارق اني جاي بكرة الصبح |
| 366 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـطارق اني جاي حالا لو ينفع |
| 367 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـنور اني جاي بعد ما أرجع |
| 368 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـنور اني جاي بكرة الصبح |
| 369 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـنور اني جاي حالا لو ينفع |
| 370 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـهدير اني جاي بعد ما أرجع |
| 371 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـهدير اني جاي بكرة الصبح |
| 372 | long | SEND | SEND (right) | ASK (asked) | asked | أنا عايز تقول لـهدير اني جاي حالا لو ينفع |
| 373 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـطارق اني جاي بعد ما أرجع |
| 374 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـطارق اني جاي بكرة الصبح |
| 375 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـطارق اني جاي حالا لو ينفع |
| 376 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـنور اني جاي بعد ما أرجع |
| 377 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـنور اني جاي بكرة الصبح |
| 378 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـنور اني جاي حالا لو ينفع |
| 379 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـهدير اني جاي بعد ما أرجع |
| 380 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـهدير اني جاي بكرة الصبح |
| 381 | long | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـهدير اني جاي حالا لو ينفع |
| 382 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـطارق اني جاي بعد ما أرجع |
| 383 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـطارق اني جاي بكرة الصبح |
| 384 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـطارق اني جاي حالا لو ينفع |
| 385 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـنور اني جاي بعد ما أرجع |
| 386 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـنور اني جاي بكرة الصبح |
| 387 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـنور اني جاي حالا لو ينفع |
| 388 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـهدير اني جاي بعد ما أرجع |
| 389 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـهدير اني جاي بكرة الصبح |
| 390 | long | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـهدير اني جاي حالا لو ينفع |
| 392 | mangled_double | ALARM | ALARM (right) | ASK (asked) | asked | الممنبه ١١ الظهر |
| 395 | mangled_double | ALARM | ASK (asked) | NOTHING (none) | silent | حط منبه الأححد الجاي |
| 400 | mangled_double | ASK | ASK (right) | NOTHING (none) | silent | محتاج تصححيني الأحد الجاي من فضلك |
| 401 | mangled_double | CALENDAR | CALENDAR (right) | ASK (asked) | asked | أنا عاايز تحط موعد بعد ربع ساعة من فضلك |
| 402 | mangled_double | CALENDAR | ASK (asked) | NOTHING (none) | silent | أنا عايز تحط موعد الأححد الجاي من فضلك |
| 405 | mangled_double | CALENDAR | ASK (asked) | NOTHING (none) | silent | تقدر تحط موعد اللأحد الجاي من فضلك |
| 412 | mangled_double | CALENDAR | CALENDAR (right) | ASK (asked) | asked | محتااج تحط موعد بعد ربع ساعة لو ينفع |
| 414 | mangled_double | ASK | ASK (right) | NOTHING (none) | silent | مححتاج تحط موعد الأحد الجاي لو ينفع |
| 415 | mangled_double | ASK | ASK (right) | NOTHING (none) | silent | مححتاج تحط موعد الأحد الجاي من فضلك |
| 424 | mangled_double | NOTE | NOTE (right) | REFUSED (asked) | asked | أنا عاايز تسجل زور عمتي بعد ما أرجع |
| 427 | mangled_double | NOTE | NOTE (right) | REFUSED (asked) | asked | أنا عايز تسجل زور عمتي بكرة الصصبح |
| 430 | mangled_double | NOTE | NOTE (right) | ASK (asked) | asked | ضيف ملاححظة احجز دكتور أسنان |
| 435 | mangled_double | ASK | ASK (right) | OPEN (done) | wrong | أنا عايز تشغل الوااتساب بكرة الصبح |
| 440 | mangled_double | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل واتسااب بزنس بكرة الصبح |
| 441 | mangled_double | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل واتسساب بزنس بعد ما أرجع |
| 445 | mangled_double | OPEN | OPEN (right) | ASK (asked) | asked | وريني الانستتجرام |
| 446 | mangled_double | OPEN | OPEN (right) | ASK (asked) | asked | وريني الففيسبوك |
| 447 | mangled_double | REMIND | REMIND (right) | ASK (asked) | asked | أنا عايز تذكرنني بعد ربع ساعة عشان مش هعرف أفتكر |
| 450 | mangled_double | ASK | ASK (right) | NOTHING (none) | silent | تقدر تذكررني الأحد الجاي من فضلك |
| 451 | mangled_double | REMIND | REMIND (right) | NOWAKE (none) | silent | تقدر تذكررني بعد ربع ساعة من فضلك |
| 453 | mangled_double | ASK | ASK (right) | NOTHING (none) | silent | تقدر تذككرني الأحد الجاي عشان مش هعرف أفتكر |
| 454 | mangled_double | REMIND | REMIND (right) | ASK (asked) | asked | تقدر تذككرني ٦ المغرب عشان مش هعرف أفتكر |
| 456 | mangled_double | REMIND | REMIND (right) | ASK (asked) | asked | محتاج تذكرنني بعد ربع ساعة لو ينفع |
| 458 | mangled_double | REMIND | REMIND (right) | ASK (asked) | asked | محتاج تفككرني بعد يومين |
| 459 | mangled_double | SEARCH | SEARCH (right) | ASK (asked) | asked | ابحثثلي في يوتيوب عن حلاق |
| 460 | mangled_double | SEARCH | SEARCH (right) | ASK (asked) | asked | ابحثثلي في يوتيوب عن سباك |
| 464 | mangled_double | SEARCH | SEARCH (right) | ASK (asked) | asked | دورللي في جوجل على فطار |
| 466 | mangled_double | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـطاررق اني جاي بعد ما أرجع |
| 467 | mangled_double | SEND | SEND (right) | ASK (asked) | asked | تقدر تقول لـطاررق اني جاي حالا لو ينفع |
| 470 | mangled_double | SEND | SEND (right) | ASK (asked) | asked | قول لـببنتي ان الموعد اتأجل |
| 471 | mangled_double | SEND | SEND (right) | ASK (asked) | asked | قول لـههدير ان الموعد اتأجل |
| 472 | mangled_double | SEND | SEND (right) | ASK (asked) | asked | محتاج تقول لـطاررق اني جاي بعد ما أرجع |
| 473 | mangled_double | STATUS | STATUS (right) | ASK (asked) | asked | انززل حالة تصبح على خير |
| 476 | mangled_double | STATUS | STATUS (right) | ASK (asked) | asked | اننزل حالة صباح الفل |
| 478 | mangled_double | TIMER | TIMER (right) | ASK (asked) | asked | عايز مؤقت ٤ دقييقة |
| 480 | mangled_double | VOLUME | VOLUME (right) | ASK (asked) | asked | نزل اللصوت |
| 483 | mangled_drop | ALARM | ALARM (right) | ASK (asked) | asked | المنه ١١ الظهر |
| 485 | mangled_drop | ALARM | ASK (asked) | NOTHING (none) | silent | حط منبه الأد الجاي |
| 490 | mangled_drop | ASK | ASK (right) | NOTHING (none) | silent | محتاج تصيني الأحد الجاي من فضلك |
| 491 | mangled_drop | CALENDAR | ASK (asked) | NOTHING (none) | silent | أنا عايز تحط موعد الحد الجاي من فضلك |
| 494 | mangled_drop | CALENDAR | CALENDAR (right) | ASK (asked) | asked | أنا عيز تحط موعد بعد ربع ساعة من فضلك |
| 495 | mangled_drop | CALENDAR | ASK (asked) | NOTHING (none) | silent | تقدر تحط موعد الأد الجاي من فضلك |
| 502 | mangled_drop | ASK | ASK (right) | NOTHING (none) | silent | محاج تحط موعد الأحد الجاي لو ينفع |
| 505 | mangled_drop | ASK | ASK (right) | NOTHING (none) | silent | محتج تحط موعد الأحد الجاي من فضلك |
| 516 | mangled_drop | NOTE | NOTE (right) | REFUSED (asked) | asked | أنا عايز تسجل زور عمتي بكرة البح |
| 517 | mangled_drop | NOTE | NOTE (right) | REFUSED (asked) | asked | أنا عيز تسجل زور عمتي بعد ما أرجع |
| 520 | mangled_drop | NOTE | NOTE (right) | ASK (asked) | asked | ضيف ملاحة احجز دكتور أسنان |
| 524 | mangled_drop | ASK | ASK (right) | NOTHING (timeout) | silent | أنا عايز تشغل الفيبوك بكرة الصبح |
| 529 | mangled_drop | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل واتاب بزنس بكرة الصبح |
| 530 | mangled_drop | ASK | ASK (right) | OPEN (done) | wrong | تقدر تشغل وتساب بزنس بعد ما أرجع |
| 534 | mangled_drop | ASK | ASK (right) | OPEN (done) | wrong | محتاج تشغل الواساب بكرة الصبح |
| 536 | mangled_drop | OPEN | OPEN (right) | ASK (asked) | asked | وريني الفيبوك |
| 537 | mangled_drop | REMIND | REMIND (right) | ASK (asked) | asked | أنا عايز تذرني بعد ربع ساعة عشان مش هعرف أفتكر |
| 538 | mangled_drop | REMIND | REMIND (right) | ASK (asked) | asked | أنا عايز تذكني ٦ المغرب من فضلك |
| 539 | mangled_drop | ASK | ASK (right) | REMIND (done) | wrong | تقدر تذرني الأحد الجاي من فضلك |
| 540 | mangled_drop | REMIND | REMIND (right) | NOTHING (none) | silent | تقدر تذرني ٦ المغرب عشان مش هعرف أفتكر |
| 542 | mangled_drop | REMIND | REMIND (right) | NOWAKE (none) | silent | تقدر تذرني ٦ المغرب من فضلك |
| 543 | mangled_drop | ASK | ASK (right) | NOWAKE (none) | silent | تقدر تذكني الأحد الجاي عشان مش هعرف أفتكر |
| 545 | mangled_drop | REMIND | REMIND (right) | NOTHING (none) | silent | ذكرني ٦ المرب |
| 547 | mangled_drop | REMIND | REMIND (right) | NOTHING (none) | silent | محتاج تفكري بعد يومين |
| 549 | mangled_drop | SEARCH | SEARCH (right) | ASK (asked) | asked | ابحثي في يوتيوب عن حلاق |
| 553 | mangled_drop | SEARCH | SEARCH (right) | NOTHING (timeout) | silent | تقدر تبحث عن سباك بكرة البح |
| 555 | mangled_drop | SEARCH | SEARCH (right) | ASK (asked) | asked | دولي في جوجل على فطار |
| 560 | mangled_drop | SEND | SEND (right) | ASK (asked) | asked | قول لـنتي ان الموعد اتأجل |
| 561 | mangled_drop | SEND | SEND (right) | ASK (asked) | asked | قول لـهير ان الموعد اتأجل |
| 563 | mangled_drop | STATUS | STATUS (right) | ASK (asked) | asked | ازل حالة صباح الفل |
| 566 | mangled_drop | STATUS | STATUS (right) | ASK (asked) | asked | انل حالة تصبح على خير |
| 568 | mangled_drop | TIMER | TIMER (right) | ASK (asked) | asked | عايز مؤقت ٤ دقية |
| 569 | mangled_drop | TIMER | TIMER (right) | ASK (asked) | asked | عد تنالي ٤ دقايق |
| 570 | mangled_drop | VOLUME | VOLUME (right) | ASK (asked) | asked | نزل الوت |
| 572 | mangled_insert | ALARM | ALARM (right) | ASK (asked) | asked | اةلمنبه ١١ الظهر |
| 575 | mangled_insert | ALARM | ASK (asked) | NOTHING (none) | silent | حط منبه القأحد الجاي |
| … | | | | | | 93 كمان |

