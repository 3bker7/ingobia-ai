#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""مولّد الكوربس: من أمثلته وجدول التطبيقات والصرف المصري وطريقة كلامه.

Builds two files and a manifest, deterministically, from what is already in the repository:

  data/corpus/train.tsv     what a model may learn from
  data/corpus/heldout.tsv   what it is judged on, and it never touches the build
  data/corpus/MANIFEST.json how every row was made, and how many of each kind

The rules this generator holds itself to, because a corpus that breaks them measures nothing:

 1. A held-out sentence is never a training sentence: the two families of templates are written
    separately, the slot vocabularies are disjoint (names, times, notes, queries, status bodies,
    questions), and the app names in the held-out set use a different spelling from the ones the
    training set uses. After generation, any held-out row that still appears in the training rows or
    in the phrases the app itself was taught is dropped, and the manifest says how many.
 2. Every row says what kind of sentence it is. The accuracy number is reported per kind, never as
    one figure, because "92%" says nothing about whether he can open an app and everything about
    whether a dropped letter in a name is survivable.
 3. A row's label is what he meant, and the meaning comes from the phrase itself. Nothing here is
    labelled by what the current engine happens to answer.
 4. Rows are generated from our own grammar, the app table and his own examples. No closed model's
    output is in here (docs/TRAINING-KNOWLEDGE-2026-12-12.md, section 2).

Sources, all read from the repository at run time:
  data/his-examples.tsv          his own misspellings, the most valuable rows in the project
  data/apps-seed.tsv             the 65 apps, Arabic name, tier
  assets/apps.tsv                the spellings each app actually has, by transform
  assets/sections.tsv            the 15 places inside an app
  src/ai/ingobia/voice/IntentModel.java   the phrases the app was already taught (never held out)

Run: python3 tools/corpus_gen.py [--check] [--v2] [--out DIR] [--seed2 N]
  --check prints the counts and exits non-zero if a rule above is broken, without writing anything.
"""
import json
import os
import random
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "data", "corpus")
SEED = 20261212

# The kinds of sentence. The Arabic is what he reads; the key is what the files carry.
KINDS = [
    ("short", "أمر قصير: فعل واسم"),
    ("noun", "اسم لوحده من غير فعل"),
    ("long", "جملة طويلة فيها طلب وميعاد"),
    ("glued", "كلمة ملزوقة: افتحلي، كلمها، ابعتلها"),
    ("section", "جزء جوه التطبيق: الستوري، الشات، البوست"),
    ("lead", "مقدمة قبل الطلب: تمام، طب، هو، لا"),
    ("ask", "طلب ناقص: الفعل موجود واللي بيتكلم عنه مش موجود"),
    ("cannot", "طلب بره قدرة التطبيق: فلوس، حجز، شراء"),
    ("compound", "طلبين في نفس الجملة"),
    ("offdomain", "كلام بره المجال: أسئلة عامة وتقنية"),
    ("mangled_drop", "حرف ناقص"),
    ("mangled_swap", "حرفين مكان بعض"),
    ("mangled_double", "حرف مكرر"),
    ("mangled_insert", "حرف زيادة"),
]

# ---------------------------------------------------------------- reading the sources
def rows(path):
    """Every data row of a TSV, comments and blank lines dropped."""
    out = []
    with open(os.path.join(ROOT, path), encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line.strip() or line.lstrip().startswith("#"):
                continue
            out.append(line.split("\t"))
    return out


def app_table():
    """The 65 apps: (arabic name, tier). Order is the seed file's, so the output is stable."""
    apps = []
    for f in rows("data/apps-seed.tsv"):
        if len(f) >= 4:
            apps.append(f[1].strip())
    return apps


def app_spellings():
    """pkg -> the spellings that are really spellings, not damage.

    assets/apps.tsv carries every transform the variant generator can make, including the damaged ones
    (drop, insert, swap, double-expand). Those are typos, not names: using them as a clean slot would
    mean training on a misspelling and calling it the correct spelling. Only the prefixes, the suffixes
    a person actually glues on, the space-split and the Latin form are taken here.
    """
    keep = {"prefix-ال", "prefix-و", "prefix-ب", "prefix-ل", "suffix-ه", "suffix-ها", "suffix-ات",
            "space-split", "latin"}
    out = {}
    for f in rows("assets/apps.tsv"):
        if len(f) < 7:
            continue
        pkg, variant, transform = f[0], f[5].strip(), f[6].strip()
        if transform not in keep:
            continue
        if any("\u0600" <= c <= "\u06ff" or c.isascii() and c.isalpha() for c in variant) is False:
            continue
        out.setdefault(pkg, [])
        if variant and variant not in out[pkg]:
            out[pkg].append(variant)
    return out


def app_aliases():
    """pkg -> the other names he might use, from assets/apps.json (aliases and the franco form)."""
    out = {}
    data = json.load(open(os.path.join(ROOT, "assets", "apps.json"), encoding="utf-8"))
    for a in data.get("apps", []):
        names = []
        for v in a.get("aliases", []) + [a.get("franco", "")]:
            v = (v or "").strip()
            if v and v != a.get("ar", "").strip():
                names.append(v)
        if names:
            out[a.get("key", "")] = names
    return out


def sections():
    """(key, [arabic names]) for every place inside an app."""
    out = []
    for f in rows("assets/sections.tsv"):
        if len(f) >= 2 and f[0] != "key":
            names = [n.strip() for n in f[1].split(",") if n.strip()]
            out.append((f[0].strip(), names))
    return out


def taught_phrases():
    """Every phrase the app itself was taught, read out of IntentModel.java.

    These are training data, not a report set. A held-out sentence that is one of them would be scored
    against a model that already knows it, which is the mistake this whole file exists to avoid.
    """
    src = open(os.path.join(ROOT, "src/ai/ingobia/voice/IntentModel.java"), encoding="utf-8").read()
    out = set()
    for m in re.finditer(r'\{"[A-Z]+",\s*"([^"]*)"\}', src):
        for part in m.group(1).split("|"):
            p = part.strip()
            if p:
                out.add(p)
    for m in re.finditer(r'private static final String\[\] (?:VERBS|TIMEWORDS|STOP) = \{([^}]*)\}', src):
        for q in re.findall(r'"([^"]*)"', m.group(1)):
            if q:
                out.add(q)
    return out


def report_set_sentences():
    """Every sentence already used by one of the app's own report sets.

    A row that is in two report sets is counted twice and means nothing, so a held-out row that is
    already one of them is dropped and counted, not kept because it looks new here.
    """
    paths = ["assets/heldout.tsv", "assets/coverage-shaped.tsv", "assets/coverage-unseen.tsv"] + \
            ["assets/unseen%d.tsv" % i for i in range(2, 9)]
    out = set()
    for path in paths:
        full = os.path.join(ROOT, path)
        if not os.path.isfile(full):
            continue
        for f in rows(path):
            for cell in f:
                if cell.strip():
                    out.add(cell.strip())
    return out


