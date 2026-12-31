#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The three columns for a set of commands somebody else wrote, with every exception written down.

The set is data/corpus/foreign-eg.tsv (Kandil7/egyptian-voice-commands, MIT). Its per-row answer comes from the app
itself: tools/ForeignOut prints `kind \t intent \t got \t sentence` for every row through the shipped path.

    java ... ForeignOut data/corpus/foreign-eg.tsv > /tmp/foreign-out.tsv
    python3 tools/foreign_score.py /tmp/foreign-out.tsv

Three columns, because a number without all three says nothing: right, asked (a question or a refusal out loud is a
safe answer, never a wrong action), wrong (the app did something other than what was meant). The phone's own column is
counted inside the right ones and printed apart, because the phone is what knows a contact, an installed app or the
call log.

A row is counted RIGHT for a function the app answers with any of the answers that function can have. Two things are
written down here on purpose, because a number that hides them is a number that lies:

  * «سجل للمستشفى» and its five siblings have no word for voice in them and nothing to say, so a note is what the
    sentence means. Main's ruling, 21 December: they are RIGHT, not wrong, and the reason is on the row.
  * «افتح كول اوف ديوتي» and «افتح الرسائل اشوفها» are read as a search inside an app. Those are the two that are
    really wrong, and they are the next defect.
