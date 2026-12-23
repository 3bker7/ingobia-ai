# Device checks — waiting for one install, not open defects

Three things cannot be answered from the harness, because the harness has no contact book, no audio and no flash
(the same three holes as rule 16 in `docs/RULES.md`). They are not defects waiting for a fix; they are questions
waiting for a phone. Each one says what to do, what answer would mean what, and what would make it a defect.

## ١ — The eight damaged-name message rows

The rows: «عايز ابعت واتس لـطاررق / هديير / ارق / هدر / ططارق / هدغير / طـارق / هدري».
The harness says the parser takes the damaged spelling as the recipient and the contact book decides; it has no book,
so it answers «أبعت لمين؟». **On a phone with real contacts a damaged spelling could match somebody.**

What to do: on the phone, say one of them and stop before sending. The safe answers are «مين؟» or «مش لاقي …»; a
message that goes to a person he did not name is a defect, and the worst one in this list.

## ٢ — The first sentence after opening the app

Measured on the emulator: **30,351 ms** on the first row (against 26,632 and 26,117 on the two versions before it),
and the whole of it is one asset read — `Apps.prewarm` → `Apps.catalogue`, 22,424 of 22,426 ms, on a two-core
software-emulated disk. **Unmeasured on his phone.**

What to do: open the app fresh, say one sentence, and say whether it feels slow. If it does, the fix is a cheaper or
lazier catalogue (a smaller asset, or loading only what the sentence needs) — never the scheduler: two attempts at
scheduling have been measured and both bought nothing.

## ٣ — Audio

Every reading number is about text the harness fed the app. Nothing measures what the recogniser does with his voice,
and the app's whole first step is that. A reading number from the harness is not a claim about what he says.

## ٤ — سجل المكالمات

«في رنات؟» و«حد كلمني؟» و«قولي المكالمات» بقوا يروحوا لسجل المكالمات بدل ما يسألوا «تكلم مين؟» — **والقراءة دي
متجرّبتش على تليفون.** اللي اتقاس على المحاكي إن الجملة بتتقرا صح؛ اللي ما اتقاسش إن التطبيق بيلاقي السجل
فعلاً على شاشته: سامسونج وشاومي وأوبو بيسموه «المكالمات» أو «Recent» أو «Call log»، وفيه ناس بتحطه جوه تطبيق
التليفون مش على الشاشة الأولى.

What to do: افتح التطبيق على تليفونه، قول «في رنات؟»، وقول لي: (١) فتح سجل المكالمات ولا لأ، (٢) ولو فتح،
الشاشة اللي فتحت هي بتاعته ولا شاشة تانية. لو مافتحش، ابعتلي اسم الشاشة اللي بيفتحها لما يدوس على سجل
المكالمات بإيده — الاسم ده هو اللي هيتضاف للخريطة.

## ٥ — تسجيل صوتي في واتساب (**مش في النسخة اللي على تليفونه** — دي أسئلة البناء الجاي)

الاسكوپ في `docs/SCOPE-VOICE-NOTE.md`. الحاجات دي ماحدش هنا يقدر يقيسها، ومحتاجة تليفونه قبل ما نكتب سطر:

1. **ورقة المرفقات:** زرار المشبك فين، واسمه إيه، وأنهي مدخل («صوت» ولا «مستند») اللي بيقبل ملف OGG في نسخته.
2. **تاب التسجيل الصوتي** جوه ورقة المرفقات: موجود في نسخته ولا لأ.
3. **زرار المايك في خانة الكتابة**: ينفع يتشغّل من التطبيق ولا لأ.
4. **منتقي الملفات**: بيفتح ملف التطبيق على طول، وبيسميه إيه على الشاشة.
5. **إثبات الإرسال**: أنهي شكل على الشاشة معناه إن التسجيل طلع فعلاً (فقاعة مبعوتة بعلامة)، وينفع التطبيق يقراه.

لو (١) و(٣) و(٥) مفيش إجابة عليهم من تليفونه، التسجيل الصوتي مايتشغّلش بثقة، والرد الصح هو الرفض اللي التطبيق بيردّه دلوقتي.

**والأسماء اللي في الخريطة (قسم ٥ الجاي):** صفوف التلات برامج اتكتبت من معرفة عامة بواجهاتهم العربية وهي `unverified`،
وبتتأكد **من نفسه وهو بيستعمل التطبيق** كأثر جانبي — أول مرة يقول «افتح ستوري عمر على الانستجرام» ويوقف على شاشة
فيها الكلمة، الصف يبقى `verified`. **مفيش سؤال جديد عليه**، ومفيش صف بيتصرف قبل ما الشاشة تتقري.

**والمسجّل — خطوة واحدة بس على تليفونه:** يسجل مسار حقيقي في انستجرام (يفتح القصص، يدوس على ستوري عمر)، يقول «خلصت»،
يوافق على الحفظ، وبعدين يقول «افتح ستوري عمر على الانستجرام» ويتشوف: التطبيق مشي لوحده ووقف في المكان الصح ولا لأ.
دي الخطوة الوحيدة اللي ماحدش هنا يقدر يعملها.

## ٦. تنبيه القسط: الترتيب اللي بيضمن إنه يوصل (٢٣ ديسمبر)

main صحّح ترتيبه بنفسه: **العلامة تتكتب بعد الإشعار، مش قبله**. السبب: العلامة قبل النشر معناها إن موبايل مات في النص،
أو إشعارات مقفولة، أو أندرويد رفض — التنبيه **مايجيش أبدًا** والفلوس تتأخر وهو مش عارف ليه. مرة زيادة مزعجة،
ومرة ناقصة فلوس.

**وعلى أندرويد ١٣+ الإشعارات مقفولة افتراضيًا للتثبيت الجديد** لحد ما المستخدم يفتحها — يعني اللي بيثبت التطبيق جديد
عمره ما هيشوف تنبيه لحد ما يفعّلها. الكود بيفحص ده الأول ومابيكتبش علامة لو الإشعارات مقفولة، والشاشة بتقول له.

**التلات قياسات اللي محتاجة تليفونه (مفيش واحد فيهم اتعمل هنا):**
1. **تنبيه مستحق والإشعارات مقفولة:** لازم **مفيش علامة** تتكتب، والشاشة تقول «التنبيهات مقفولة»، والتنبيه يتقال تاني
   بعد ما يفتحها.
2. **بعد ما يفتح الإشعارات:** التنبيه بييجي فعلًا، والعلامة بتتكتب بعده بس.
3. **ريستارت بين التنبيه والعلامة:** التنبيه بيتقال تاني في الفحص اللي بعده (مش بيضيع).

**اللي متأكدين منه من غير تليفون:** الترتيب في الكود (الفحص ← النشر ← العلامة)، وإن النشر الفاشل مابيسيبتش علامة،
وإن الفحص بيعيد ظبط نفسه في `finally` وبعد الريستارت — كله متست في `DuesTest`.