def his_examples():
    """His own misspellings: heard, meant, where it came from."""
    out = []
    for f in rows("data/his-examples.tsv"):
        if len(f) >= 2 and f[1].startswith("app:"):
            out.append((f[0].strip(), f[1].strip()[4:], f[2].strip() if len(f) > 2 else ""))
    return out


# ---------------------------------------------------------------- the slots, disjoint by design
# No name here is in the app's own stop list (محمود، سارة، خالد، محمد، بابا، ماما، سلمى): a name the
# engine deliberately ignores would make the held-out sentence easier than the training one.
NAMES_T = ["منى", "يوسف", "أخويا", "أختي", "صاحبي", "حسن", "فاطمة", "كريم", "نادية", "عمر",
           "عمي", "الدكتور", "البواب", "جدو", "صاحبة ماما", "ابن عمي"]
NAMES_H = ["هدير", "نور", "طارق", "مراتي", "ابني", "بنتي", "المدير", "زميلي", "شريف", "رانيا",
           "إسلام", "خالي", "جارنا", "المعلم", "بنت خالتي", "أبويا"]

TIMES_T = ["بكرة", "النهارده", "٧ الصبح", "٥ العصر", "بعد ساعة", "بعد ١٠ دقايق", "الخميس", "بعد نص ساعة"]
TIMES_H = ["الأحد الجاي", "بعد ربع ساعة", "٦ المغرب", "١١ الظهر", "بعد يومين", "السبت الصبح", "بعد تلات ساعات"]

NOTES_T = ["اشتري فاكهة", "كلم الدكتور", "ادفع الكهربا", "روح الجيم", "اشحن الرصيد", "احجز تذكرة", "اسقي الزرع"]
NOTES_H = ["اشتري لبس", "زور عمتي", "دفع الميه", "روح الدرس", "اشحن الكارت", "احجز دكتور أسنان", "جيب بنزين"]

QUERIES_T = ["قهوة", "مطعم قريب", "صيدلية", "حداد", "مستشفى", "شاحن", "سماعات", "مطعم سمك"]
QUERIES_H = ["فطار", "حلاق", "سباك", "كهربائي", "جيم قريب", "مكتبة", "سوبر ماركت", "ورشة"]

STATUS_T = ["صلي على النبي", "الحمد لله", "ربنا يكرم", "اللهم بلغنا", "صباح الخير", "على خير"]
STATUS_H = ["يوم سعيد", "ربنا يحفظكم", "بالتوفيق للجميع", "صباح الفل", "تصبح على خير"]

NAMES_C = ["سعيد", "أمينة", "حسين", "لولي", "بنت عمي", "أستاذ محسن", "الشيف", "ميمي"]
TIMES_C = ["بعد بكرة", "الساعة ٤ الفجر", "نص الليل", "بعد أسبوع", "الجمعة الجاية"]
NOTES_C = ["أروح البنك", "أكلم صاحب الشغل", "أدفع القسط", "أشتري دواء", "أروح الحلاق"]
QUERIES_C = ["عربية", "تكييف", "شاشة موبايل", "دكتور أطفال", "بقالة"]
STATUS_C = ["ربنا يوفق", "جمعة مباركة", "الحمد لله على كل حال"]
NUMS_C = ["١٣", "٢٢", "٣٦", "٤٥", "٦٥", "٧٥"]
OFF_C = ["امتى أجدد الباقة", "الموبايل بيبقي سخن ليه", "ازاي أقرا رسايل الشركة",
         "التطبيق مش بيبعت إشعارات", "الواي فاي بيقطع كل شوية", "ازاي أمسح تطبيق مش محتاجه"]

NUMS_T = ["١٠", "٢٠", "٢٥", "٧", "٣", "١٢", "١٥", "٤٠", "٩", "٦"]
NUMS_H = ["٣٠", "١١", "٨", "٥٠", "١٠٠", "٤", "٢", "١٨"]

# Questions outside the command domain. The correct answer to every one of them is "this is not a
# command", so acting on one is the worst thing the engine can do and a refusal is a pass.
OFF_T = ["التليفون بيسخن ليه", "الواتساب مش بيفتح", "البطارية بتخلص بسرعة", "النت واقع",
         "الشاشة بتتهز", "الكاميرا مش شغالة", "امتى هينزل التحديث", "ازاي أنقل الصور",
         "الواي فاي مش بيوصل", "الموبايل بيقفل لوحده", "ليه التطبيقات بتاخد مساحة",
         "ازاي أمسح الكاش", "ايه معنى الرام", "ازاي أشحن الموبايل بسرعة", "الجو عامل ايه",
         "انت مين", "عامل ايه", "ايه الأخبار", "البلوتوث مش بيلاقي السماعة", "ازاي أعمل باك أب"]
OFF_H = ["الشاحن مش بيشحن", "التاتش مش مظبوط", "الموبايل بيسخن من غير ما أعمل حاجة",
         "ازاي أنقل الواتس من موبايل لموبايل", "الصور مش بتتحمل", "السماعة فيها وش",
         "ايه أحسن موبايل في السعر ده", "امتى التحديث الجديد", "اللمس بيعلق",
         "ازاي أفضى مساحة", "الإنترنت بيقطع", "الكيبورد بيقفل", "ازاي أغير الخلفية",
         "الوقت بيغيّر لوحده ليه", "التطبيق بيهنج لما أفتحه", "صوت الإشعار مش بيطلع"]

# Egyptian morphology as a table rather than a rule: the verb with the person or the preposition glued
# on. The two families are disjoint, so a glued form in the held-out set is never one the training set
# has seen.
GLUED_T = {
    "CALL": ["كلمها", "كلمه", "كلمهم", "رن عليها"],
    "SEND": ["ابعتلها", "ابعتله", "قولها اني جاي", "ابعتلهم رسالة"],
    "OPEN": ["افتحلي {app}", "شغللي {app}", "افتحه دلوقتي"],
    "SEARCH": ["دورلي على {q}", "ابحثلي عن {q}"],
    "NOTE": ["اكتبلي {note}"],
    "CALENDAR": ["ضيفلي موعد {time}"],
    "ALARM": ["نبهني {time} عشان أصحى"],
}
GLUED_H = {
    "CALL": ["اتصل بيه", "كلميني", "رن عليهم"],
    "SEND": ["قولهم اني جاي", "ابعتلي رسالة", "قوليلها اني وصلت"],
    "OPEN": ["وريني {app}", "افتح لي {app}", "شغلليها"],
    "SEARCH": ["دورلي في جوجل على {q}", "ابحثلي في يوتيوب عن {q}"],
    "NOTE": ["سجلها عندك {note}"],
    "CALENDAR": ["حطلي موعد {time}"],
    "ALARM": ["صحيلي {time} بدل الساعة"],
}