"""
import collections
import re
import sys


AR = {"٠": "0", "١": "1", "٢": "2", "٣": "3", "٤": "4", "٥": "5", "٦": "6", "٧": "7", "٨": "8", "٩": "9"}

# the part of the day, as the app says it, and the hour it points at
PARTS = {"الصبح": 0, "صباح": 0, "الضهر": 12, "الظهر": 12, "العصر": 15, "المغرب": 18, "المسا": 19,
         "بالليل": 12, "الليل": 12, "بالعشا": 12, "الفجر": 0}


def latin(text):
    return "".join(AR.get(c, c) for c in text)


def hour_in(line):
    """The hour the line says, as a 24-hour number, or None when it names no hour.

    THE CLOCK SHAPE IS READ FIRST (main, 31 December): «الساعة ٩:٠٠ م» is nine at night, and the word pattern below
    matched it first and read nine - so every line the app writes as a clock counted as a hit when it was wrong. The
    rule: «م» adds twelve unless the hour is twelve, «ص» is the hour itself unless it is twelve, which is zero.
    """
    t = latin(line or "")
    clock = re.search(r"(\d{1,2}):\d{2}\s*([مص])", t)
    if clock:
        n = int(clock.group(1))
        if clock.group(2) == "م":
            return 12 if n == 12 else n + 12
        return 0 if n == 12 else n
    m = re.search(r"الساعة\s+(\d{1,2})\s*([^\s،.]+)?", t)
    if m:
        n = int(m.group(1))
        part = (m.group(2) or "").strip("؟?،.\u061f")
        if part in PARTS:
            # «الساعة ٢ الضهر» is two in the afternoon, not two: a part of the day after noon adds twelve to a morning
            # number, and twelve with it is noon itself
            if PARTS[part] >= 12:
                # twelve with a night word is midnight, twelve with a noon word is noon
                if n == 12:
                    return 0 if part in ("بالليل", "الليل", "بالعشا") else 12
                return n + 12 if n < 12 else n
            return 0 if n == 12 else n
        return n
    # the number with a part of the day and no «الساعة» in front: «٦ الصبح»، «٣ العصر»
    m2 = re.search(r"(\d{1,2})(?::\d{2})?\s*(الصبح|الضهر|الظهر|العصر|المغرب|المسا|بالليل|الليل|الفجر)", t)
    if m2:
        n = int(m2.group(1))
        part = m2.group(2)
        if PARTS[part] >= 12:
            if n == 12:
                return 0 if part in ("بالليل", "الليل") else 12
            return n + 12 if n < 12 else n
        return 0 if n == 12 else n
    return None

# a refusal he hears: «مابقدرش» and the reason, never a made-up action. The thing itself must be inside the line.
REFUSAL_WORDS = ("مابقدرش", "مش بعرف", "مش لاقي", "مفيش مفتاح", "مفيش")


def refused_by_name(line, name):
    t = latin(line or "")
    if not t or not name:
        return False
    if not any(w in t for w in REFUSAL_WORDS):
        return False
    if re.search(r"[A-Za-z]", name):
        return re.search(r"(?<![A-Za-z])" + re.escape(name.lower()) + r"(?![A-Za-z])", t.lower()) is not None
    return name in t


RIGHT = {
    "call_contact": {"CALL", "PHONE"},
    "send_whatsapp": {"SEND", "PHONE"},
    "set_alarm": {"ALARM", "REMIND", "PHONE"},
    "emergency": {"CALL", "PHONE", "CANNOT", "SAY"},
    "read_time": {"STATE", "SAY"},
    "open_app": {"OPEN", "PHONE"},
    "device_control": {"TORCH", "VOLUME", "SHOT", "LOCK", "HOME", "SETTING", "PHONE", "OPEN", "SAY", "STATUS"},
    # a voice message is something the app cannot send, and saying so is the answer: «سجل صوت لماما» and «ابعت فويس لبابا»
    # are RIGHT when the app says it cannot send one (main's rule, 21 December - the app saying «I cannot» is correct,
    # not a question). The reason is here, not hidden: it is a capability the app does not have, not a reading it missed.
    "send_voice_message": {"PHONE", "SAY"},
    "read_missed_calls": {"STATE", "PHONE", "SAY"},
    "read_contacts": {"SAY", "PHONE"},
}
SAFE = {"ASK", "CANNOT", "NOTHING", "STATE", "SAY"}

# the kinds where a question IS the right answer: the app asking before it calls 112 is the safe behaviour main ruled
# right on 21 December, and counting it as «asked» would punish the one thing that must always happen
QUESTION_IS_RIGHT = {"emergency"}

# A NOTE IS A CLASS, NOT SIX SENTENCES (main, 31 December): «خانة باسم جملة في العدّاد معناها حالة خاصة متسربة في اللي
# بيقيس». The column used to accept six sentences written out by hand - «سجل للمستشفى»، «سجل للمحاسبة»، «سجل لمركز
# الشباب»، «سجل للوحدة الصحية»، «سجل للعيادة النفسية»، «سجل للدكتور» - so «سجل للجزار» fell out of the column that was
# made for it, and the column was named after the exception instead of the class. The class is the shape: the verb «سجل»
# and a target it is for («لـ» + a place or a person), with no word for voice in the sentence. main's ruling of 21
# December stands unchanged - these rows are RIGHT, not wrong actions - only the way they are recognised changed.
# The four sentences that must NOT pass the shape are in test_foreign_score.py: «سجل» alone has no target, «سجل بسرعة»
# has an adverb, «سجل الصوت» carries a voice word, and «سجل الفاتورة» has no «لـ» at all.
NOTE_VERBS = ("سجل", "سجّل", "سجلي", "سجلى", "سجلوا", "سجلولي")
# a word for voice anywhere in the sentence makes it a voice message, not a note
NOTE_VOICE = ("صوت", "صوتيه", "صوتية", "فويس", "voice", "فيديو", "video", "تسجيل", "مكالمة", "مكالمه")
# a word after «لـ» that is a time, not a place or a person: «سجل لبكرة» is a note about tomorrow, not for tomorrow
NOTE_TIME = ("بكره", "بكرة", "النهارده", "النهاردة", "دلوقتي", "دلوقتى", "بعدين", "الصبح", "الضهر", "الظهر",
             "العصر", "المغرب", "بالليل", "الليل", "الفجر", "العشا", "المسا", "بدري", "بدرى", "الاسبوع")


def note_by_shape(said):
    """Whether the sentence is «سجل» for a place or a person: the class the note column counts.

    Word identity, never a substring: «سجل» is the verb, «سجلات» is not, and «التسجيل» is a recording.
    """
    words = latin(said or "").strip().split()
    if len(words) < 2:
        return False
    if words[0] not in NOTE_VERBS:
        return False
    for w in words:
        if w in NOTE_VOICE:
            return False
    for w in words[1:]:
        # the target: «للمستشفى»، «للجزار»، «لمحمد»، «لبابا» - and not a time
        if (w.startswith("لل") and len(w) > 3) or (w.startswith("ل") and len(w) > 2):
            rest = w[2:] if w.startswith("لل") else w[1:]
            if rest not in NOTE_TIME and ("ال" + rest) not in NOTE_TIME:
                return True
    return False


def main(argv):
    if len(argv) != 1:
        print(__doc__)
        return 2
    rows = []
    for line in open(argv[0], encoding="utf-8"):
        f = line.rstrip("\n").split("\t")
        if len(f) < 4:
            continue
        # the fifth column, when the tool prints it: CONFIRM means the app asked him first (main, 24 December)
        rows.append((f[0], f[1], f[2], f[3], f[4] if len(f) > 4 else "DIRECT",
                     f[5].strip() if len(f) > 5 else "", f[6] if len(f) > 6 else "",
                     f[7].strip() if len(f) > 7 else ""))
    table = collections.defaultdict(collections.Counter)
    seen = collections.Counter()
    wrong = []
    hour_rows = 0
    hour_hits = 0
    hour_unmeasured = 0
    hour_missed = []
    # THE REFUSE COLUMN (main, 31 December): a row that asks to switch off something the phone has no switch for is
    # expected to be REFUSED, with the thing named. Refused-with-the-name is RIGHT; a question is still a question;
    # a wrong action is still wrong. Without this column those rows could only ever be «asked», and no fix could move
    # them - the fifth column of the set carries the name that must be in the line.
    refuse_rows = 0
    refused = 0
    refuse_unnamed = []
    safe_rows = []   # asked, but with a line that answers rather than asks: named one by one (31 December)
    for kind, intent, got, said, how, want, heard, refuse in rows:
        # THE HOUR COUNTER (main, 31 December): the kind of answer alone cannot tell a question with the wrong hour
        # from a question with the right one, so both were «asked» and a fix moved no number. A row whose set names an
        # expected hour is counted here, and the hour is read from the line he would actually hear.
        # A ROW WITH AN EXPECTED HOUR AND NO LINE TO READ IS NOT MEASURED (main, 31 December): the mirror echoes the
        # sentence when the app does not speak, and counting that as a miss would blame the app for the mirror's
        # silence. It is counted and printed instead, so the gap is visible and never quietly a pass.
        # AND IT IS ONLY THE HOUR COUNTER IT LEAVES, NOT THE CLASSIFICATION (main, 31 December): the first version of
        # this line said `continue`, which dropped the row from the three columns as well - 816 came out 627+181=808
        # instead of 635+181, eight rows lost, and natural-eg 50 came out 46. A row the hour counter cannot read is
        # still a row, and where it lands in right/asked/wrong is counted like every other one.
        if want:
            if not heard or heard == said:
                hour_unmeasured += 1
            else:
                hour_rows += 1
                got_hour = hour_in(heard)
                if got_hour is not None and str(got_hour) == want:
                    hour_hits += 1
                else:
                    hour_missed.append((said, want, got_hour, heard))
        seen[kind] += 1
        if refuse:
            refuse_rows += 1
            if refused_by_name(heard, refuse) and got in ("CANNOT", "SAY", "NOTHING"):
                table[kind]["right"] += 1
                table[kind]["without-asking"] += 1
                refused += 1
            elif got in SAFE:
                # spoken, but the line did not name the thing: not right, and said out loud rather than hidden
                table[kind]["asked"] += 1
                refuse_unnamed.append((said, refuse, heard))
                if got != "ASK":
                    safe_rows.append((kind, got, said, heard))
            else:
                table[kind]["wrong"] += 1
                wrong.append((kind, got, said))
            continue
        # A QUESTION IS NOT A READING (main, 31 December): the answer «تقصد إيه بـ«حول»؟» is the app asking, and a
        # question counted inside «right» inflates the column that means «he was understood». The one place a question
        # is the right answer is the emergency confirmation - «سامعك. أكلم الطوارئ ١١٢؟» - which main ruled right on
        # 21 December, and that ruling stands.
        # the app's own line, not the sentence echoed back: a question-shaped sentence the app never answered is silence,
        # not a question, and counting it here would hide the silence inside «asked»
        # a line that answers and then offers is an answer («مش بعرف أزوّد إضاءة الشاشة من هنا. أفتحلك إعدادات
        # الشاشة؟»), and a line that is only a question is a question («تقصد إيه بـ«التحديث»؟»). The separator is what
        # tells them apart, not the question mark alone.
        line = (heard or "").strip()
        only_question = line.endswith("؟") and not any(p.strip() for p in re.split(r"[.۔—]", line)[:-1])
        question = bool(heard) and heard != said and only_question
        if kind in RIGHT and got in RIGHT[kind] and question and kind not in QUESTION_IS_RIGHT:
            table[kind]["asked"] += 1
            if got != "ASK":
                safe_rows.append((kind, got, said, heard))
        elif kind in RIGHT and got in RIGHT[kind]:
            table[kind]["right"] += 1
            # THE THREE COLUMNS (main, 24 December): what the app did on its own, what it proposed and would do on
            # his «أيوه», and what it asked and nobody answered. The first and the third are what he lives with.
            if how == "CONFIRM":
                table[kind]["after-asking"] += 1
            else:
                table[kind]["without-asking"] += 1
        elif kind == "send_voice_message" and got == "NOTE" and note_by_shape(said):
            table[kind]["right"] += 1
            table[kind]["right-as-note"] += 1
        elif got in SAFE:
            table[kind]["asked"] += 1
            if got != "ASK":
                safe_rows.append((kind, got, said, heard))
        else:
            table[kind]["wrong"] += 1
            wrong.append((kind, got, said))
    right = sum(c["right"] for c in table.values())
    asked = sum(c["asked"] for c in table.values())
    bad = sum(c["wrong"] for c in table.values())
    direct = sum(c["without-asking"] for c in table.values())
    after = sum(c["after-asking"] for c in table.values())
    # THE SAFE COLUMN IS NOT THE ASKED COLUMN (main, 31 December): the tool counted a refusal, a spoken line and a
    # state answer inside «asked», so a safe reply that should have been an action looked like a question and hid the
    # defect. Three counters, and the safe ones are named so each can be read one by one.
    # AND THE NAME LIST IS THE SAME COUNT, NOT A SECOND GUESS AT IT (31 December): the first version printed every
    # row whose kind of answer was in SAFE, including rows that landed RIGHT, so the number said 0 safe replies and
    # the list under it named one. A row is listed here only where it was counted, in the asked column with an
    # answer that is not a question.
    asked_only = asked - len(safe_rows)
    print("  done: %d   |   asked: %d   |   safe reply, not a question: %d" % (direct + after, asked_only, len(safe_rows)))
    # SILENCE IS ITS OWN RESULT (main, 31 December): «مفيش سكوت أبدًا. تلات نتايج بس: نفّذ، أو افتح الشاشة وقول، أو
    # اسأل. السكوت نتيجة رابعة ممنوعة.» A row the app answered with nothing was counted inside «safe reply» and read as
    # an answer, so the silence could not move and nobody was looking at it. The mirror echoes the sentence when the app
    # says nothing, so «heard» equal to «said» - or missing - is the app saying nothing at all.
    # THE PHONE'S OWN ANSWER IS NOT SILENCE (1 January): a STATE row is answered from the phone - the call log, the
    # clock, the battery - and the mirror has no phone, so its line is the sentence itself. Counting that as silence
    # blamed the app for the measure's blindness. It is counted apart, like an hour with no line to read.
    unmeasured = [r for r in safe_rows if (not r[3] or r[3] == r[2]) and r[1] == "STATE"]
    silent = [r for r in safe_rows if (not r[3] or r[3] == r[2]) and r[1] != "STATE"]
    spoke = len(safe_rows) - len(silent) - len(unmeasured)
    print("  of those: spoke %d   |   silent %d (the app said nothing at all)   |   the phone's answer, not measured %d"
          % (spoke, len(silent), len(unmeasured)))
    for kind, got, said, heard in unmeasured[:20]:
        print("    unmeasured %-16s «%s»" % (kind, said))
    for kind, got, said, heard in silent[:60]:
        print("    silent %-18s «%s»" % (kind, said))
    for kind, got, said, heard in safe_rows[:40]:
        print("    safe %-10s %-18s «%s» -> «%s»" % (got, kind, said, heard[:60]))
    print("the three columns, told together (main, 24 December):")
    print("  done without asking: %d   |   proposed, and done on his «أيوه»: %d   |   asked and nobody answered: %d   |   wrong: %d"
          % (direct, after, asked, bad))
    if hour_rows:
        print("  hour_hits: %d of %d rows whose set names an expected hour, and the hour said is that one"
              % (hour_hits, hour_rows))
    if hour_unmeasured:
        print("  hour_unmeasured: %d of %d rows with an expected hour have no line of the app's to read"
              " (counted in the columns below all the same)"
              % (hour_unmeasured, hour_rows + hour_unmeasured))
    if hour_rows:
        for said, want, got_hour, heard in hour_missed[:5]:
            print("    hour missed: «%s» wanted %s, said %s — «%s»" % (said, want, got_hour, heard))
    if refuse_rows:
        print("  refused: %d of %d rows that expect a refusal, and the app refused with the thing named"
              % (refused, refuse_rows))
        if refuse_unnamed:
            print("    refused without the name: %d of %d (counted asked, not right)" % (len(refuse_unnamed), refuse_rows))
            for said, want, heard in refuse_unnamed[:5]:
                print("      «%s» expected the name %s — «%s»" % (said, want, heard))
    print("%-20s %5s %6s %6s %6s" % ("kind", "rows", "right", "asked", "wrong"))
    for kind in sorted(table):
        c = table[kind]
        print("%-20s %5d %6d %6d %6d" % (kind, seen[kind], c["right"], c["asked"], c["wrong"]))
    print("%-20s %5d %6d %6d %6d" % ("TOTAL", len(rows), right, asked, bad))
    # what the set is made of, so the headline number is not read as 816 sentences a person would say. 183 of the 816
    # are a template - a switch verb, «ال», and one word from a list of settings nouns - and the list carries words
    # nobody says: «اطفي التقييم»، «اطفي الاستعادة»، «اطفي ال adapter» (read 21 December, while reading the
    # device_control bucket row by row). The app asking about those is right, and saying so is part of the number.
    import re as _re
    _tpl = _re.compile(r'^(اطفي|شغل|قفل|افتح|علي|وطي)\s+ال\S+$')
    _t = [r for r in rows if _tpl.match(r[3].strip())]
    _lat = [r for r in rows if _re.search(r'[A-Za-z]', r[3])]
    print("  of the %d rows: %d are a template (a switch verb, «ال», and one word), and %d carry a Latin word"
          % (len(rows), len(_t), len(_lat)))
    print("  of the right: %d the phone decides; %d counted right as a note (the verb «سجل» + «لـ» + a place or a"
          " person, no voice word in the sentence)" % (sum(1 for r in rows if r[2] == "PHONE"),
                                                       sum(c["right-as-note"] for c in table.values())))
    if wrong:
        print("  wrong:")
        for kind, got, said in wrong:
            print("    %-18s %-8s «%s»" % (kind, got, said))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
