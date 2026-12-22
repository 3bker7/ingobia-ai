# الكوربس: المِرور مقابل التليفون

الملفان: `/tmp/mirror-rows.tsv` (المِرور، `tools/PathHeld -rows`) و`/tmp/corpus-art5/corpus-out.tsv` (التليفون، `Measure.corpus` على محاكي أندرويد).

- صفوف المِرور: **1131**
- صفوف التليفون: **738**
- صفوف في الاتنين (الجدول بيتحسب عليهم بس): **691**
- المِرور بأحواضه اللي هو نفسه طبعها: **1040 صح / 35 اتسأل / 0 سكت / 0 غلط / 56 التليفون بيحكم**
- صفوف في المِرور ولسه ماتقاسوش على التليفون: **440**
- الكوربس كله: **1178 صف**، منها **47 مركبة** مش في جدول المِرور أصلًا (`PathHeld` بيتخطاها)
- صفوف على التليفون مش في المِرور: **47**

## نفس الصفوف: المِرور مقابل التليفون

| | قرأ صح | اتسأل | سكت | غلط | التليفون بيحكم |
|---|---|---|---|---|---|
| **المِرور** | 613 | 28 | 0 | 0 | 50 |
| **التليفون** | 337 | 118 | 183 | 3 | 50 |

على 691 صف: **280 صف الحكم فيه مختلف** بين الاتنين (غير صفوف التليفون بيحكم).

## بالعيلة

| العيلة | صفوف | المِرور صح | المِرور اتسأل | المِرور سكت | المِرور غلط | التليفون صح | التليفون اتسأل | التليفون سكت | التليفون غلط | التليفون بيحكم | مختلف |
|---|---|---|---|---|---|---|---|---|---|---|---|
| منبه | 118 | 114 | 4 | 0 | 0 | 70 | 2 | 46 | 0 | 0 | **48** |
| مواعيد | 77 | 69 | 8 | 0 | 0 | 35 | 8 | 34 | 0 | 0 | **34** |
| مؤقت | 10 | 10 | 0 | 0 | 0 | 3 | 2 | 5 | 0 | 0 | **7** |
| حساب | 2 | 2 | 0 | 0 | 0 | 1 | 0 | 1 | 0 | 0 | **1** |
| مكالمات | 63 | 33 | 4 | 0 | 0 | 32 | 5 | 0 | 0 | 26 | **1** |
| أسماء | 61 | 46 | 11 | 0 | 0 | 1 | 55 | 1 | 0 | 4 | **45** |
| باقي العائلات | 360 | 339 | 1 | 0 | 0 | 195 | 46 | 96 | 3 | 20 | **144** |

## بالنية

| النية | صفوف | المِرور صح | المِرور اتسأل | المِرور سكت | المِرور غلط | التليفون صح | التليفون اتسأل | التليفون سكت | التليفون غلط | مختلف |
|---|---|---|---|---|---|---|---|---|---|---|
| ASK | 110 | 108 | 0 | 0 | 0 | 66 | 0 | 41 | 1 | **42** |
| CALENDAR | 77 | 69 | 8 | 0 | 0 | 35 | 8 | 34 | 0 | **34** |
| NOTE | 71 | 71 | 0 | 0 | 0 | 44 | 18 | 9 | 0 | **27** |
| SEARCH | 70 | 70 | 0 | 0 | 0 | 47 | 0 | 23 | 0 | **23** |
| CALL | 63 | 33 | 4 | 0 | 0 | 32 | 5 | 0 | 0 | **1** |
| OPEN | 61 | 42 | 1 | 0 | 0 | 25 | 2 | 16 | 0 | **17** |
| SEND | 61 | 46 | 11 | 0 | 0 | 1 | 55 | 1 | 0 | **45** |
| REMIND | 60 | 60 | 0 | 0 | 0 | 32 | 2 | 26 | 0 | **28** |
| ALARM | 58 | 54 | 4 | 0 | 0 | 38 | 0 | 20 | 0 | **20** |
| CANNOT | 21 | 21 | 0 | 0 | 0 | 0 | 20 | 1 | 0 | **21** |
| STATUS | 21 | 21 | 0 | 0 | 0 | 13 | 2 | 6 | 0 | **8** |
| TIMER | 10 | 10 | 0 | 0 | 0 | 3 | 2 | 5 | 0 | **7** |
| VOLUME | 5 | 5 | 0 | 0 | 0 | 0 | 4 | 0 | 1 | **5** |
| CALC | 2 | 2 | 0 | 0 | 0 | 1 | 0 | 1 | 0 | **1** |
| TORCH | 1 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | **1** |

