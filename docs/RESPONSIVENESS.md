# The responsiveness contract

12 December 2026. He reports the app feels heavy, the screen freezes on a command, and it loops and thinks too long. This
is the contract that answers it: budgets with ceilings, a rule about the UI thread that can be checked mechanically,
counters that end every loop, the part of speed that costs no milliseconds, and the honest account of what a 2019 phone
can and cannot do.

Written with ChatGPT's help; what it added, and what it proposed that is wrong for this phone, is in section 6.

## 1. The budget, and where each ceiling comes from

Four checkpoints per request. The ceilings come from what a person tolerates, not from what the phone can do; the phone
is then judged against them, not the other way round.

| checkpoint | target | hard ceiling | why that ceiling |
| --- | --- | --- | --- |
| end of speech → visible acknowledgement | **100 ms** | **250 ms** | the response feels instant up to about 100 ms; past a quarter of a second he starts wondering whether it heard him, and a man who wonders repeats himself |
| → the decision shown on screen (the confirmation sentence) | **350 ms** | **700 ms** | under half a second reads as "it is working on it"; past that the sentence has left his head and he re-speaks, which produces a second request |
| → the first action after his press | **100 ms** | **250 ms** | a press must produce movement inside the same instant band; past a quarter of a second it feels ignored, and an ignored press gets pressed again |
| → a verified result (the postcondition read back) | **600 ms** | **3 000 ms** | the action's own latency plus one read. Past three seconds it feels stalled; and past it he presses again, which is how one action becomes two |

The ceilings above are the tighter of the two sets produced for this document: the review's numbers were stricter than my first draft at the first three checkpoints and are adopted, because a ceiling is what he tolerates and not what the phone can meet. The verified-result ceiling is the one place I kept a longer number, and section 6 says why: on WhatsApp the honest verification can genuinely take longer than a second, and the answer to that is a sentence, not a smaller number.

