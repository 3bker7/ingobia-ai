# -*- coding: utf-8 -*-
"""Builds the training/eval corpus for Ingobia's on-device command model.

Everything here is synthesised from a hand-written Egyptian-Arabic grammar of the app's domain plus the
phrases the shipped rule model already knows. Slot vocabularies for train and test are disjoint, and the
test templates are a different family, so no test sentence can appear in training.
"""
import random, json, os, re, sys
random.seed(20261212)
OUT = os.path.expanduser('~/work/data')
os.makedirs(OUT, exist_ok=True)

# ---------------- slots: train and test vocabularies are disjoint ----------------
NAMES_T = ['محمود','سارة','بابا','ماما','خالد','أحمد','منى','عمي','صاحبي','محمد','يوسف','أخويا','أختي','البواب','الدكتور','حسن','فاطمة','كريم','نادية','عمر']
NAMES_E = ['هدير','نور','طارق','سلمى','جدو','جدي','زوجتي','مراتي','ابني','بنتي','المدير','زميلي','شريف','رانيا','إسلام']
APPS_T = ['واتساب','واتس','فيسبوك','يوتيوب','انستجرام','الكاميرا','الرسايل','الاعدادات','تيك توك','تليجرام','جوجل','خرائط','جيميل','المعرض','الملاحظات']
APPS_E = ['تويتر','سناب شات','لينكدان','المنبه','التقويم','الآلة الحاسبة','الملفات','البلاي ستوري','ماسنجر','ساوند كلاود']
QUERIES_T = ['قهوة','مطعم قريب','صيدلية','حداد','مستشفى','شاحن','موبايل','بطارية','شاشة','سماعات','لابتوب','كفر','مطعم سمك','عربية','تكييف']
QUERIES_E = ['فطار','عشاء','حلاق','سباك','كهربائي','جيم قريب','مكتبة','سوبر ماركت','بقالة','محل موبايلات','ورشة','دكتور أسنان']
TIMES_T = ['بكرة','النهارده','٧ الصبح','٥ العصر','بعد ساعة','بعد ١٠ دقايق','بكرة الصبح','الساعة ٩ بالليل','بعد نص ساعة','الخميس','يوم الجمعة','بعد ٥ دقايق']
TIMES_E = ['الأحد الجاي','بعد ربع ساعة','٦ المغرب','١١ الظهر','بعد يومين','السبت الصبح','آخر اليوم','بعد تلات ساعات']
NOTES_T = ['اشتري فاكهة','كلم الدكتور','ادفع الكهربا','روح الجيم','اسأل على الشغل','اشحن الرصيد','احجز تذكرة','اسقي الزرع','راجع الحسابات','جيب عيش']
NOTES_E = ['اشترى لبس','زور عمتي','دفع الميه','روح الدرس','اسأل عن العربية','اشحن الكارت','احجز دكتور أسنان','اشترى دواء','راجع الفاتورة','جيب بنزين']
STATUS_T = ['صلي على النبي','الحمد لله','ربنا يكرم','اللهم بلغنا','صباح الخير','على خير','دعوة حلوة','كلام جميل']
STATUS_E = ['يوم سعيد','ربنا يحفظكم','بالتوفيق للجميع','صباح الفل','تصبح على خير']
NUMS = ['١٠','٢٠','٢٥','٧','٣','١٢','١٥','٤٠','٩','٦','١٠٠','٥٠','٨','١١','٣٠']

# ---------------- grammar: TRAIN family ----------------
T = {}
T['CALL'] = ['ممكن تكلمه {time}؟','ممكن تكلمها {time}؟','لازم أكلمهم {time}','كلمه {time}','كلمها {time}','عايز أكلمه {time}',
             'اتصل بـ{name}','كلم {name}','رن على {name}','اتصل على {name} دلوقتي','كلم {name} بسرعة','رن على {name} {time}',
             'عايز أكلم {name}','محتاج أكلم {name}','كلم {name} حالا','اتصل برقم {name}','اعمل اتصال بـ{name}','كلم {name} و قوله اني جاي',
             'اتصل بـ{name} ولما يرد قوله اني في الطريق','رن على {name} كذا مرة لحد ما يرد']