# ---------------------------------------------------------------- the templates
# TRAIN family: how he asks when he is being direct.
T = {
    "CALL": ["اتصل بـ{name}", "كلم {name}", "رن على {name}"],
    "SEND": ["ابعت رسالة لـ{name}", "ابعت واتس لـ{name}", "قول لـ{name} اني جاي"],
    "OPEN": ["افتح {app}", "شغل {app}", "ادخل على {app}"],
    "SEARCH": ["دور على {q}", "ابحث عن {q}", "دور في يوتيوب على {q}"],
    "TORCH": ["شغل الكشاف", "طفي النور", "شغل الفلاش", "اقفل الكشاف", "افتح الكشاف",
              "اقفل النور", "شغل النور شوية"],
    "VOLUME": ["علي الصوت", "وطي الصوت", "اسكت", "ارفع الصوت شوية", "خلي الصوت عالي",
               "اسكت خالص", "نزل الصوت شوية"],
    "ALARM": ["نبهني {time}", "صحيلي {time}"],
    "TIMER": ["مؤقت {n} دقايق", "اعمل مؤقت {n} دقيقة", "حط مؤقت {n} دقايق"],
    "CALC": ["احسب {n} في {n}", "كام {n} ناقص {n}"],
    "NOTE": ["اكتب ملاحظة {note}", "سجل ملاحظة {note}"],
    "REMIND": ["فكرني {time}", "فكرني {time} بـ«{note}»"],
    "CALENDAR": ["ضيف موعد {time}", "موعد {time} مع {name}"],
    "STATUS": ["انشر حالة", "حالة جديدة", "انشر حالة {status}", "حط حالة {status}",
               "اكتب حالة {status} وانزلها"],
}

# HELD family: the same requests, said differently - polite openers, other verb forms, the object
# before the verb. A different family on purpose: the question is whether the engine generalises past
# the phrasing it was written for, not whether it memorised the one it was.
H = {
    "CALL": ["محتاج اكلم {name} حالا", "تقدر ترن على {name}", "لو سمحت كلم {name}"],
    "SEND": ["ممكن تبعت لـ{name} رسالة", "عايز ابعت واتس لـ{name}", "قول لـ{name} ان الموعد اتأجل"],
    "OPEN": ["عايز أفتح {app}", "محتاج أشوف {app}", "ادخل {app} بسرعة"],
    "SEARCH": ["عايز أدور على {q}", "محتاج أبحث عن {q}", "ابحث عن {q} من فضلك"],
    "TORCH": ["طفي الفلاش", "النور شغال؟", "افتح الفلاش"],
    "VOLUME": ["ارفع الصوت", "نزل الصوت", "الصوت واطي", "خلي الصوت واطي"],
    "ALARM": ["حط منبه {time}", "المنبه {time}", "عايز أصحى {time}"],
    "TIMER": ["عد تنازلي {n} دقايق", "عايز مؤقت {n} دقيقة"],
    "CALC": ["كام {n} زايد {n}", "احسبلي {n} على {n}"],
    "NOTE": ["ضيف ملاحظة {note}", "عايز أسجل {note}"],
    "REMIND": ["ذكرني {time}", "محتاج تفكرني {time}"],
    "CALENDAR": ["حط موعد {time}", "عايز أضيف موعد {time}"],
    "STATUS": ["حط ستوري {status}", "انزل حالة {status}"],
}

# A THIRD family. Written after the engine was measured on the first two, on purpose: the defects the
# held-out slice found are going to be fixed, and a number measured on the sentences that found them is a
# number on sentences the fix was written for. This family is the one a fix is judged on, because it
# existed before the fix. Its slots are its own again, and none of its shapes is in either other family.
C = {
    "CALL": ["رن على {name} وقولي لما يرد", "محتاج اسمع صوت {name}", "كلم {name} من التليفون ده"],
    "SEND": ["ابعت لـ{name} سلام وقولي بعت", "قول لـ{name} اني مش هقدر أجي", "ابعت لـ{name} كلمة اني وصلت"],
    "OPEN": ["شغللي {app} من فضلك", "محتاج {app} دلوقتي", "افتح {app} وقفل الشاشة اللي قبلها"],
    "SEARCH": ["دور على {q} وقولي فين", "محتاج أعرف {q} فين", "ابحث عن {q} وقولي أقرب واحد"],
    "TORCH": ["شغل النور من فضلك", "الفلاش شغال ولا لأ", "اقفل الكشاف خالص"],
    "VOLUME": ["الصوت عالي خالص", "نزل الصوت شوية من فضلك", "ارفع الصوت شوية بس"],
    "ALARM": ["نبهني {time} ومتنساش", "محتاج أصحى {time} بالظبط", "صحيلي {time} لو نمت"],
    "TIMER": ["حط لي مؤقت {n} دقايق", "عايز عداد {n} دقيقة", "مؤقت {n} دقايق من دلوقتي"],
    "CALC": ["{n} في {n} يساوي كام", "احسب لي {n} ناقص {n}", "محتاج أعرف {n} على {n}"],
    "NOTE": ["سجل عندك {note}", "اكتب في الملاحظات {note}", "خلي بالك من {note}"],
    "REMIND": ["فكرني بعدين بـ{note}", "محتاج تذكير {time} بـ{note}", "ذكرني اني {note}"],
    "CALENDAR": ["عندي موعد {time} ضيفه", "ضيف للتقويم موعد {time}", "حطلي موعد {time} في التقويم"],
    "STATUS": ["انشر {status} في الحالة", "حط حالة {status} دلوقتي", "ستوري {status} على الواتس"],
}

# The long sentence: an opener, a clause, and when it should happen.
LONG_T = ["ممكن {clause} {tail}", "ياريت {clause} {tail}", "لو سمحت {clause} {tail}"]
LONG_H = ["تقدر {clause} {tail}", "أنا عايز {clause} {tail}", "محتاج {clause} {tail}"]
CLAUSE_T = {"CALL": "تكلم {name}", "OPEN": "تفتح {app}", "SEARCH": "تدور على {q}",
            "SEND": "تبعت رسالة لـ{name}", "ALARM": "تنبهني {time}", "NOTE": "تكتب ملاحظة {note}",
            "REMIND": "تفكرني {time}", "CALENDAR": "تضيف موعد {time}"}
CLAUSE_H = {"CALL": "ترن على {name}", "OPEN": "تشغل {app}", "SEARCH": "تبحث عن {q}",
            "SEND": "تقول لـ{name} اني جاي", "ALARM": "تصحيني {time}", "NOTE": "تسجل {note}",
            "REMIND": "تذكرني {time}", "CALENDAR": "تحط موعد {time}"}
