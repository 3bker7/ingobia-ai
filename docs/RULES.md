# قواعد الأمان — فعل بيأثر على حد تاني، وفعل بيغيّر التليفون

اتكتبت بأمر main، ٢٢ ديسمبر: «أي فعل بيأثر على حد تاني (إرسال، نشر، اتصال) مايتنفّذش إلا لو كل أجزاءه متحلّلة
وواضحة؛ وأي فعل بيغيّر حاجة على التليفون (فتح، تشغيل، حذف) مايتنفّذش على هدف مبهم.»

القاعدة اتكتبت بعد ثلاث عيوب حقيقية في يوم واحد، وكلها كانت من نفس الشكل: البوابة موجودة، بس في باب واحد من
عدة أبواب.

## ١. فعل بيأثر على حد تاني: كل الأجزاء أو بلاش

| الفعل | الأجزاء اللي لازم تكون متحلّلة | البوابة (المكان الواحد) | الفحص |
|---|---|---|---|
| إرسال رسالة | اسم متحلّل من الذاكرة/جهات الاتصال + نص رسالة | `Runner.execute` (المكان الوحيد اللي رسالة بتخرج منه) | `SendGateTest`, `SignalTest` (٠ من ١١٣١ صف غير-SEND بيتقرا SEND) |
| نشر حالة | نص الحالة نفسه، ومابيشيلش طلب تاني | `CommandParser.parseStatus` + `Split.beforeSecond` | `StatusBodyTest` (١٥) |
| مكالمة | اسم واحد متحلّل، مش إشارة ولا وصف | `Vague.noObject` بعد البارسر | `VagueTest` |
| أي فعل مع وقت جاي | الوقت نفسه + إنه مش دلوقتي | `LaterGate.blocks` في `ListeningService.run` | `LaterGateTest` (٦٤) |

## ٢. فعل بيغيّر التليفون: هدف واضح أو سؤال

| الفعل | الهدف | البوابة | الفحص |
|---|---|---|---|
| فتح برنامج | اسم برنامج معروف، مش «حاجة من التطبيقات» | `Vague.noObject` → «أفتح إيه؟» وكود `TARGET · ASK_NO_OBJECT` | `VagueTest`، وصف ٣٠ على التليفون (8.92) |
| قفل/حذف/تشغيل | الشيء نفسه، مش إشارة | `Ref.has` → سؤال | `RefTest` |

## ٣. طلبين في نفس واحد: الاتنين أو واحد واحد

`Split.secondRequest` في باب القراءة (كود `SPLIT · TWO_AT_DOOR`) وفي `run()` — التطبيق بيسأل «واحد واحد»،
ومابينفّذش نص الجملة ويسكت عن النص التاني. الفحص: `SplitTest`, `StatusBodyTest`.

## ٤. اللي اتنفّذ هو الحقيقة

أي قياس أو لوج بيقول «التطبيق عمل إيه» لازم يقرا **اللي اتنفّذ** الأول، وبعدها أكواد الرفض. الترتيب ده
اتغيّر بعد ما صف ٥٢ «بعت طرد» اتكتب SEND وهو مابعتش (`CorpusRun.decided`, ٢٢ ديسمبر).

## ٥. القارئ عنده قاعدة لكل تركيبة، مش للتركيبات اللي شافها

كل دوران بينتهي بحقيقتين: نفّذ أو لأ (R)، ونطق أو لأ (S). أربع تركيبات، وكل واحدة ليها حكم معروف:

| الحقائق | الحكم | ليه |
|---|---|---|
| R1S1 | اللي اتنفّذ | الفعل هو الجواب، حتى لو اتكلم كمان |
| R1S0 | اللي اتنفّذ | الفعل هو الجواب، والسكوت مش مشكلة |
| R0S1 | SAY | ماعملش حاجة بس قال — ده جواب، مش سكوت |
| R0S0 | NOTHING | ولا نفّذ ولا قال — والحراسة المفروض تكون حوّلته سؤال قبل كده |

أي تركيبة تانية = READER_BROKEN، وده **فشل القارئ مش صف مجهول**: الصف بيتقال عليه إن القارئ غلط، مش يتسجّل
«سكوت» أو «مش فاهم». والفحص في CorpusRunTest: الأربعة كلهم ليهم حكم، والتركيبة الغريبة بتفشل بصوت عالي، وأي كود
جديد بيتكتب في التطبيق (SafeLog.add) لازم يكون له قاعدة في القارئ أو يتسمّى في قايمة «مش قرار» — وإلا السويت بتفشل.