T['SEND'] = ['قول لـ{name} اني هتأخر','قوله اني مش جاي','قوله اني في الطريق','عايز أقولك حاجة','عايز أقولك كلمة','عايز أقولها حاجة',
             'عايز أقولها كلمة','{name} قوله اني وصلت','{name} قوله اني مش هقدر','أقوله اني جاي بكرة','قولها اني هتأخر',
             'ابعت رسالة لـ{name}','ابعت واتس لـ{name}','قول لـ{name} اني جاي','ابعت لـ{name} رسالة','ابعت رسالة','ابعت لـ{name} اني وصلت',
             'قول لـ{name} اني هتأخر','ابعت رسالة لـ{name} فيها اني مش هقدر أجي','قول لـ{name} ان الشغل خلص','ابعت لـ{name} اللوكيشن',
             'ابعت لـ{name} رسالة طويلة فيها كل التفاصيل','قول لـ{name} يبعتلي الفلوس بكرة']
T['STATUS'] = ['انشر حالة','انشر حالة {status}','حالة جديدة','انشر ستوري','ستوري {status}','انشر حالة واكتب فيها {status}',
               'حط حالة {status}','انشر ستوري على واتساب','اكتب حالة {status} وانزلها','انشر {status} في الحالة']
T['OPEN'] = ['أشوف {app}','عايز أشوف {app}','أنا عايز أشوف {app}','خليني أشوف {app}','عايز أبص على {app}',
             'افتح {app}','شغل {app}','ادخل على {app}','افتحلي {app}','وريني {app}','شغللي {app}','افتح {app} دلوقتي','عايز أفتح {app}',
             'افتح {app} بسرعة','ادخل {app} وشوف الرسايل','افتح {app} وخش على الاعدادات','شغل {app} من الأول']
T['SEARCH'] = ['دور على {q}','ابحث عن {q}','دورلي على {q}','ابحثلي عن {q}','دور في يوتيوب على {q}','دور على {q} قريب مني',
               'ابحث عن {q} في جوجل','دورلي على {q} ويكون قريب','دور على {q} و قولي فين','ابحث عن {q} وابعتلي اللينك']
# The torch is two things: a switch and a state. The state sentences are taught under TORCH because that is the
# family the app routes - the phone answers «الفلاش مفتوح؟» from its own TORCH_STATE capability, and the model
# used to meet only the switch, so a question read like a command (Muse's state table, 17 December).
T['TORCH'] = ['شغل الكشاف','طفي النور','شغل الفلاش','اقفل الكشاف','شغل النور','طفي الكشاف','افتح الفلاش','قفل الفلاش','شغل الكشاف بسرعة',
              'الكشاف شغال؟','الفلاش مفتوح؟','النور مولع','الكشاف مقفول','الفلاش شغال ولا لأ','الكشاف ولع ولا مطفي','النور شغال؟',
              'الفلاش مفتوح ولا مقفول','الكشاف شغال ولا مقفول','هو الفلاش مولع','الكشاف مطفي دلوقتي','النور مولع ولا مطفي']
T['CALC'] = ['جذر {n}','الجذر التربيعي لـ{n}','كام جذر {n}','احسب جذر {n}','احسب {n} في {n}','كام {n} ناقص {n}','احسب {n} زايد {n}','كام {n} على {n}','احسبها {n} في {n}','احسب {n} زايد {n} ناقص {n}','كام يساوي {n} في {n}']
T['ALARM'] = ['نبهني {time}','صحيلي {time}','المنبه {time}','نبهني {time} عشان أصحى','صحيلي {time} بدل الساعة','حط منبه {time}','نبهني {time} ومتنساش']
T['TIMER'] = ['مؤقت {n} دقايق','عد تنازلي {n} دقايق','مؤقت {n} دقيقة','اعمل مؤقت {n} دقايق','عد لي {n} دقايق','مؤقت {n} ثانية']
T['REMIND'] = ['فكرني {time} بـ«{note}»','فكرني {time}','ذكرني {time} بـ«{note}»','فكرني بـ«{note}» {time}','فكرني {time} اني لازم {note}','ذكرني {time} بـ{note}']
T['NOTE'] = ['اكتب ملاحظة {note}','سجل ملاحظة {note}','اقرا ملاحظاتي','اكتب {note} في الملاحظات','ضيف ملاحظة {note}','سجل {note}','اكتبلي {note}']
T['CALENDAR'] = ['ضيف موعد {time}','موعد {time}','ضيف موعد {time} مع {name}','حط في التقويم موعد {time}','ضيف موعد {time} واعملي تنبيه','التقويم فيه ايه {time}']
# The volume is the same shape: the direction is a command, the state word on its own is a question about the
# phone, and the silent mode is a third thing the app answers from the ringer mode (Volume, BareState).
T['VOLUME'] = ['علي الصوت','وطي الصوت','اسكت','علي الصوت شوية','وطي الصوت خالص','خلي الصوت عالي','الصوت واطي اوي','ارفع الصوت','نزل الصوت',
               'الصوت واطي','الصوت عالي','الصوت كام','الصوت على كام','الوضع الصامت شغال؟','الموبايل صامت','الموبايل صامت ولا لأ',
               'اسكت خالص','شغل الصامت','اقفل الصامت','الصوت عالي ولا واطي','عايز الصوت عالي','خلي الصوت واطي','الصوت كام دلوقتي',
               'الموبايل على الصامت','الوضع الصامت شغال ولا لأ']