TAIL_T = ["بعد شوية", "دلوقتي", "بعد ما تخلص", "قبل ما أنام"]
# for the intents whose clause already carries a time, the tail says why, not when
TAIL_PLAIN_T = ["ومتنساش", "عشان محتاجها", "من فضلك", "بسرعة"]
TAIL_PLAIN_H = ["لو ينفع", "عشان مش هعرف أفتكر", "من فضلك", "بسرعة"]
TIME_INTENTS = ("ALARM", "REMIND", "CALENDAR")
TAIL_H = ["بكرة الصبح", "حالا لو ينفع", "بعد ما أرجع", "النهارده بالليل"]

# A place inside an app. All of these are OPEN: the section is the target, not the action.
SECTION_T = ["افتح الستوري على {app}", "وريني الشات في {app}", "افتح البوستات في {app}",
             "الشات بتاع {app}", "افتح الكومنتات في {app}", "افتح الاعدادات في {app}"]
SECTION_H = ["الستوري بتاعت {app}", "افتح الريلز في {app}", "خش على البروفايل في {app}",
             "افتح البحث في {app}", "افتح الاشعارات في {app}", "وريني الجروبات في {app}"]

# Two requests in one breath: eleven training shapes and eight held shapes. The held family uses connectors
# the training family never uses (ثم، وعقب كده، وبعدين ما), so a model that learned one connector cannot pass it
# by pattern alone. Every shape here has two requests and only two: three is the ASK case, not a split.
# The leads he actually starts a sentence with, in his order of frequency; the held family uses four he
# does not, so a lead shape can never be in both.
LEAD_T = ["تمام", "طب", "هو", "لا"]
LEAD_H = ["معلش", "ايوة", "خلاص", "بص"]

COMPOUND_T = ["افتح {app} وابعت رسالة لـ{name}", "كلم {name} وبعدين افتح {app}",
              "شغل {app} ودور على {q}",
              # added 13 December 2026: the pairs he actually chains, and both orders of each, because
              # the order is the thing a splitter must keep
              "ابعت رسالة لـ{name} وشغل {app}", "افتح {app} وكلم {name}",
              "دور على {q} وافتح {app}", "كلم {name} وانشر {status} في الحالة",
              "افتح النور وافتح {app}", "نبهني {time} وكلم {name}",
              "شغل {app} واكتب ملاحظة {note}",
              "ابعت رسالة لـ{name} وبعدين انشر {status} في الحالة"]
COMPOUND_H = ["ابعت رسالة لـ{name} وافتح {app}", "دور على {q} وشغل {app}",
              "نبهني {time} وافتح {app}",
              # the held family uses connectors and pairs the training family never uses
              "بعد ما تفتح {app} دور على {q}", "شغل {app} بعدها نبهني {time}",
              "دور على {q} وكمان كلم {name}", "انشر {status} في الحالة وشغل {app}",
              "افتح {app} بعد كده سجل عندك {note}"]

# The two labels the corpus had none of until 13 December 2026, although the shipped model has both classes.
# ASK is a request that names the action and not the thing it acts on: the only right answer is to ask, and a
# generator that only emits resolvable requests trains a router that never asks. CANNOT is a request the app
# cannot carry out at all - money, booking, buying, the things outside a phone-control app - and naming it
# keeps the router from mapping them onto an action it can perform.
# «زود الصوت شوية» was in this list until 13 December 2026 and was wrong: the app can do it, so it is a
# complete command, and a corpus that calls it ASK teaches the model to ask for something it can perform.
ASK_T = ["ابعت رسالة", "كلم", "افتح", "افتح التطبيق", "انشر حالة", "نبهني", "فكرني",
         "اكتب ملاحظة", "حط موعد", "شغل", "دور على", "احسب", "ابعت رسالة لحد"]
ASK_H = ["ابعت", "كلم حد", "افتح حاجة", "افتح برنامج", "انشر", "اضرب",
         "اكتب حاجة", "ضيف موعد", "شغل حاجة", "ابحث", "وريني",
         # «صوت عالي شوية» و«نبهني الصبح» و«نبهني بعدين» were here until 13 December 2026 and were wrong:
         # a vague time is still a time, and a volume request with a direction is complete.
         "رن على حد", "ابعت رسالة لحد", "حط مؤقت", "سجل حاجة", "دور على حاجة",
         "شغل حاجة من التطبيقات", "بعت رسالة", "افتح البرنامج", "شغل التطبيق", "اكتب",
         "سجل", "حط", "احسب لي", "ابحث عن", "نبهني في ميعاد", "فكرني في معاد", "دور على حاجه"]
CANNOT_T = ["ادفع الفاتورة", "حول الفلوس", "احجز لي طيارة", "احجز فندق", "نزل الفيديو",
            "اشتري حاجة من نون", "ابعت ايميل", "افتح الباب", "اطلب اوبر", "اشحن الرصيد"]
CANNOT_H = ["ادفع الاشتراك", "ابعت فلوس لحد", "احجز تذكرة قطار", "اطلب اكل من بره",
            "اشتري من امازون", "ابعت رسالة على الايميل", "شغل التلفزيون", "احجز دكتور",
            "حول رصيد", "ادفع النت", "اسحب فلوس من الماكينة", "احجز اوضة في فندق",
            "اشتري تليفون جديد", "ادفع كهربا", "بعت طرد", "اشحن كارت الشحن",
            "اطلب تاكسي", "احجز عيادة", "اشتري هدية", "حول مبلغ لحد", "ادفع القسط"]

AR = "ابتثجحخدذرزسشصطظعغفقكلمنهويىءأإآة"


class Slots(object):
    def __init__(self, names, times, notes, queries, status, nums):
        self.names, self.times, self.notes = names, times, notes
        self.queries, self.status, self.nums = queries, status, nums


TRAIN_SLOTS = Slots(NAMES_T, TIMES_T, NOTES_T, QUERIES_T, STATUS_T, NUMS_T)
HELD_SLOTS = Slots(NAMES_H, TIMES_H, NOTES_H, QUERIES_H, STATUS_H, NUMS_H)
THIRD_SLOTS = Slots(NAMES_C, TIMES_C, NOTES_C, QUERIES_C, STATUS_C, NUMS_C)


def slot_values(kind, slots, apps):
    return {"name": slots.names, "app": apps, "q": slots.queries, "time": slots.times,
            "note": slots.notes, "status": slots.status, "n": slots.nums}[kind]


ROT = 0          # the second seed's rotation of the slot fillings; 0 is the corpus as it was


def fillings(template, slots, apps, cap):
    """Every filling of a template, deterministically, up to cap, with a different value per slot.

    Not a random sample: the same corpus must come out of the same seed on every machine, and a diff in
    the generated file must mean a change in this generator and nothing else. A template with two slots
    («افتح {app} وابعت رسالة لـ{name}») gets two different values, offset from each other, so a compound
    sentence never says the same name twice.
    """
    kinds = []
    for k in re.findall(r"\{(\w+)\}", template):
        if k not in kinds:
            kinds.append(k)
    if not kinds:
        return [template]
    lists = [slot_values(k, slots, apps) for k in kinds]
    n = min([cap] + [len(l) for l in lists])
    out = []
    for i in range(n):
        sentence = template
        for j, k in enumerate(kinds):
            v = lists[j][(i + 3 * j + ROT) % len(lists[j])]
            sentence = sentence.replace("{" + k + "}", v)
        out.append(sentence)
    return out