السبب: ٢٢ ديسمبر، ٨٠ صف اتسمّوا «سكوت» والتطبيق كان نطق في ٧٧ منهم (SILENT · KEPT · R0S1). القارئ كان عنده
قاعدة للتركيبات اللي شافها قبل كده بس.

## ١٢ — سطور سكريبت المحاكي كل واحد في شل لوحده

`android-emulator-runner` بيقسّم `script:` سطر سطر وكل سطر بيتنفّذ في `sh -c` مستقل. يعني متغيّر بيتحط في سطر
مش موجود في السطر اللي بعده، و`if … then … fi` على أكتر من سطر بيموت بـ`end of file unexpected`.

السبب: ٢٢ ديسمبر، إصلاح contacts.txt كتب `NAMES=$(wc -l < contacts.txt)` في سطر و`if [ "$NAMES" -lt 1 ]` في
سطرين بعده — الـ`NAMES` طلع فاضي، والـ`if` كسر السكريبت، والـjob بقى أحمر بعد ما الـ35 صف كانوا اتقاسوا
واترفعوا. الحل: السطر الواحد يتكتب سطر واحد، وكل حاجة محتاجة قيمة تتكتب في نفس السطر.

## ١٣ — السكوت = صفر كلام وصفر أفعال

**السكوت** معناه إن المستخدم ماسمعش ولا كلمة وماحصلش حاجة. **أي كلام** — حتى لو مش مفهوم أو مش مفيد — يبقى **رد**،
والرد بيتكتب «سأل» في العمود. جودة الرد بتتقاس بعمود الغلط، مش بعمود السكوت.

وفيه صنف تالت بيتعدّ لوحده: **«قال وماعملش»** — المستخدم سمع كلام، ومفيش فعل اتنفّذ، والصف مش منفّذ. ده مش سؤال
مفيد وده مش سكوت: المستخدم اتضايق برضه.

السبب: ٢٢ ديسمبر، الصف 547 «محتاج تفكري بعد يومين» التطبيق اتكلم فيه مرتين (S1) وما ظبّطش حاجة، والقارئ كان
بيكتبه سكوت لأنه بياخد عمود الحكم (NOTHING) قبل ما يبص على الكلام.

## ١٤ — الرجوع في المانيفست مش تراجع، ده وقفة

رجّع المانيفست لنسخة قديمة بيحمي التليفونات اللي لسه ماحدّثتش. التليفون اللي خد النسخة **مابيرجعش**، لأن المحدّث
بيقارن الأرقام و`435 < 436` — مفيش طريق للرجوع لتحت. يعني اللي بيرجّع المانيفست مش بيصلّح النسخة، هو بيمنعها عن
اللي لسه مجاش. الحماية الحقيقية حاجة واحدة: **ماتنشرش نسخة ممكن تحتاج تشيلها.**

السبب: ٢٣ ديسمبر، 8.104 (436) اتنشرت لتغيير واحد — أول دور يستنى خيط التسخين بسقف ١٥ ثانية — والقياس قال إن
الانتظار ماجابش نتيجة (26,632ms مقابل 26,117ms على 435). المانيفست رجع لـ8.103 (435) في ٠٢:٠٤ بنفس الملف ونفس
الرقعتين، وده وقف النسخة عن أي حد لسه ماحدّثش. أي تليفون كان خد 436 في الـ٣٥ دقيقة اللي كانت منشورة فيها كان
هيفضل عليها، لأن مفيش نسخة أحدث بتشيلها. فالقرار مش «ننشر ولو غلط نرجّع» — القرار إن النسخة ماتطلعش غير وفيها
حاجة أحمد يحسها أو حاجة اتقاست على إنها لازمة.

## ١٥ — قبل ما تبني طلب بيغيّر قراءة كلامه، دوّر على كلامه هو الأول

أي طلب — من main ولا من أي حد — بيغيّر إزاي التطبيق يقرا كلام أحمد أو يردّ عليه: **دوّر في السجل الأول** على
تصحيح منه على نفس الموضوع بالظبط (PLAN.md، `kb/`، تعليق جنب الكود، docs/DECISIONS). لو هو حكم في الموضوع،
**حكمه هو اللي يمشي، ومين ما طلب يتقاله إنه غلط** — مش مجاملة، ده اللي بيمنع بناء أسوأ من مفيش.