The bands behind those numbers are the classical ones for human interaction: about 0.1 s for something to feel like a
direct response, about 1 s for an uninterrupted flow of thought, about 10 s before attention moves elsewhere (Card, Moran
and Newell's model human processor). They are a textbook figure and not a measurement of his phone; the point is that
they are a property of him, and the contract is written to them.

Two totals follow: a one-step request, from the end of his sentence to a verified result, targets **1.5 s** and must never
exceed **3 s**. Every further step in a flow gets the same 800 ms ceiling after his press, and the whole request has a hard
**20 s** wall clock, after which it stops and says so.

## 2. What may run on the UI thread

Allowed: drawing, state transitions, starting background work, and posting the acknowledgement.

**Forbidden on the UI thread, with no exceptions:** speech decoding; model inference; any accessibility node query or
tree walk; any contact or database query; any disk read or write; parsing the knowledge base; the ethics pass over a long
string; OCR; and any `Thread.sleep`.

**The mechanical check.** Three things a reviewer can run without reading the design:

1. `StrictMode` with thread policy `detectDiskReads`, `detectDiskWrites` and `detectCustomSlowCalls` enabled in debug
   builds, so a violation throws instead of quietly costing 300 ms. (That is a real Android facility, not a proposal.)
2. A single entry point for every forbidden call, each of which asserts it is not on the main thread. One assertion per
   subsystem, not one per call site.
3. A grep test in the suite for the forbidden calls inside the main-thread classes, so the rule survives a new
   contributor who has not read this document.

The freeze he describes has three likely causes and the contract forbids all three: decoding audio on the UI thread,
loading the model or the knowledge base at first use on the UI thread, and reading the whole contact list to resolve one
name.

## 3. The anti-loop rules

Every retry, re-ask and repair has a counter and a ceiling, and every ceiling has a sentence he will actually see. The
sentence is part of the rule, because a stop with no sentence is the app going silent on him.

| operation | ceiling | at the ceiling | the sentence |
| --- | --- | --- | --- |
| re-read the same screen | 2 | abandon the step, keep the confirmation on screen | «الشاشة مش بتستقر، هقف هنا» |
| re-ask him a question | 1 per request | stop and hand over | «مش فاهم، قولّي تاني بعد شوية» |
| repair a misheard sentence | 1 | stop | «مش متأكد من الجملة، أعيدها؟» |
| re-tap the same control | 1 for navigation, **0** for anything irreversible | stop | «الزرار مش بيستجيب، هقف» |
| the same step twice with no new information | 1 | stop | «مفيش حاجة اتغيرت، أوقف؟» |
| screen signature differs between two reads | 2 | abandon, do not read a third time | «الشاشة بتتغير، هسيبك تكمل» |
| total wall clock for one request | 20 s | stop | «خدت وقت طويل، هقف» |

Two definitions make the table checkable rather than aspirational. **"No new information"** means the screen signature is
unchanged *and* the candidate set is identical; a new node with the same signature is new information, and a changed
signature with the same candidates is not. **"Not settled"** means two consecutive reads produced different signatures;
the second is the last, and the step is abandoned rather than read again, because a screen that keeps changing is either
animating or being changed by someone else, and in both cases the right move is to stop.

The loop detector is therefore two small structures: a set of screen signatures visited in this request, and a counter
per operation from the table. Both are per-request and die with it.

## 4. The part that costs no milliseconds

- **Acknowledge inside 200 ms**, before any work starts: a short tone and one line on screen. This is a handler post at
  zero, and it is the single cheapest change in the whole contract.
- **Say what it is doing in one short phrase**, present tense: «بفتح الواتساب»، «بدوّر على سمر».
- **Never leave the screen unchanged while it works.** If the work will take longer than 400 ms, the line changes at
  least that often, even if the change is only «لسه بفتح».
- **Show the decision as soon as it exists**, not after the screen read finishes. The confirmation can be drawn while the
  tree is still being read, and if the read then fails the confirmation is withdrawn with a sentence.
- **If a step will exceed 800 ms, say so before it starts**, not after.

None of that is a lie about progress: each line is tied to a real stage the code has entered, and no line claims
completion before the postcondition is read.

## 5. What the A1k can actually meet, and what to cut first

**What it meets comfortably:** the classifier (630 KB, 29 µs per sentence on desktop Python, so a few milliseconds on a
Helio P22, and the 120 ms budget is generous rather than tight); the ethics pass; the arithmetic; the knowledge-base
lookup, which is bounded by construction.

**What it probably does not meet, in order of suspicion:** speech decoding, which is the likely dominant cost on a 2019
low-end CPU and is the thing most likely to be behind "heavy"; accessibility tree reads on a heavy app such as WhatsApp,
where our 10 to 40 ms figure is an estimate and not a measurement; the contact resolver, if it ever scans the whole
contact list to resolve one name; and OCR at 300 to 800 ms per screen, which is why it sits behind a press and never on
the path.

**What to cut first, in this order:**

1. **The corrector.** It is the biggest thing we ship for the smallest gain (about one point) and it is already off by
   default. Keep it off. Nothing else in the app costs as much per point.
2. **Per-node tree reads.** Read the tree once per step, and re-read only after an action, never per node. This is the
   difference between one read and forty.
3. **The ethics pass over the raw sentence.** Run it on the intent and slots, not on a long string with fillers.
4. **The contact ring.** One prefix query and a cache by first letter, not a walk over every contact.
5. **Any animation in the acknowledgement.** A static line first; an animation that forces a layout pass is the first
   thing to lose when the phone is slow.

**What must never be cut:** the verification read after the action. A wrong action costs him more than a slow one, and the
one thing this contract must not buy with speed is a confident wrong tap.

**And the honest limit of this section:** every number in the "probably" list is an estimate, because nothing has run on
his phone. The contract is written so that the first device run produces the four checkpoint times and the ranking above
can be replaced by measurement rather than defended as judgement.

## 6. What ChatGPT added, and what it proposed that is wrong for this phone

### 6.1 What it added, and is adopted

1. **The tighter ceilings** at the first three checkpoints (100/250, 350/700, 100/250), which are now the numbers in
   section 1. Its reasoning is the same as mine but stricter, and stricter is right when the ceiling belongs to him.
2. **The 120 ms language budget is a processing budget, not a response budget.** That distinction is worth having in
   writing, because it is the kind of thing that gets conflated in a review meeting and then argued about for an hour.
3. **A monotonic clock as the measurement basis**, so a wall-clock change cannot make a slow request look fast.
4. **Submitted, visibly present, delivered.** For a WhatsApp message those are three different claims, and the app must
   never claim the third. It is the same honesty rule as the UNKNOWN state, applied to what we are allowed to say.
5. **One command ID per request, and a new command never silently restarts the previous one.** That is the cleanest
   statement of the loop problem I have seen: the thing that loops is usually a second request wearing the first one's
   identity.
6. **A single serialized executor**: one command runs at a time, a second command queues behind it or is refused. On a
   phone with 3 GB, two commands in flight is how the freeze happens.
7. **Reserve the result area before recognition finishes, and never clear the screen while a new command is processing.**
   Layout shift is read as slowness, and a cleared screen is read as a crash.
8. **A timeout must report uncertainty rather than claiming a cancellation** when the external action may already have
   happened. That sentence belongs in the contract and is now the rule for the send path.
9. **A named state vocabulary he can see**, which I had left as "a short phrase": «سمعتك»، «براجع الطلب»، «مستني
   موافقتك»، «بنفّذ»، «تم»، «متأكدش من النتيجة». Six states, each one a different thing he might do next.

### 6.2 What it proposed that is wrong for a 2019 budget phone

1. **Its stop sentences are written for a document, not for him.** «العملية منفذتش، ومش هكررها تلقائيًا» and «مش قادر أحدد
   التطبيق المطلوب، العملية اتوقفت» are formal, long, and explain our internals. He is eighty-something and speaks
   Egyptian; the sentence has to say what happens next, in his words: «مش عارف أكمّل، هسيبك تكمّل إنت». The rules in
   section 3 keep the short sentences, and the review's longer versions are recorded here as rejected for that reason and
   not because they are unclear.
2. **Six visible states invite a spinner, and a spinner is the freeze.** A continuous animation redraws at 60 frames a
   second while the same CPU is decoding audio, which makes a slow phone slower. The rule that follows: static text
   changes only, at most one change per 400 ms, and **no continuous animation while the recogniser is working**.
3. **"Reserve the result area" and "stable layout" are right, but the way to get them is not a new view per state.** On
   this phone the cost is inflating a hierarchy, not drawing text. One text view whose string changes, in a fixed-height
   area, is the implementation; swapping fragments per state is what to avoid.
4. **Its retry table allows two attempts at both contact resolution and app identification.** Those are the two most
   expensive operations in the app, so a second attempt doubles the worst case exactly where the budget is tightest. The
   second attempt is allowed only if it is served from a cache; a second full scan is forbidden.
5. **It calls three-second verified completion "low to medium" and stops there.** That is the right honesty and the
   wrong ending: the consequence for a WhatsApp send is that verification may genuinely take longer, so the app says
   «بعتّها، بس مش متأكد إنها وصلت» and never claims delivery. The ceiling stays at three seconds for the read attempt; the
   sentence carries the uncertainty afterwards.
6. **It does not name the two biggest levers we already have.** Turning the corrector off (about one point of accuracy for
   the largest per-request cost we ship) and reading the tree once per step rather than per node. Its "cut repeated
   accessibility reads" covers the second only partially, and the first is free.

### 6.3 The one thing it said that I would put on the wall

> "The main risk is not the 630 KB classifier. It is blocking accessibility operations, speech-recognition latency,
> WhatsApp UI variability, and memory pressure."

That matches what the device documents say and what the hostile review said from a different direction. Three independent
passes have now landed on the same conclusion: the model is the part we have measured and the part least likely to hurt
him, and the gap between hearing a sentence and doing the thing safely is where the product is actually decided.

## خلاصة بالعربي

الشكوى إن البرنامج تقيل والشاشة بتقف، ودي الميزانية اللي بتحكم الموضوع.

١- الأوقات: من آخر كلمة لحد ما يشوف إنه سمعك: ١٠٠ مللي في الهدف و٢٥٠ سقف. لحد ما القرار يظهر على الشاشة: ٣٥٠
و٧٠٠. من دوسه لحد أول فعل: ١٠٠ و٢٥٠. ولحد ما نتأكد إن الفعل حصل: ٣ ثواني سقف. وطلب واحد من أوله لآخره: ١.٥ ثانية
هدف و٣ سقف، وأي طلب يعدّي ٢٠ ثانية بيقف ويقول.

٢- الشاشة: الرسم والزرار بس. وممنوع عليها السمع، والموديل، وقراءة الشجرة، وجهات الاتصال، والملفات، وتحليل قاعدة
المعرفة. والقاعدة دي ليها اختبار بيتجري، مش نصيحة.

٣- الحلقات: كل إعادة قراءة أو سؤال أو إصلاح ليه عدّاد وسقف وجملة. والشاشة اللي بتتغير مرتين بنسيبها. والزرار اللي
مش بيستجيب ما يتدوسش تاني. والحذف والإرسال ما يتكرروش أبداً، ولو مش عارفين حصلوا ولا لأ بنقول مش متأكدين.

٤- والسرعة اللي مش بتكلف ولا مللي: تأكيد فوري، وجملة قصيرة بتقول بنعمل إيه، وشاشة ما تفضلش واقفة من غير أي تغيير،
والقرار يظهر أول ما يتوفر مش بعد ما القراءة تخلص.

٥- والصدق: اللي التليفون يقدر عليه بسهولة هو الموديل والحساب والذاكرة. واللي مش مضمون هو السمع وقراءة شاشة تقيلة
وجهات الاتصال. فلو لازم نقصّ، بنقص بالترتيب: المصحح الأول (نقطة دقة مقابل أكبر تكلفة)، وبعده قراءة الشجرة أكتر من
مرة في الخطوة، وبعده فحص الأخلاق على الجملة الطويلة، وبعده قراءة كل جهات الاتصال. واللي ما يتشالش أبداً هو التحقق
بعد الفعل، لأن الفعل الغلط أغلى عليه من الفعل البطيء.

٦- والمراجعة زوّدت حاجات: أرقام أضيق، وساعة بتقيس مش ساعة الحيط، والفرق بين «اتبعتت» و«وصلت»، وأمر واحد في المرة،
وإن الشاشة ما تتشالش وهي شغالة. وحاجات مش مناسبة لتليفونه: جمل طويلة بالفصحى، وست حالات كل واحدة بتلفّ سبينر،
ومحاولتين في قراءة جهات الاتصال.