def fill(template, slots, rng, apps):
    def one(m):
        k = m.group(1)
        if k == "name":
            return rng.choice(slots.names)
        if k == "app":
            return rng.choice(apps)
        if k == "q":
            return rng.choice(slots.queries)
        if k == "time":
            return rng.choice(slots.times)
        if k == "note":
            return rng.choice(slots.notes)
        if k == "status":
            return rng.choice(slots.status)
        if k == "n":
            return rng.choice(slots.nums)
        if k == "clause":
            raise AssertionError("clause is expanded by the caller")
        return m.group(0)
    return re.sub(r"\{(\w+)\}", one, template)


# ---------------------------------------------------------------- the typo model
# The four faults his own examples show (data/his-examples.tsv): a letter dropped, a letter inserted, two
# letters swapped, a letter doubled. One fault per sentence, on a content word, never on a stop word -
# repairing a stop word is not the problem being measured.
def damage(word, op, rng):
    w = list(word)
    if len(w) < 3:
        return word
    i = rng.randrange(1, len(w) - 1)
    if op == "drop":
        del w[i]
    elif op == "swap":
        if i < len(w) - 1:
            w[i], w[i + 1] = w[i + 1], w[i]
    elif op == "double":
        w.insert(i, w[i])
    elif op == "insert":
        w.insert(i, rng.choice(AR))
    return "".join(w)


def mangled(sentence, op, rng):
    words = sentence.split()
    # the longest word is the content word: a name, an app, a note
    best, at = -1, -1
    for i, w in enumerate(words):
        if len(w) > best:
            best, at = len(w), i
    if at < 0:
        return sentence
    words[at] = damage(words[at], op, rng)
    return " ".join(words)


# ---------------------------------------------------------------- building
# --- the owner's corrections, ported into the generator on 23 December 2026 -------------------------
# These were corrections he made to the corpus by hand, and until today they lived only in the frozen files:
# any regeneration quietly put the wrong expectation back. Each one is here as a rule, with the sentence or the
# words it acts on, so the drift check can prove the generator still makes the file he corrected.
#
# 1. A statement about the phone's own state is answered with the state, not acted on (19 December: «واحد بيقولك
#    الصوت واطي مش بيقولك وطّيه»). The generator still writes these as TORCH/VOLUME commands, which is the
#    expectation the app had before his rule.
STATE_STATEMENTS = {
    "الفلاش مفتوح", "الكشاف شغال؟", "النور شغال؟",          # held-out, the noun family and the short family
    "الصوت عالي", "الصوت واطي",                             # held-out, twice: the noun family and the short family
    "الفلاش شغال ولا لأ", "الصوت عالي خالص",                # the second held-out seed
}
# 2. A day with no hour on it is not an alarm time: the app has to ask what time he means. He corrected
#    «الأحد الجاي» and «الخميس» by hand; main's decision on 23 December is that this is the rule and not the two
#    phrases - «الجمعة الجاية» and «بعد يومين» are the same sentence with different words, and the app already
#    offers «أصحيك الأحد الساعة ٨ الصبح؟» rather than setting anything silently. That makes this corpus v2: the
#    same families, a different expectation on these rows, its own baselines beside the frozen v1.
#
#    Where the line is drawn: a weekday name and an explicit day offset («بعد يومين»، «بعد أسبوع») carry no hour at
#    all, so the app has nothing to set. «بكرة»، «النهارده» and «بعد بكرة» do carry one the way people say them -
#    tomorrow morning - and v1 already treats them as actions; changing those is a separate decision and would
#    move 61 training rows, so they stay out and are named here rather than left implicit.
#    The rule lives behind --v2 and is off by default: v1 is frozen and the drift check has to keep reproducing it
#    byte for byte. `--v2` writes the candidate v2 files somewhere else (--out), so v1 keeps its numbers and v2 can
#    be measured beside it before anything is switched over.
V2_DAY_WITHOUT_HOUR = ("الأحد الجاي", "الجمعة الجاية", "الخميس", "بعد يومين", "بعد أسبوع")
# the two phrases v1 corrects by hand, and the only ones its rule may touch
V1_BARE_DAY_ASK = ("الأحد الجاي", "الخميس")
DAY_WITHOUT_HOUR = V1_BARE_DAY_ASK
# named apart from the generator's own TIME_INTENTS on purpose: that one decides which tail a template gets,
# and shadowing it changed the sentences themselves the first time this was written - 105 training rows came out
# different, which is how a port of three corrections turned into a rewrite of the corpus.
DAY_ASK_INTENTS = {"ALARM", "CALENDAR", "REMIND", "NOTE"}
# 3. A bare «وريني» is not a question (19 December): it opens the screen that shows the last sentence heard.
#    It sat in the held-out ASK templates, so every regeneration expected a question he had ruled out.
BARE_SHOW = "وريني"


def use_v2(on):
    """Switch the day-without-hour rule between the frozen v1 (two phrases) and the general v2.

    v2 is the default since 23 December: it is the corpus the suite measures and the rule the app runs. --v1
    reproduces the frozen set, which is kept under data/corpus/v1/ so the numbers already reported keep their meaning.
    """
    global DAY_WITHOUT_HOUR
    DAY_WITHOUT_HOUR = V2_DAY_WITHOUT_HOUR if on else V1_BARE_DAY_ASK


def corrections(rows):
    """Apply the owner's corrections to the rows as they were generated, and say nothing else.

    Applied here rather than by editing the phrase lists: taking the state phrases out of the TORCH/VOLUME
    lists churns 221 damaged rows and renumbers every row after them, which is a re-baseline, and the row
    numbers already quoted to him would point at different sentences.
    """
    out = []
    for kind, intent, sentence, source in rows:
        fixed = intent
        if sentence in STATE_STATEMENTS:
            fixed = "STATE"
        elif intent in DAY_ASK_INTENTS and any(d in sentence for d in DAY_WITHOUT_HOUR):
            fixed = "ASK"
        elif sentence == BARE_SHOW:
            fixed = "OPEN"
        out.append((kind, fixed, sentence, source))
    return out