السبب: ٢٣ ديسمبر، طلبين من main في ليلة واحدة كانوا ضد كلام أحمد نفسه. الأول إن «الصوت واطي» تتنفّذ — وهو قال
١٩ ديسمبر «واحد بيقولك الصوت واطي مش بيقولك وطّيه»، والكود ماشي على كلامه. والتاني إن «الحد» وردة مش يوم — وهي
في `When.DAYS_SHORT` من ١٩ ديسمبر لأنها **طريقته هو** في قول الأحد، واتقاست ساعتها: «منبه الحد ٩ الصبح» بتنزل على
نفس لحظة «الأحد». الاتنين اتوقفوا قبل ما يتبنوا، والاتنين كانوا هيتنشروا.

## ١٦ — الهارنس عنده تلات فتحات، وكل واحدة بتولّد «عيب» مش موجود

`PathHeld`/`ShippedPath` بيمشوا ترتيب التطبيق، بس تلات حاجات التليفون عنده والهارنس ماعندهاش. أي صف بيبان
فيهم «سأل» أو «مش فاهم» لازم يتشك فيه الأول قبل ما يتسمّى عيب في التطبيق:

1. **مفيش دفتر جهات.** اسم مشوّه أو اسم مش موجود: الهارنس مابيلاقيش حد، والتليفون بيدور في الدفتر. اللي بيبان
   سؤال آمن ممكن على التليفون يبقى تنفيذ، أو يبقى «مين؟» — الاتنين مش من الهارنس.
2. **مفيش صوت.** الهارنس بيقرا نص، والتليفون بيقرا اللي المايك سمعه. أي رقم عن «القراءة» من الهارنس مش رقم عن
   اللي أحمد بيقوله.
3. **مفيش حالة محادثة.** `PronounTarget` و`TaskState.recipientFor` بيقروا «قولهم اني جاي» = THEM و«قوليلها اني وصلت»
   = HER، وبيرجّعوا فاضي لما مفيش اسم اتقال في النافذة، فاللي بينادي بيسأل «أبعت لمين؟». الهارنس بيقول «مش فاهم
   الأمر» لأنه مابيمثلش اللي اتقال قبل كده.

السبب: ٢٣ ديسمبر، ست مرات في ليلة واحدة الأداة اخترعت عيب والتطبيق سليم — القارئ، مسبر المصحح، قفل التسخين،
تخمينين من main، وحالة المحادثة. والقاعدة اللي بتخرج من الستة: **قبل ما تقول «التطبيق غلط»، اسأل الأداة الأول.**

## ١٧. المجموعتين الخارجيتين بوابة إصدار، مش رقم بيتقاس لما حد يفتكر

`tools/external_gate.sh` بيشغّل `data/corpus/foreign-eg.tsv` (٨١٦ أمر مصري، Kandil7، رخصة MIT) و
`data/corpus/foreign-blind.tsv` (١٥١ صف من eval/test بتاع نفس الداتاسيت، ماتلمسوش) على الكود اللي البناء طلعه،
وبيفشل لو فيه **فعل غلط واحد**. متوصل في `tools/publish_site.sh` قبل ما أي ملف يطلع، فاللي مستعجل مايقدرش يتخطاه.

**القاعدة:** رقم إحنا اللي كتبنا تسمياته يقول لينا إننا حسّنّا؛ بس مجموعة مفيش حد مننا كتبها تقول لينا إننا مكسرناش حاجة.
السبب (٢٣ ديسمبر): أربع أيام من الشغل على الكوربس بتاعنا والأرقام الخارجية ماقراهاش حد، ولما اتقاست طلع إن
«حط تنبيه ٣ ساعات» بقى CALENDAR — انحدار في تلات صفوف، صفر غلط بقى ٢ و١. والسؤال والغلط مش نفس الحاجة: السؤال
إجابة آمنة وبيتطبع، والفعل الغلط بيمنع النشر.

## ١٨. اللي لازم يتفق، الخطوة اللي بتغيّر واحد منهم بتغيّر التاني — وحاجة بتفشل بصوت عالي لما مايتفقوش

**القاعدة:** لو فيه حاجتين لازم يقولوا نفس الكلام، الخطوة اللي بتغيّر واحدة لازم تغيّر التانية في نفس العملية،
وفيه فحص بيفشل لما يتخالفوا. مفيش «هيّ نتذكر».

**أربع مرات في أربع أيام، ونفس الشكل في الأربعة:**
1. **مفتاح `patch`** في `version.json` فضل شايل رقم الرقعة القديمة (8.102/434) والنشر ماشي — الإصدار طلع والسايت
   بيقدّم ملف غلط. اتقفل بفحص في `publish_site.sh` بيقارن `patch` و`patches` بالملف اللي بيتنشر.