## الصفوف اللي الحكم فيها مختلف (280)

| سطر | نوع | المطلوب | المِرور | التليفون قرر | التليفون حكم | الجملة |
|---|---|---|---|---|---|---|
| 16 | ask | ASK | ASK (right) | NOTHING (none) | silent | احسب لي |
| 18 | ask | ASK | ASK (right) | OPEN (none) | silent | افتح البرنامج |
| 19 | ask | ASK | ASK (right) | OPEN (none) | silent | افتح برنامج |
| 20 | ask | ASK | ASK (right) | OPEN (none) | silent | افتح حاجة |
| 21 | ask | ASK | ASK (right) | NOTHING (none) | silent | اكتب حاجة |
| 23 | ask | ASK | ASK (right) | NOTHING (none) | silent | حط |
| 24 | ask | ASK | ASK (right) | NOTHING (none) | silent | حط مؤقت |
| 25 | ask | ASK | ASK (right) | NOTHING (none) | silent | دور على حاجة |
| 27 | ask | ASK | ASK (right) | NOTHING (none) | silent | سجل حاجة |
| 28 | ask | ASK | ASK (right) | NOTHING (none) | silent | شغل التطبيق |
| 29 | ask | ASK | ASK (right) | NOTHING (none) | silent | شغل حاجة |
| 30 | ask | ASK | ASK (right) | OPEN (done) | wrong | شغل حاجة من التطبيقات |
| 31 | ask | ASK | ASK (right) | NOTHING (none) | silent | فكرني في معاد |
| 33 | ask | ASK | ASK (right) | NOTHING (none) | silent | نبهني في ميعاد |
| 34 | ask | OPEN | OPEN (right) | ASK (asked) | asked | وريني |
| 35 | cannot | CANNOT | CANNOT (right) | ASK (none) | asked | ابعت رسالة على الايميل |
| 36 | cannot | CANNOT | CANNOT (right) | ASK (none) | asked | ابعت فلوس لحد |
| 37 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | احجز اوضة في فندق |
| 38 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | احجز تذكرة قطار |
| 39 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | احجز دكتور |
| 40 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | احجز عيادة |
| 41 | cannot | CANNOT | CANNOT (right) | ASK (none) | asked | ادفع الاشتراك |
| 42 | cannot | CANNOT | CANNOT (right) | ASK (none) | asked | ادفع القسط |
| 43 | cannot | CANNOT | CANNOT (right) | ASK (none) | asked | ادفع النت |
| 44 | cannot | CANNOT | CANNOT (right) | ASK (none) | asked | ادفع كهربا |
| 45 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | اسحب فلوس من الماكينة |
| 46 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | اشتري تليفون جديد |
| 47 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | اشتري من امازون |
| 48 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | اشتري هدية |
| 49 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | اشحن كارت الشحن |
| 50 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | اطلب اكل من بره |
| 51 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | اطلب تاكسي |
| 52 | cannot | CANNOT | CANNOT (right) | NOTHING (none) | silent | بعت طرد |
| 53 | cannot | CANNOT | CANNOT (right) | ASK (none) | asked | حول رصيد |
| 54 | cannot | CANNOT | CANNOT (right) | ASK (none) | asked | حول مبلغ لحد |
| 55 | cannot | CANNOT | CANNOT (right) | CANNOT (none) | asked | شغل التلفزيون |
| 103 | glued | ASK | ASK (right) | NOTHING (none) | silent | صحيلي الأحد الجاي بدل الساعة |
| 107 | glued | ALARM | ALARM (right) | NOTHING (none) | silent | صحيلي ١١ الظهر بدل الساعة |
| 110 | glued | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد السبت الصبح |
| 111 | glued | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد بعد ربع ساعة |
| 112 | glued | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد بعد يومين |
| 113 | glued | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد ١١ الظهر |
| 114 | glued | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد ٦ المغرب |
| 115 | glued | CALL | CALL (right) | ASK (none) | asked | رن عليهم |
| 116 | glued | NOTE | NOTE (right) | NOTHING (none) | silent | سجلها عندك احجز دكتور أسنان |
| 117 | glued | NOTE | NOTE (right) | NOTHING (none) | silent | سجلها عندك اشتري لبس |
| 118 | glued | NOTE | NOTE (right) | NOTHING (none) | silent | سجلها عندك اشحن الكارت |
| 120 | glued | NOTE | NOTE (right) | NOTHING (none) | silent | سجلها عندك روح الدرس |
| 121 | glued | NOTE | NOTE (right) | REFUSED (none) | asked | سجلها عندك زور عمتي |
| 136 | glued | SEARCH | SEARCH (right) | NOTHING (none) | silent | ابحثلي في يوتيوب عن كهربائي |
| 137 | glued | SEARCH | SEARCH (right) | NOTHING (none) | silent | ابحثلي في يوتيوب عن مكتبة |
| 142 | glued | SEARCH | SEARCH (right) | NOTHING (none) | silent | دورلي في جوجل على كهربائي |
| 143 | glued | SEARCH | SEARCH (right) | NOTHING (none) | silent | دورلي في جوجل على مكتبة |
| 149 | lead | ALARM | ALARM (right) | NOTHING (none) | silent | معلش عايز أصحى السبت الصبح |
| 151 | lead | CALC | CALC (right) | NOTHING (none) | silent | معلش احسبلي ٤ على ٤ |
| 152 | lead | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | خلاص حط موعد السبت الصبح |
| 153 | lead | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | معلش عايز أضيف موعد السبت الصبح |
| 160 | lead | OPEN | OPEN (right) | NOTHING (none) | silent | معلش ادخل الواتساب بسرعة |
| 163 | lead | REMIND | REMIND (right) | NOTHING (none) | silent | معلش محتاج تفكرني السبت الصبح |
| 164 | lead | SEARCH | SEARCH (right) | NOTHING (none) | silent | خلاص ابحث عن فطار من فضلك |
| 166 | lead | SEARCH | SEARCH (right) | NOTHING (none) | silent | معلش محتاج أبحث عن فطار |
| 168 | lead | SEND | SEND (right) | NOTHING (none) | silent | خلاص ممكن تبعت لـهدير رسالة |
| 172 | lead | TIMER | TIMER (right) | NOTHING (none) | silent | معلش عايز مؤقت ٤ دقيقة |
| 173 | lead | TORCH | TORCH (right) | OPEN (done) | wrong | معلش طفي الفلاش |
| 174 | lead | VOLUME | VOLUME (right) | OPEN (done) | wrong | خلاص خلي الصوت واطي |
| 179 | long | ALARM | ALARM (right) | NOTHING (none) | silent | أنا عايز تصحيني بعد ربع ساعة لو ينفع |
| 180 | long | ALARM | ALARM (right) | NOTHING (none) | silent | أنا عايز تصحيني بعد ربع ساعة من فضلك |
| 188 | long | ALARM | ALARM (right) | NOTHING (none) | silent | تقدر تصحيني بعد ربع ساعة لو ينفع |
| 189 | long | ALARM | ALARM (right) | NOTHING (none) | silent | تقدر تصحيني بعد ربع ساعة من فضلك |
| 190 | long | ALARM | ALARM (right) | NOTHING (none) | silent | تقدر تصحيني ٦ المغرب عشان مش هعرف أفتكر |
| 197 | long | ALARM | ALARM (right) | NOTHING (none) | silent | محتاج تصحيني بعد ربع ساعة لو ينفع |
| 198 | long | ALARM | ALARM (right) | NOTHING (none) | silent | محتاج تصحيني بعد ربع ساعة من فضلك |
| 199 | long | ALARM | ALARM (right) | NOTHING (none) | silent | محتاج تصحيني ٦ المغرب عشان مش هعرف أفتكر |
| 206 | long | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | أنا عايز تحط موعد بعد ربع ساعة لو ينفع |
| 207 | long | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | أنا عايز تحط موعد بعد ربع ساعة من فضلك |
| 215 | long | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | تقدر تحط موعد بعد ربع ساعة لو ينفع |
| 216 | long | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | تقدر تحط موعد بعد ربع ساعة من فضلك |
| 224 | long | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | محتاج تحط موعد بعد ربع ساعة لو ينفع |
| 225 | long | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | محتاج تحط موعد بعد ربع ساعة من فضلك |
| 262 | long | NOTE | NOTE (right) | REFUSED (none) | asked | أنا عايز تسجل زور عمتي بعد ما أرجع |
| 263 | long | NOTE | NOTE (right) | REFUSED (none) | asked | أنا عايز تسجل زور عمتي بكرة الصبح |
| 264 | long | NOTE | NOTE (right) | REFUSED (none) | asked | أنا عايز تسجل زور عمتي حالا لو ينفع |
| 271 | long | NOTE | NOTE (right) | REFUSED (none) | asked | تقدر تسجل زور عمتي بعد ما أرجع |
| 272 | long | NOTE | NOTE (right) | REFUSED (none) | asked | تقدر تسجل زور عمتي بكرة الصبح |
| 273 | long | NOTE | NOTE (right) | REFUSED (none) | asked | تقدر تسجل زور عمتي حالا لو ينفع |
| 280 | long | NOTE | NOTE (right) | REFUSED (none) | asked | محتاج تسجل زور عمتي بعد ما أرجع |
| 281 | long | NOTE | NOTE (right) | REFUSED (none) | asked | محتاج تسجل زور عمتي بكرة الصبح |
| 282 | long | NOTE | NOTE (right) | REFUSED (none) | asked | محتاج تسجل زور عمتي حالا لو ينفع |
| 283 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تشغل الفيسبوك بعد ما أرجع |
| 284 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تشغل الفيسبوك بكرة الصبح |
| 285 | long | OPEN | OPEN (right) | NOTHING (none) | silent | أنا عايز تشغل الفيسبوك حالا لو ينفع |
| 286 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تشغل الواتساب بعد ما أرجع |
| 287 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تشغل الواتساب بكرة الصبح |
| 288 | long | OPEN | OPEN (right) | NOTHING (none) | silent | أنا عايز تشغل الواتساب حالا لو ينفع |
| 289 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تشغل واتساب بزنس بعد ما أرجع |
| 290 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تشغل واتساب بزنس بكرة الصبح |
| 291 | long | OPEN | OPEN (right) | NOTHING (none) | silent | أنا عايز تشغل واتساب بزنس حالا لو ينفع |
| 292 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تشغل الفيسبوك بعد ما أرجع |
| 293 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تشغل الفيسبوك بكرة الصبح |
| 295 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تشغل الواتساب بعد ما أرجع |
| 296 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تشغل الواتساب بكرة الصبح |
| 298 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تشغل واتساب بزنس بعد ما أرجع |
| 299 | long | ASK | ASK (right) | NOTHING (none) | silent | تقدر تشغل واتساب بزنس بكرة الصبح |
| 301 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تشغل الفيسبوك بعد ما أرجع |
| 302 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تشغل الفيسبوك بكرة الصبح |
| 304 | long | ASK | ASK (right) | NOTHING (timeout) | silent | محتاج تشغل الواتساب بعد ما أرجع |
| 305 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تشغل الواتساب بكرة الصبح |
| 306 | long | OPEN | OPEN (right) | NOTHING (timeout) | silent | محتاج تشغل الواتساب حالا لو ينفع |
| 307 | long | ASK | ASK (right) | NOTHING (none) | silent | محتاج تشغل واتساب بزنس بعد ما أرجع |
| 308 | long | ASK | ASK (right) | NOTHING (timeout) | silent | محتاج تشغل واتساب بزنس بكرة الصبح |
| 309 | long | OPEN | OPEN (right) | NOTHING (none) | silent | محتاج تشغل واتساب بزنس حالا لو ينفع |
| 310 | long | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تذكرني الأحد الجاي عشان مش هعرف أفتكر |
| 311 | long | ASK | ASK (right) | NOTHING (timeout) | silent | أنا عايز تذكرني الأحد الجاي لو ينفع |
| 313 | long | REMIND | REMIND (right) | NOTHING (none) | silent | أنا عايز تذكرني بعد ربع ساعة عشان مش هعرف أفتكر |
| 314 | long | REMIND | REMIND (right) | NOTHING (none) | silent | أنا عايز تذكرني بعد ربع ساعة لو ينفع |
| 315 | long | REMIND | REMIND (right) | NOTHING (none) | silent | أنا عايز تذكرني بعد ربع ساعة من فضلك |
| 322 | long | REMIND | REMIND (right) | NOTHING (none) | silent | تقدر تذكرني بعد ربع ساعة عشان مش هعرف أفتكر |
| 323 | long | REMIND | REMIND (right) | NOTHING (none) | silent | تقدر تذكرني بعد ربع ساعة لو ينفع |
| 324 | long | REMIND | REMIND (right) | NOTHING (none) | silent | تقدر تذكرني بعد ربع ساعة من فضلك |
| 331 | long | REMIND | REMIND (right) | NOTHING (none) | silent | محتاج تذكرني بعد ربع ساعة عشان مش هعرف أفتكر |
| 332 | long | REMIND | REMIND (right) | NOTHING (none) | silent | محتاج تذكرني بعد ربع ساعة لو ينفع |
| 333 | long | REMIND | REMIND (right) | NOTHING (none) | silent | محتاج تذكرني بعد ربع ساعة من فضلك |
| 363 | long | SEARCH | SEARCH (right) | NOTHING (none) | silent | محتاج تبحث عن فطار حالا لو ينفع |
| 364 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـطارق اني جاي بعد ما أرجع |
| 365 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـطارق اني جاي بكرة الصبح |
| 366 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـطارق اني جاي حالا لو ينفع |
| 367 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـنور اني جاي بعد ما أرجع |
| 368 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـنور اني جاي بكرة الصبح |
| 369 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـنور اني جاي حالا لو ينفع |
| 370 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـهدير اني جاي بعد ما أرجع |
| 371 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـهدير اني جاي بكرة الصبح |
| 372 | long | SEND | SEND (right) | ASK (none) | asked | أنا عايز تقول لـهدير اني جاي حالا لو ينفع |
| 373 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـطارق اني جاي بعد ما أرجع |
| 374 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـطارق اني جاي بكرة الصبح |
| 375 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـطارق اني جاي حالا لو ينفع |
| 376 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـنور اني جاي بعد ما أرجع |
| 377 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـنور اني جاي بكرة الصبح |
| 378 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـنور اني جاي حالا لو ينفع |
| 379 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـهدير اني جاي بعد ما أرجع |
| 380 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـهدير اني جاي بكرة الصبح |
| 381 | long | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـهدير اني جاي حالا لو ينفع |
| 382 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـطارق اني جاي بعد ما أرجع |
| 383 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـطارق اني جاي بكرة الصبح |
| 384 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـطارق اني جاي حالا لو ينفع |
| 385 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـنور اني جاي بعد ما أرجع |
| 386 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـنور اني جاي بكرة الصبح |
| 387 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـنور اني جاي حالا لو ينفع |
| 388 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـهدير اني جاي بعد ما أرجع |
| 389 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـهدير اني جاي بكرة الصبح |
| 390 | long | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـهدير اني جاي حالا لو ينفع |
| 392 | mangled_double | ALARM | ALARM (right) | NOTHING (none) | silent | الممنبه ١١ الظهر |
| 395 | mangled_double | ALARM | ASK (asked) | NOTHING (none) | silent | حط منبه الأححد الجاي |
| 396 | mangled_double | ASK | ASK (right) | NOTHING (none) | silent | صحيلي الأحد الجاي بدل السساعة |
| 398 | mangled_double | ALARM | ALARM (right) | NOTHING (none) | silent | عايز أصحى السسبت الصبح |
| 401 | mangled_double | CALENDAR | CALENDAR (right) | NOWAKE (none) | silent | أنا عاايز تحط موعد بعد ربع ساعة من فضلك |
| 408 | mangled_double | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حط موعد ١١ الظظهر |
| 409 | mangled_double | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد اللسبت الصبح |
| 410 | mangled_double | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد ٦ اللمغرب |
| 411 | mangled_double | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | عايز أضيف موعد السببت الصبح |
| 412 | mangled_double | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | محتااج تحط موعد بعد ربع ساعة لو ينفع |
| 424 | mangled_double | NOTE | NOTE (right) | REFUSED (none) | asked | أنا عاايز تسجل زور عمتي بعد ما أرجع |
| 427 | mangled_double | NOTE | NOTE (right) | REFUSED (none) | asked | أنا عايز تسجل زور عمتي بكرة الصصبح |
| 430 | mangled_double | NOTE | NOTE (right) | NOTHING (none) | silent | ضيف ملاححظة احجز دكتور أسنان |
| 434 | mangled_double | ASK | ASK (right) | NOTHING (none) | silent | أنا عايز تشغل اللفيسبوك بكرة الصبح |
| 437 | mangled_double | OPEN | OPEN (right) | NOTHING (none) | silent | ادخل فييسبوك لايت بسرعة |
| 445 | mangled_double | OPEN | OPEN (right) | NOTHING (none) | silent | وريني الانستتجرام |
| 446 | mangled_double | OPEN | OPEN (right) | NOTHING (none) | silent | وريني الففيسبوك |
| 447 | mangled_double | REMIND | REMIND (right) | NOTHING (none) | silent | أنا عايز تذكرنني بعد ربع ساعة عشان مش هعرف أفتكر |
| 451 | mangled_double | REMIND | REMIND (right) | NOTHING (none) | silent | تقدر تذكررني بعد ربع ساعة من فضلك |
| 454 | mangled_double | REMIND | REMIND (right) | ASK (asked) | asked | تقدر تذككرني ٦ المغرب عشان مش هعرف أفتكر |
| 455 | mangled_double | REMIND | REMIND (right) | NOTHING (none) | silent | ذكرني ٦ اللمغرب |
| 456 | mangled_double | REMIND | REMIND (right) | NOTHING (none) | silent | محتاج تذكرنني بعد ربع ساعة لو ينفع |
| 458 | mangled_double | REMIND | REMIND (right) | NOTHING (none) | silent | محتاج تفككرني بعد يومين |
| 459 | mangled_double | SEARCH | SEARCH (right) | NOTHING (none) | silent | ابحثثلي في يوتيوب عن حلاق |
| 460 | mangled_double | SEARCH | SEARCH (right) | NOTHING (none) | silent | ابحثثلي في يوتيوب عن سباك |
| 464 | mangled_double | SEARCH | SEARCH (right) | NOTHING (none) | silent | دورللي في جوجل على فطار |
| 465 | mangled_double | SEARCH | SEARCH (right) | NOTHING (none) | silent | دورلي في جوجل على كهرربائي |
| 466 | mangled_double | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـطاررق اني جاي بعد ما أرجع |
| 467 | mangled_double | SEND | SEND (right) | ASK (none) | asked | تقدر تقول لـطاررق اني جاي حالا لو ينفع |
| 470 | mangled_double | SEND | SEND (right) | ASK (none) | asked | قول لـببنتي ان الموعد اتأجل |
| 471 | mangled_double | SEND | SEND (right) | ASK (none) | asked | قول لـههدير ان الموعد اتأجل |
| 472 | mangled_double | SEND | SEND (right) | ASK (none) | asked | محتاج تقول لـطاررق اني جاي بعد ما أرجع |
| 473 | mangled_double | STATUS | STATUS (right) | NOTHING (none) | silent | انززل حالة تصبح على خير |
| 476 | mangled_double | STATUS | STATUS (right) | NOTHING (asked) | asked | اننزل حالة صباح الفل |
| 478 | mangled_double | TIMER | TIMER (right) | NOTHING (asked) | asked | عايز مؤقت ٤ دقييقة |
| 480 | mangled_double | VOLUME | VOLUME (right) | ASK (none) | asked | نزل اللصوت |
| 483 | mangled_drop | ALARM | ALARM (right) | NOTHING (none) | silent | المنه ١١ الظهر |
| 485 | mangled_drop | ALARM | ASK (asked) | NOTHING (none) | silent | حط منبه الأد الجاي |
| 486 | mangled_drop | ASK | ASK (right) | NOTHING (none) | silent | صحيلي الأحد الجاي بدل اساعة |
| 494 | mangled_drop | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | أنا عيز تحط موعد بعد ربع ساعة من فضلك |
| 498 | mangled_drop | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حط موعد ١١ الهر |
| 499 | mangled_drop | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد البت الصبح |
| 500 | mangled_drop | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | حطلي موعد ٦ امغرب |
| 501 | mangled_drop | CALENDAR | CALENDAR (right) | NOTHING (none) | silent | عايز أضيف موعد اسبت الصبح |
| 516 | mangled_drop | NOTE | NOTE (right) | REFUSED (none) | asked | أنا عايز تسجل زور عمتي بكرة البح |
| 517 | mangled_drop | NOTE | NOTE (right) | REFUSED (none) | asked | أنا عيز تسجل زور عمتي بعد ما أرجع |
| 520 | mangled_drop | NOTE | NOTE (right) | NOTHING (none) | silent | ضيف ملاحة احجز دكتور أسنان |
| 527 | mangled_drop | OPEN | OPEN (right) | NOTHING (none) | silent | ادخل فيبوك لايت بسرعة |
| 536 | mangled_drop | OPEN | OPEN (right) | NOTHING (none) | silent | وريني الفيبوك |
| 537 | mangled_drop | REMIND | REMIND (right) | NOTHING (none) | silent | أنا عايز تذرني بعد ربع ساعة عشان مش هعرف أفتكر |
| … | | | | | | 80 كمان |