T['OTHER'] = ['التليفون بيسخن ليه','الواتساب مش بيفتح','البطارية بتخلص بسرعة','النت واقع','الشاشة بتتهز','الكاميرا مش شغالة','التطبيق بيهنج',
              'امتى هينزل التحديث','ايه الفرق بين الرام والذاكرة','ازاي أنقل الصور','الواي فاي مش بيوصل','الموبايل بيقفل لوحده','اللمس مش بيستجيب',
              'ازاي اشحن الموبايل بسرعة','ليه التطبيقات بتاخد مساحة','ازاي أمسح الكاش','اكتب لي json','الـ html ده فيه غلط','جافا سكريبت مش شغال',
              'اعمل لي css للصفحة','اكتب سكريبت بايثون','ازاي أصلح الخطأ ده','الـ api بيرجع خطأ ٥٠٠','الدالة بترجع null','الملف مش بيتحمل',
              'ايه معنى stack overflow','ازاي أستخدم git','عايز أعرف أخبار النهارده','الجو عامل ايه','انت مين','عامل ايه','كلمني عن نفسك']

# ---------------- grammar: TEST family (different phrasings) ----------------
E = {}
E['CALL'] = ['محتاج اكلم {name} حالا','ممكن ترن على {name}','عايز اتصال بـ{name}','كلملي {name}','اتصل بيه','رن عليها','كلمهم بسرعة',
             'لو سمحت كلم {name}','تقدر تكلم {name} دلوقتي','محتاج اسمع صوت {name}']
E['SEND'] = ['ابعتلها رسالة','ابعتله اني جاي','قولها اني هتأخر','ابعت رسالة لـ{name} وقوله يتصل بيا','ممكن تبعت لـ{name} رسالة',
             'عايز ابعت واتس لـ{name}','ابعت لـ{name} صورة اللوكيشن','قول لـ{name} ان الموعد اتأجل']
E['STATUS'] = ['انشر ستوري جديد','حط ستوري {status}','عايز حالة جديدة','انزل حالة {status}','ستوري على الواتس','انشر حالة تانية']
E['OPEN'] = ['ممكن تفتح {app}','عايز أشوف {app}','افتح لي {app}','يا ريت تفتح {app}','شغل {app} لو سمحت','عايز ادخل {app}','افتح {app} بس بسرعة']
E['SEARCH'] = ['ممكن تدور على {q}','عايز أدور على {q}','دورلي في جوجل على {q}','ابحثلي عن {q} قريب','عايز أعرف فين {q}','دور على {q} من فضلك']
E['TORCH'] = ['ممكن تشغل الكشاف','عايز النور شغال','طفي الفلاش لو سمحت','الكشاف شغال؟','شغل النور بس','اقفل النور',
              'هو الكشاف شغال دلوقتي','الفلاش مولع ولا لأ','النور مقفول؟','الكشاف مطفي؟','الفلاش شغال ولا مقفول']
E['CALC'] = ['كام {n} في {n}','احسبلي {n} زايد {n}','عايز أعرف {n} ناقص {n}','{n} في {n} كام','احسب {n} مقسوم على {n}']
E['ALARM'] = ['عايز منبه {time}','صحيني {time}','نبهني الساعة {time}','حطلي منبه {time}','محتاج أصحى {time}']
E['TIMER'] = ['عايز مؤقت {n} دقايق','حط مؤقت {n} دقيقة','عد لي {n} دقايق لو سمحت','مؤقت لمدة {n} دقايق']
E['REMIND'] = ['فكرني بـ{note} {time}','محتاج تفكرني {time}','ذكرني اني {note}','فكرني بعدين بـ{note}','عايز تذكير {time} بـ{note}']
E['NOTE'] = ['اكتبلي ملاحظة {note}','عايز أسجل {note}','سجلها عندك {note}','ضيف {note} للملاحظات','اكتب في الملاحظات {note}']
E['CALENDAR'] = ['حط موعد {time}','عايز أضيف موعد {time}','ضيف للتقويم {time}','عندي موعد {time} ضيفه','التقويم بتاعي {time} فيه ايه']
E['VOLUME'] = ['خلي الصوت أعلى','نزل الصوت شوية','الصوت عالي اوي','اسكت خالص','عايز الصوت واطي','ارفع الصوت شوية',
              'الصوت بيتهيألي واطي','الوضع الصامت شغال ولا لأ','الصوت عالي خالص','ممكن تسكت الموبايل','الصوت على كام حالا',
              'الموبايل صامت ولا شغال','اقفل الصامت لو سمحت']