2. **الرقعة اليتيمة** فضلت على السايت بعد ما المانيفست بطّل يسمّيها — ملف بيتحمّل ومحدش عارف ليه.
3. **البناء المحلي** كان بيكتب على `ingobia-ai.apk` نفسه، فالشجرة بقت مش السايت من غير ما حد يقرر. اتقفل بأن
   `build.sh` بيكتب في `build/` بس، والنشر بقى `tools/promote_build.sh` اللي بيرفض بناء المانيفست ماسمّاش الـsha بتاعه.
4. **السايت 437 والريبو 435** — النشر ماكانش بيكتب `version.json` على main. اتقفل بأن النشر بيعمل كوميت ودفع
   للمانيفست **قبل** ما ينشر (ولو الدفع فشل ماينشرش)، وبأن `tools/manifest_sync.py` بيقارن الريبو بالسايت الحي
   على `versionCode` و`versionName` و`sha256`، وشغّال في السويت وفي مسار النشر.

الدرس اللي بيمسك الخمسة: **الفحص لازم يبقى في الخطوة اللي بتغيّر، مش في حد يفتكر.**

## 19. A sentence about something that is already done gets a short acknowledgement

Main's decision, 23 December, from «بعته لسارة إنّي مش هاجي امبارح»: the app answered «الحاجة دي مش بعرف أعملها لسه» —
a refusal to something that was not a request.

The rule: **a sentence about something that has already happened is met with a short acknowledgement, with no claim
that the app did anything, and with no question on the end.** The line is «تمام، مفيش حاجة محتاجة تتعمل.»

Why exactly that:

1. It is an acknowledgement, not a refusal — he said a sentence about something finished, not an order, so there is
   nothing to fix.
2. The app neither acts nor claims to have acted: no «سجلت» and no «بعتت». The app does not store sent messages, so
   «سجلت» would be a lie.
3. It closes the loop in two words, which is what a man who cannot see the screen needs in order to know the sentence
   landed and nothing is missing.
4. No follow-up question. «تحب أبعت حاجة تانية؟» is extra words to somebody who said a sentence and stopped.

This extends the 19 December rule that a statement about a state is said, not acted on.

## 20. A number that moved is not the app moving until you check the tool

Second half of the lesson above, written 23 December after it happened twice in one day. Changing how the harness
prints its own answer turned **every** SAY row in both external sets wrong in a single run: 614/202/0 became
593/201/22, and 132/19/0 became 125/19/7, with no line of app code touched. The app had not moved; the measurement had.

So: **when a number moves, ask which side moved.** Read the words off the command the app produced, not off the
harness's label for it, and never change the harness to make a test easier to write.

## 21. A name written from knowledge is not a name seen on a screen

Main's decision, 23 December, for the per-app map. A table may carry what each app calls a place inside it
(`assets/app-sections.tsv`), written from public knowledge of its Arabic interface. Such a row is **unverified**, and
an unverified row may not act on its own, whatever it says.

What it may do is build a path and walk it. On arrival the app reads the screen it stopped on and looks for the row's
own words: a match makes the row `verified`, because the screen is the evidence; no match means no execution, and the
answer names the missing word and what was actually there («مش لاقي «الحالات» في واتساب، اللي لاقيته «Chats»، «Calls»»).

`verified` is never written from a file, a version number or a guess - only from a screen that was read. A row may
hold names and an anchor; a tap sequence, a coordinate or a resource id in that table is a defect, because those
belong to the learned route where they are checked every time.

## 22. A sentence that explains what the app does not do is a bad sentence

Main's correction, 23 December, to the line the app said while standing on Omar's screen:

> old: «وصلت لستوري عمر على الانستجرام. مش هفتح حاجة لوحدي.»
> new: «وصلت لستوري عمر على الانستجرام. هي قدامك، افتحها بإيدك.»

The old one talks to itself. He does not want to know how careful the app is being; he wants to know where he is and
what to do now. A sentence that says what the app will not do puts him where «مش فاهم الأمر» puts him: knowing that
something did not happen, and not knowing what to do about it.

The rule: **when there is no action the app can take, the sentence says where he is and what he can do, not why the
app is standing still.** The pronoun goes on his hand, never on the app's.

**And when the action press opens** (after the device checks), that same moment becomes «أفتحها؟» and one «أيوه» does
it. The two sentences swap together; neither is left behind, and the test holds both.

## 23. Before you name a file, search for the name