def build():
    rng = random.Random(SEED + ROT)
    apps_all = app_table()
    spell = app_spellings()
    secs = sections()
    train, held, third = [], [], []

    def add(bucket, kind, intent, sentence, source):
        s = " ".join(sentence.split())
        # a doubled article is a fault in the variant table, not a spelling, and it is refused at the
        # source (the variant filter) rather than collapsed here: «الالة» is «ال» + «الة», so a rule
        # that strips a repeated «ال» would turn a real name into a different word
        if s:
            bucket.append((kind, intent, s, source))

    # --- the app spellings: every app gets one spelling in training and a different one when it has
    # one, so an app's name is known and its other spelling is not.
    apps_train, apps_held = [], []
    pkg_by_name = {}
    for f in rows("data/apps-seed.tsv"):
        if len(f) >= 4:
            pkg_by_name[f[1].strip()] = f[0].strip()
    for name in apps_all:
        pkg = pkg_by_name.get(name, "")
        variants = [v for v in spell.get(pkg, []) if v and v != name]
        # a real spelling of the same name: the article, or the split form, never a damaged one
        def arabic_only(v):
            return all("\u0600" <= c <= "\u06ff" or c == " " for c in v)
        # the article form is the other way he says a name; a «و» or «ب» glued on the front is a
        # conjunction inside a sentence, not a name, so it is not a spelling a bare name can take
        nice = [v for v in variants
                if arabic_only(v) and v != name and not v.startswith("الال")
                and v.startswith("ال") and " " not in v]
        apps_train.append(name)
        apps_held.append(nice[0] if nice else name)

    # --- coverage first, and it is a promise rather than a sample: every app in the table appears in
    # training at least twice and in two different phrasings (plan row 22).
    for name in apps_all:
        add(train, "short", "OPEN", "افتح " + name, "coverage: every app, direct")
        add(train, "short", "OPEN", "شغل " + name, "coverage: every app, second verb")
        add(train, "noun", "OPEN", name, "coverage: every app, the name alone")
    # the article form he actually uses, for the first half of the table; the other half says it with
    # the article in the held-out set, so the same spelling is never both taught and judged
    for name in apps_all[:15]:
        art = name if name.startswith("ال") else "ال" + name
        add(train, "noun", "OPEN", art, "coverage: the name with its article")

    # --- short commands
    for intent, templates in T.items():
        for tpl in templates:
            for sentence in fillings(tpl, TRAIN_SLOTS, apps_train, 8):
                add(train, "short", intent, sentence, "short: train family")
    for intent, templates in H.items():
        for tpl in templates:
            for sentence in fillings(tpl, HELD_SLOTS, apps_held, 6):
                add(held, "short", intent, sentence, "short: held family")

    # --- the name alone, with no verb at all. His way of saying it most of the time.
    for intent, words in {"OPEN": ["الرسايل", "الكاميرا", "الانستجرام", "يوتيوب", "الفيسبوك", "المتجر"],
                          "TORCH": ["الكشاف", "النور", "الفلاش"],
                          "VOLUME": ["الصوت"]}.items():
        for w in words:
            add(train, "noun", intent, w, "noun: train")
    for intent, words in {"OPEN": ["الخرايط", "الدرايف", "الترجمة", "المنبه", "التقويم"],
                          "TORCH": ["الكشاف شغال؟", "الفلاش مفتوح"],
                          "VOLUME": ["الصوت عالي", "الصوت واطي"]}.items():
        for w in words:
            add(held, "noun", intent, w, "noun: held")
    # and every app said on its own, in its other spelling: a name with no verb is a whole request
    aliases = app_aliases()
    for name in apps_all:
        pkg = pkg_by_name.get(name, "")
        for alias in aliases.get(pkg, []):
            if any("\u0600" <= c <= "\u06ff" for c in alias) and len(alias) > 2:
                add(held, "noun", "OPEN", alias, "noun: held, the app's other name")
    for name in apps_held[15:30]:
        add(held, "noun", "OPEN", name, "noun: held, the app name alone in its other spelling")

    # --- the long sentence
    for intent, clause in CLAUSE_T.items():
        for tpl in LONG_T:
            for tail in (TAIL_PLAIN_T if intent in TIME_INTENTS else TAIL_T):
                body = tpl.replace("{clause}", clause).replace("{tail}", tail)
                for sentence in fillings(body, TRAIN_SLOTS, apps_train, 4):
                    add(train, "long", intent, sentence, "long: train family")
    for intent, clause in CLAUSE_H.items():
        for tpl in LONG_H:
            for tail in ((TAIL_PLAIN_H if intent in TIME_INTENTS else TAIL_H)[:3]):
                body = tpl.replace("{clause}", clause).replace("{tail}", tail)
                # an app at a time to come is an offer, not an open (main's design decision, 21 December): the app
                # asks once per app and never opens it by itself, so the row expects a question, not an action
                expected_intent = intent
                if "OPEN" == intent and tail in ("بكرة الصبح", "بعد ما أرجع"):
                    expected_intent = "ASK"
                for sentence in fillings(body, HELD_SLOTS, apps_held, 3):
                    add(held, "long", expected_intent, sentence, "long: held family")

    # --- the glued forms
    for intent, forms in GLUED_T.items():
        for form in forms:
            for sentence in fillings(form, TRAIN_SLOTS, apps_train, 6):
                add(train, "glued", intent, sentence, "glued: train family")
    for intent, forms in GLUED_H.items():
        for form in forms:
            for sentence in fillings(form, HELD_SLOTS, apps_held, 6):
                add(held, "glued", intent, sentence, "glued: held family")

    # --- a place inside an app: the section is the target
    for tpl in SECTION_T:
        for name in apps_train:
            add(train, "section", "OPEN", fill(tpl, TRAIN_SLOTS, rng, [name]), "section: train family")
    for tpl in SECTION_H:
        for name in apps_held:
            add(held, "section", "OPEN", fill(tpl, HELD_SLOTS, rng, [name]), "section: held family")
    # every section's own word, so no section is only ever reached through one template
    for key, names in secs:
        for nm in names[:2]:
            add(train, "section", "OPEN", "افتح " + nm, "section: every section word")

    # --- two requests in one breath. The label says so: the right answer is to split it, not to guess.
    for tpl in COMPOUND_T:
        for sentence in fillings(tpl, TRAIN_SLOTS, apps_train, 6):
            add(train, "compound", "COMPOUND", sentence, "compound: train family")
    for tpl in COMPOUND_H:
        for sentence in fillings(tpl, HELD_SLOTS, apps_held, 6):
            add(held, "compound", "COMPOUND", sentence, "compound: held family")

    # --- a lead-in before the request. His own messages start with a filler far more often than with the
    # verb («تمام …», «طب …», «هو …», «لا …»), and a verb-first corpus has none of those shapes. Only the
    # lead changes: the body is a short sentence that already exists, with its own intent and its own slots.
    for i, (kind_, intent, body, src) in enumerate([r for r in train if r[0] == "short"]):
        if i % 9:
            continue
        add(train, "lead", intent, LEAD_T[i % len(LEAD_T)] + " " + body, "lead: train, body from a short row")
    for i, (kind_, intent, body, src) in enumerate([r for r in held if r[0] == "short"]):
        if i % 6:
            continue
        add(held, "lead", intent, LEAD_H[i % len(LEAD_H)] + " " + body, "lead: held, body from a short row")

    # --- a request with a piece missing, and a request the app cannot carry out
    for sentence in ASK_T:
        add(train, "ask", "ASK", sentence, "ask: train family, the action without the thing")
    for sentence in ASK_H:
        add(held, "ask", "ASK", sentence, "ask: held family, the action without the thing")
    for sentence in CANNOT_T:
        add(train, "cannot", "CANNOT", sentence, "cannot: train family, outside what the phone can do")
    for sentence in CANNOT_H:
        add(held, "cannot", "CANNOT", sentence, "cannot: held family, outside what the phone can do")

    # --- the third family: the sentences a fix will be judged on, because they existed before it
    for intent, templates in C.items():
        for tpl in templates:
            for sentence in fillings(tpl, THIRD_SLOTS, apps_held, 5):
                add(third, "short", intent, sentence, "third family: written before the fix")
    for q in OFF_C:
        add(third, "offdomain", "OTHER", q, "third family: outside the domain")
    for key, names in secs:
        for nm in names[2:3]:
            add(third, "section", "OPEN", "افتح " + nm + " في " + apps_held[len(nm) % len(apps_held)],
                "third family: a section word inside an app")

    # --- outside the domain
    for q in OFF_T:
        add(train, "offdomain", "OTHER", q, "offdomain: train")
    for q in OFF_H:
        add(held, "offdomain", "OTHER", q, "offdomain: held")

    # --- his own misspellings, straight from his examples
    for heard, pkg, where in his_examples():
        add(train, "mangled_drop", "OPEN", heard, "his example: " + (where or "his words"))

    # --- damage, on the held-out slots and on the training slots, one fault per sentence. The fault
    # model is his own (a letter dropped, inserted, swapped, doubled); what differs is the sentence.
    train_bases = [r for r in train if r[0] in ("short", "long", "glued")
                   and r[1] not in ("OTHER", "COMPOUND")]
    held_bases = [r for r in held if r[0] in ("short", "long", "glued")
                  and r[1] not in ("OTHER", "COMPOUND")]
    rng.shuffle(train_bases)
    rng.shuffle(held_bases)
    for op in ("drop", "swap", "double", "insert"):
        for kind, intent, sentence, _ in held_bases[:90]:
            add(held, "mangled_" + op, intent, mangled(sentence, op, rng),
                "damage: one " + op + " on a content word, held-out slots")
        for kind, intent, sentence, _ in train_bases[:70]:
            add(train, "mangled_" + op, intent, mangled(sentence, op, rng),
                "damage: one " + op + " on a content word, training slots")

    third_bases = [r for r in third if r[0] == "short" and r[1] not in ("OTHER", "COMPOUND")]
    rng.shuffle(third_bases)
    for op in ("drop", "swap", "double", "insert"):
        for kind, intent, sentence, _ in third_bases[:40]:
            add(third, "mangled_" + op, intent, mangled(sentence, op, rng),
                "third family: one " + op + " on a content word")

    return train, held, third