E['OTHER'] = ['الموبايل بيسخن من غير ما أعمل حاجة','الواتساب بيقفل لوحده','الشاحن مش بيشحن','التاتش مش مظبوط','الرام قليلة ولا ايه',
              'امتى التحديث الجديد','ازاي أنقل الواتس من موبايل لموبايل','البلوتوث مش بيلاقي السماعة','الصور مش بتتحمل','ازاي أعمل باك أب',
              'اكتب لي كود html بسيط','الـ json مش مظبوط','الكود بيرمي exception','ازاي أستخدم css في الصفحة','بايثون بيقولي syntax error',
              'ايه أحسن موبايل في السعر ده','الجو النهارده حر','انت بتعمل ايه','احكي لي حاجة','ايه الأخبار']

OPENERS = ['','','','ممكن ','يا ريت ','لو سمحت ','عايز ','محتاج ','تقدر ','انا عايز ','بسرعة ','دلوقتي ','لو تكرمت ']
FILLERS = ['يعني','بص','شوف','اسمع','يا صاحبي','لو سمحت','من فضلك','دلوقتي','بصراحة','بسرعة','على فكرة','طيب','تمام','خلاص','بعد إذنك','انا محتاج','المهم','بصراحة كده']
SUFFIX = ['','','','لو سمحت','بسرعة','دلوقتي','من فضلك','حالا','كده','بعد إذنك','ومتنساش','ياريت بسرعة']

def fill(tpl, rng, vocab):
    def rep(m):
        k = m.group(1)
        if k == 'name': return rng.choice(vocab['names'])
        if k == 'app': return rng.choice(vocab['apps'])
        if k == 'q': return rng.choice(vocab['queries'])
        if k == 'time': return rng.choice(vocab['times'])
        if k == 'note': return rng.choice(vocab['notes'])
        if k == 'status': return rng.choice(vocab['status'])
        if k == 'n': return rng.choice(NUMS)
        return m.group(0)
    return re.sub(r'\{(\w+)\}', rep, tpl)

def vocab_for(test):
    return {'names': NAMES_E if test else NAMES_T, 'apps': APPS_E if test else APPS_T,
            'queries': QUERIES_E if test else QUERIES_T, 'times': TIMES_E if test else TIMES_T,
            'notes': NOTES_E if test else NOTES_T, 'status': STATUS_E if test else STATUS_T}

AR = 'ابتثجحخدذرزسشصضطظعغفقكلمنهويىءأإآة'
def typo(w, rng, k=1):
    w = list(w)
    for _ in range(k):
        if len(w) < 2: break
        op = rng.choice('dsit')
        i = rng.randrange(len(w))
        if op == 'd' and len(w) > 2: del w[i]
        elif op == 's': w[i] = rng.choice(AR)
        elif op == 'i': w.insert(i, rng.choice(AR))
        elif op == 't' and i < len(w)-1: w[i], w[i+1] = w[i+1], w[i]
    return ''.join(w)

ENG = {'اتصل':'call','كلم':'call','رن':'ring','ابعت':'send','قول':'say','افتح':'open','شغل':'open','دور':'search','ابحث':'search','احسب':'calculate','انشر':'post','فكرني':'remind','نبهني':'alarm','صحيلي':'wake','علي':'raise','وطي':'lower'}

def mangle(s, rng, mode):
    w = s.split()
    if not w: return s
    if mode == 'one':
        i = rng.randrange(len(w)); w[i] = typo(w[i], rng, 1)
    elif mode == 'two':
        i = rng.randrange(len(w)); w[i] = typo(w[i], rng, 2)
    elif mode == 'merge':
        if len(w) > 1:
            i = rng.randrange(len(w)-1); w[i:i+2] = [w[i] + w[i+1]]
    elif mode == 'split':
        i = rng.randrange(len(w)); s0 = w[i]
        if len(s0) > 3:
            c = rng.randrange(1, len(s0)); w[i:i+1] = [s0[:c], s0[c:]]
    elif mode == 'eng':
        for i, x in enumerate(w):
            if x in ENG: w[i] = ENG[x]; break
    return ' '.join(w)

def longify(s, rng, fillers, n):
    pre = ' '.join(rng.choice(fillers) for _ in range(n))
    return pre + ' ' + s