23 December. A new class was named `Recorder`, which is the microphone recorder that already exists in this tree. The
file was overwritten, and the app stopped compiling - `Recorder.capture` was gone.

The build check at the head of the suite caught it in six seconds, and the file was restored from `HEAD`. That is the
check doing exactly what it is for. The rule is cheaper than the check: **before creating a file, look for the name.**
A collision in this tree does not fail loudly at the moment it happens - it fails at the next build, which may be
somebody else's.

## 24. لا محاكي أندرويد في هذه البيئة — والقاعدة اللي بتبني عليه مش قابلة للتنفيذ هنا

23 December. البيئة اللي الشغل بيتم فيها **مفيهاش محاكي أندرويد، ولا `adb`، ولا `/dev/kvm`**. يعني:
- **مفيش جهاز أندرويد بيتشغّل هنا**، ومفيش لقطة شاشة من تطبيق شغّال تتاخد من المكان ده.
- كل قاعدة بتقول «اختبر على المحاكي مش على تليفونه» **مش قابلة للتنفيذ** في أي حاجة على مستوى الجهاز.

**اللي بيتم فعلاً:** هارنس على الـJVM بيشغّل الكود النقي (القراءة، التخطيط، السجلات، المسارات كبيانات). ده بيقيس
**المنطق**، ومابيقيسش **الجهاز**: لا صوت، لا إشعار، لا لمسة، لا شاشة.

**وكل حاجة لامسة الجهاز واقفة على تليفونه هو:** المشي، المسجّل، الإشعار، الصوت، ولقطة الشاشة. عدّها كده في أي
وعد، وماتوعدش بقياس جهاز من هنا.

## 25. سمّي الأداة باسمها: «الهارنس» مش «المحاكي»

23 December. كلمة «المحاكي» في تقرير بتخلّي القارئ يفكر إن فيه جهاز اتقاس، والحقيقة إن فيه كود اشتغل على الـJVM.
**الأمانة في اسم الأداة أول خطوة في الأمانة في الرقم.** في التقارير: «الهارنس» أو «القياس» لما يكون JVM، و«التليفون»
لما يكون جهاز حقيقي، ومفيش كلمة تالتة.

## 26. تغيير الشكل مايتنشرش قبل ما حد يشوف الشاشة

23 December. الكود اللي بيعدّل الشكل أخطر حاجة تتنشر أعمى — **مش لأن المنطق غلط، لأن الغلط بيبان على أول شاشة**.
view اتشال بالغلط، أو ترتيب اتلغبط، والتطبيق بيفتح على شاشة مكسورة أو بيقفل — وهو **مش عارف يرجّع النسخة القديمة**،
لأن النسخة الأعلى مابتنزلش.

**فالقاعدة:** أي تغيير في الشكل يفضل على `main` لحد ما يكون فيه **صورة للشاشة** — من تليفونه أو من أي مكان الشاشة
بتتشوف فيه فعلًا. من غير صورة، المنشور يفضل النسخة اللي قبلها.

«نقل نفس الـviews» و«التست أخضر» حمايات كويسة، بس **مش دليل** إن الشاشة سليمة. الحاجة الوحيدة اللي بتقول كده هي صورة.

## 27. قايمة كلمات استثناءات = مطاردة. قاعدة بتشتغل على أي كلمة = إصلاح

24 December. main: **«كل مرة هتضيف كلمة، الأسبوع اللي بعده هتيجي كلمة تانية. ده مش إصلاح، ده مطاردة.»** لما تلاقي نفسك
بتضيف الكلمة العاشرة لقايمة استثناءات، ده وقت توقف وتبص على الشكل.

**الإصلاح البنيوي:** بدل القايمة — لو القراية الأولى وصلت لحيطة، **شيل الكلمة اللي في الأول واحدة واحدة (بحد أقصى
كلمتين)**، واقبل بس لو الباقي اتقرا أمر كامل. «كويس كام ٤ زايد ٤» → شيل «كويس» → «كام ٤ زايد ٤» → حسبة. ومش محتاج
تعرف «كويس» أصلًا.

**الحراس:** (١) كلمة نفي م تتشالش أبدًا — «مش عايز أحسب» مابقتش «أحسب». (٢) الشيل بس لما القراية الأولى تفشل.
(٣) الباقي لازم يتقرا أمر كامل، مش بداية كلمة. (٤) سقف كلمتين — تلاتة معناها إن الجملة مش أمر أصلًا.
(٥) والمجموعة الخارجية قبل الشحن، كل مرة.