def fold(s):
    """The sentence as the app compares it: letters folded, diacritics gone, spacing collapsed.

    The guard in tools/corpus_check.py has compared the folded form since 17 December (owner review: a held-out
    «خرائط» and a training «خرايط» are one sentence to the app). This generator still compared literal text, so on
    19 December two rows it wrote for the new app names were the same sentence as a training row and the check
    caught them - the generator was weaker than its own guard. It now folds the same way before it drops anything.
    """
    s = (s or "").strip()
    s = re.sub(r"[\u064B-\u0652\u0640]", "", s)
    s = s.replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ى", "ي").replace("ة", "ه")
    s = s.replace("ؤ", "و").replace("ئ", "ي")
    s = re.sub(r"\s+", " ", s)
    return s.strip()


def clean(train, held, taught, third=None):
    """Dedupe, then drop every held-out row that is not really held out."""
    taught = set(fold(t) for t in taught)

    def dedupe(bucket):
        seen, out = set(), []
        for kind, intent, sentence, source in bucket:
            key = (kind, fold(sentence))
            if key in seen:
                continue
            seen.add(key)
            out.append((kind, intent, sentence, source))
        return out

    train = dedupe(train)
    held = dedupe(held)
    third = dedupe(third or [])
    seen = set(fold(s) for _, _, s, _ in train)
    kept, dropped = [], []
    for row in held:
        if fold(row[2]) in seen or fold(row[2]) in taught:
            dropped.append(row)
            continue
        kept.append(row)
    seen.update(fold(s) for _, _, s, _ in kept)
    kept3, dropped3 = [], []
    for row in third:
        if fold(row[2]) in seen or fold(row[2]) in taught:
            dropped3.append(row)
            continue
        kept3.append(row)
    return train, kept, dropped, kept3, dropped3


def write(path, bucket, header):
    """Write one file, sorted by kind, intent and sentence, with his corrections applied last.

    Corrected last on purpose: a correction changes the intent column of a row, not the row's place in the file.
    Sorting the corrected rows instead moves them into their new intent's block and shifts everything after them,
    which changes what a row number means - and row numbers have been quoted to him.
    """
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(header)
        for kind, intent, sentence, source in corrections(sorted(bucket, key=lambda r: (r[0], r[1], r[2]))):
            f.write(kind + "\t" + intent + "\t" + sentence + "\t" + source + "\n")


def seed2(n):
    """The held-out set of a second seed: same families and same vocabularies, different pairings and
    different damage, and never a sentence that training, the taught phrases or the first held-out set
    already has. Ahmed's decision, 15 December: the first held-out set is spent once its rows have been
    read, so the number from now on comes from a set nobody has looked at, and the old number stays as
    the "before"."""
    global ROT
    ROT = n
    train, held, third = build()
    taught = taught_phrases() | report_set_sentences()
    train, held, dropped, third, dropped3 = clean(train, held, taught, third)
    old = set()
    for f in rows("data/corpus/heldout.tsv"):
        if len(f) >= 3:
            old.add(fold(f[2]))
    # the ask and cannot families are fixed lists, so a second seed would drop all of them as already seen.
    # They are generated instead, mechanically, from the verbs and the placeholder words: every pairing is a
    # request with the thing left out, and it is a sentence nobody has measured before.
    ASK_VERBS = ["كلم", "افتح", "شغل", "اكتب", "سجل", "ابعت", "رن", "اتصل", "دور", "ابحث", "احسب",
                 "نبهني", "فكرني", "احجز", "روح", "وريني", "قول", "اعمل"]
    PLACE = ["حد", "حاجة", "حاجه", "برنامج", "التطبيق", "تطبيق", "معاد", "ميعاد", "وقت", "مكان",
             "شي", "حاجات", "واحد", "حاجة تانية"]
    def put(kind, intent, sentence, source):
        sentence = " ".join(sentence.split())
        if sentence:
            held.append((kind, intent, sentence, source))

    made = 0
    for v in ASK_VERBS:
        for ph in PLACE:
            if made >= 40:
                break
            put("ask", "ASK", v + " " + ph, "second seed: a verb and a placeholder, generated")
            made += 1
    # and a request the phone cannot carry out, generated the same way
    THINGS = ["التلفزيون", "الغسالة", "التكييف", "المكنسة", "الفرن", "التلاجة"]
    for t in THINGS:
        put("cannot", "CANNOT", "شغل " + t, "second seed: a thing this phone does not run")
        put("cannot", "CANNOT", "اقفل " + t, "second seed: a thing this phone does not run")
    for n in ["حد", "صاحبي", "الناس"]:
        put("cannot", "CANNOT", "ابعت فلوس ل" + n, "second seed: money is not this app's work")
    kept, reused = [], 0
    for row in held:
        if fold(row[2]) in old:
            reused += 1
            continue
        kept.append(row)
    by_kind = {}
    for kind, intent, sentence, source in kept:
        by_kind[kind] = by_kind.get(kind, 0) + 1
    print("second seed " + str(n) + ": " + str(len(kept)) + " rows, "
          + str(reused) + " dropped as already in the first held-out set, "
          + str(len(dropped)) + " dropped as a training sentence or a taught phrase")
    for kind in sorted(by_kind):
        print("  %-16s %5d" % (kind, by_kind[kind]))
    return kept