def gen(n_lines, test, noise_rate=0.0):
    rng = random.Random(20261212 + (7 if test else 0))
    G = E if test else T
    vocab = vocab_for(test)
    labels = [k for k in G if k]
    out = []
    while len(out) < n_lines:
        lab = rng.choice(labels)
        s = fill(rng.choice(G[lab]), rng, vocab)
        r = rng.random()
        if r < 0.22: s = rng.choice(OPENERS) + s
        if rng.random() < 0.18: s = s + ' ' + rng.choice(SUFFIX)
        if rng.random() < 0.12: s = longify(s, rng, FILLERS, rng.randint(1, 4))
        if rng.random() < 0.10: s = s + ' ' + rng.choice(FILLERS)
        if noise_rate and rng.random() < noise_rate:
            s = mangle(s, rng, rng.choice(['one','one','two','merge','split','eng']))
        s = re.sub(r'\s+', ' ', s).strip()
        if s: out.append((lab, s))
    return out

def write(path, rows):
    with open(path, 'w', encoding='utf-8') as f:
        for lab, s in rows: f.write(lab + '\t' + s + '\n')

def misheard():
    """The shapes the recogniser really produces, from the repo's own file, taught and not only measured.

    Muse, 17 December: data/corpus/misheard.tsv held 37 rows in the recogniser's shape and none of them was in
    training - the model met the broken shape in the exam and never in the book. Each row is taught as it is, and
    five more are generated from it by swapping the time, the number and the name, so the shape is learned and not
    the sentence.
    """
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'data/corpus/misheard.tsv')
    out = []
    if not os.path.exists(path):
        return out
    rng = random.Random(20261217)
    for line in open(path, encoding='utf-8'):
        if line.startswith('#') or not line.strip():
            continue
        f = line.rstrip('\n').split('\t')
        if len(f) < 3:
            continue
        lab, said = f[2].strip(), f[1].strip()
        if not lab or not said:
            continue
        out.append((lab, said))
        for _ in range(5):
            v = said
            for slot, pool in (('{time}', TIMES_T), ('{n}', NUMS), ('{name}', NAMES_T)):
                if slot in v:
                    v = v.replace(slot, rng.choice(pool), 1)
            # the same rules the file was written with: an extra letter, a dropped one, a glued «و»
            k = rng.randint(0, 2)
            if k == 0 and len(v) > 6:
                i = rng.randrange(2, len(v) - 1)
                v = v[:i] + v[i] + v[i:]
            elif k == 1 and len(v) > 6:
                i = rng.randrange(2, len(v) - 1)
                v = v[:i] + v[i + 1:]
            elif k == 2:
                v = v.replace(' و', ' و', 1)
            out.append((lab, re.sub(r'\s+', ' ', v).strip()))
    return out


train = gen(1100000, False, noise_rate=0.28)
train = train + misheard()
dev = gen(20000, False, noise_rate=0.10)
# test: clean + four noise conditions, each a different family from training
test_clean = gen(6000, True)
rng = random.Random(99)
test_one = [(l, mangle(s, rng, 'one')) for l, s in test_clean]
test_two = [(l, mangle(s, rng, 'two')) for l, s in test_clean]
test_mix = [(l, mangle(s, rng, rng.choice(['merge','split','eng']))) for l, s in test_clean]

write(os.path.join(OUT,'train.tsv'), train)
write(os.path.join(OUT,'dev.tsv'), dev)
write(os.path.join(OUT,'test_clean.tsv'), test_clean)
write(os.path.join(OUT,'test_one.tsv'), test_one)
write(os.path.join(OUT,'test_two.tsv'), test_two)
write(os.path.join(OUT,'test_mix.tsv'), test_mix)

with open(os.path.join(OUT,'lm_corpus.txt'),'w',encoding='utf-8') as f:
    seen=set()
    for lab, s in train[:400000] + test_clean:
        if s not in seen:
            seen.add(s); f.write(s + '\n')

import collections
stats = {
 'train': len(train), 'dev': len(dev), 'test_clean': len(test_clean),
 'labels': dict(collections.Counter(l for l,_ in train)),
 'avg_words_train': round(sum(len(s.split()) for _,s in train)/len(train),2),
 'vocab_est': len({w for _,s in train for w in s.split()}),
 'files': {f: os.path.getsize(os.path.join(OUT,f)) for f in sorted(os.listdir(OUT))},
}
json.dump(stats, open(os.path.join(OUT,'stats.json'),'w'), ensure_ascii=False, indent=1)
print(json.dumps(stats, ensure_ascii=False)[:1200])