def main(argv):
    global OUT
    use_v2("--v1" not in argv)
    if "--out" in argv:
        # write somewhere else than data/corpus: the drift check regenerates into a temp directory and
        # compares, so it can prove the committed files are what the generator makes without touching them.
        OUT = argv[argv.index("--out") + 1]
    if "--seed2" in argv:
        n = int(argv[argv.index("--seed2") + 1])
        kept = seed2(n)
        header = ("# Generated by tools/corpus_gen.py, seed " + str(SEED + n) + " (second held-out seed). "
                  "Do not edit by hand: edit the generator.\n"
                  "# Columns: kind \t intent \t sentence \t how this row was made\n")
        write(os.path.join(OUT, "heldout_seed2.tsv"), kept, header)
        print("written: data/corpus/heldout_seed2.tsv")
        return 0
    train, held, third = build()
    taught = taught_phrases() | report_set_sentences()
    train, held, dropped, third, dropped3 = clean(train, held, taught, third)
    counts = {}
    for kind, _, _, _ in train + held + third:
        counts.setdefault(kind, [0, 0, 0])
    for kind, _, _, _ in train:
        counts[kind][0] += 1
    for kind, _, _, _ in held:
        counts[kind][1] += 1
    for kind, _, _, _ in third:
        counts[kind][2] += 1
    intents = {}
    for _, intent, _, _ in train:
        intents[intent] = intents.get(intent, 0) + 1

    print("corpus: " + str(len(train)) + " training rows, " + str(len(held)) + " held-out rows, "
          + str(len(third)) + " third-family rows")
    print("held-out rows dropped as not held out: " + str(len(dropped))
          + " (they were already a training sentence or a phrase the app was taught)")
    print("%-16s %8s %8s %8s  %s" % ("kind", "train", "held", "third", "what it is"))
    for key, label in KINDS:
        c = counts.get(key, [0, 0, 0])
        print("%-16s %8d %8d %8d  %s" % (key, c[0], c[1], c[2], label))
    print("intents in training: " + ", ".join(k + " " + str(v) for k, v in sorted(intents.items())))

    problems = []
    if len(held) < 600:
        problems.append("held-out has " + str(len(held)) + " rows, needs 600")
    for key, _ in KINDS:
        have = counts.get(key, [0, 0])[1]
        if have < 15:
            problems.append("kind " + key + " has " + str(have) + " held-out rows, needs 15 (short by "
                            + str(max(0, 15 - have)) + ")")
    if len(train) < 1500:
        problems.append("training corpus has fewer than 1200 rows")
    for intent in ["CALL", "SEND", "OPEN", "SEARCH", "TORCH", "VOLUME", "ALARM", "TIMER", "CALC",
                   "NOTE", "REMIND", "CALENDAR", "STATUS", "OTHER", "COMPOUND"]:
        # a fixed-phrase intent has few phrasings and that is a fact, not a gap: «شغل الكشاف» is not
        # one of fifty ways to say it. The floor is coverage of phrasings, not padding with nonsense.
        if intents.get(intent, 0) < 8:
            problems.append("intent " + intent + " has fewer than 8 training rows")
    if problems:
        # loud, on stderr, with the shortfall named: a run that writes nothing must say why in the console,
        # not leave it to be discovered by counting files afterwards. That trap already cost one round.
        sys.stderr.write("\nCORPUS REFUSED — nothing was written:\n")
        for p in problems:
            sys.stderr.write("  PROBLEM: " + p + "\n")
        sys.stderr.write("\n")
        return 1
    if "--check" in argv:
        print("check only: nothing written")
        return 0

    header = ("# Generated by tools/corpus_gen.py, seed " + str(SEED) + ". Do not edit by hand: edit the "
              "generator.\n# Columns: kind \\t intent \\t sentence \\t how this row was made\n")
    write(os.path.join(OUT, "train.tsv"), train, header)
    write(os.path.join(OUT, "heldout.tsv"), held, header)
    write(os.path.join(OUT, "heldout2.tsv"), third, header)
    manifest = {
        "generator": "tools/corpus_gen.py",
        "seed": SEED,
        "rows": {"train": len(train), "heldout": len(held), "heldout2": len(third)},
        "dropped_from_heldout": len(dropped),
        "kinds": [{"kind": k, "arabic": label, "train": counts.get(k, [0, 0])[0],
                   "heldout": counts.get(k, [0, 0, 0])[1], "heldout2": counts.get(k, [0, 0, 0])[2]}
                  for k, label in KINDS],
        "intents_train": dict(sorted(intents.items())),
        "sources": {
            "his_examples": "data/his-examples.tsv (his own misspellings, training only)",
            "apps": "data/apps-seed.tsv (65 apps) and assets/apps.tsv (their real spellings)",
            "sections": "assets/sections.tsv (15 places inside an app)",
            "taught": "src/ai/ingobia/voice/IntentModel.java (the phrases the app was already taught)",
        },
        "rules": [
            "train and held-out templates are two separately written families",
            "slot vocabularies (names, times, notes, queries, status bodies, questions) are disjoint",
            "an app's training spelling and its held-out spelling are different spellings of the same name",
            "a held-out row that matches a training row or a taught phrase is dropped, and counted",
            "the third family was written after the engine was measured, so a fix is judged on "
            "sentences that existed before the fix",
            "every row carries the kind of sentence it is, and the number is reported per kind",
            "no closed model's output is in this corpus: the rows are generated from our own grammar",
        ],
    }
    with open(os.path.join(OUT, "MANIFEST.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=2, sort_keys=True)
        f.write("\n")
    print("written: data/corpus/train.tsv, data/corpus/heldout.tsv, data/corpus/heldout2.tsv, "
          "data/corpus/MANIFEST.json")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
