package ai.ingobia.voice;

/**
 * The assistant answers, not only commands: the calculator and the notes need no confirmation because they
 * change nothing outside the app, and the four that create something (alarm, timer, reminder, calendar event)
 * produce the sentence he must confirm first, with the resolved time in it.
 */
public final class Assist {

    private Assist() { }

    public static final int NONE = 0;
    public static final int CALC = 1;
    public static final int NOTE = 2;
    public static final int NOTE_READ = 3;
    public static final int ALARM = 4;
    public static final int TIMER = 5;
    public static final int REMIND = 6;
    public static final int CALENDAR = 7;

    /** What to do, what to say now, and what he must confirm first when it creates something. */
    public static final class Reply {
        public final int kind;
        public final String say;        // the sentence he hears immediately
        public final String confirm;    // the sentence he must approve first, "" when none is needed
        public final long at;           // the resolved moment, 0 when not time-based
        Reply(int kind, String say, String confirm, long at) {
            this.kind = kind; this.say = say; this.confirm = confirm; this.at = at;
        }
        /**
         * Whether he must approve it first. The kind decides, not whether a sentence happens to be sitting in the
         * field: a calculation or a reading is an answer, and an answer is never a commitment. Only the four kinds
         * that create something on his phone ask him first (review of 16 December, item 4).
         */
        public boolean needsConfirm() {
            if (confirm.length() == 0) return false;
            return kind == ALARM || kind == TIMER || kind == REMIND || kind == CALENDAR || kind == NOTE;
        }
    }

    /** The answer for an intent, or null when this intent is not the assistant's to answer. */
    public static Reply decide(String intent, String said, long now) {
        if (intent == null || said == null) return null;
        // «فكرني في معاد» and «اكتب حاجة» and «احسب لي» are the shape of a request with the thing left out:
        // the assistant asks for it rather than writing a note called «حاجة» (measured on the held-out slice)
        if (Vague.of(said)) {
            // a sum the calculator can read is not a request with the thing left out: «كويس كام ٤ زايد ٤» is a sum
            // with a word in front, and asking «احسب إيه؟» throws away the sum he said (23 December)
            if ("CALC".equals(intent)) {
                String sum = Calc.answerAfterLead(said);
                if (!Calc.UNSURE.equals(sum)) return new Reply(CALC, sum, "", 0);
                return new Reply(CALC, "احسب إيه؟", "", 0);
            }
            if ("NOTE".equals(intent)) return new Reply(NOTE, "قوللي الملاحظة نفسها", "", 0);
            if ("REMIND".equals(intent) || "ALARM".equals(intent) || "TIMER".equals(intent)) {
                return new Reply(REMIND, "فكرك بإيه وامتى؟", "", 0);
            }
            if ("CALENDAR".equals(intent)) return new Reply(CALENDAR, "موعد إيه وامتى؟", "", 0);
        }
        if ("CALC".equals(intent)) {
            // a filler word in front carries nothing, and the sum behind it is still the sum: «خلاص كام ٤ زايد ٤»
            String a = Calc.answerAfterLead(said);
            return new Reply(CALC, a, "", 0);
        }
        if ("NOTE".equals(intent)) {
            // a reading request is not a note: «اقرا آخر ملاحظة» and «اقرا الفواتير» were written down as notes whose
            // text was the sentence he said (swept 20 December, every note verb against every thing). The reading
            // path runs before this one in the app, so the sentence is left to it instead of being saved.
            if (ReadOut.what(said).length() > 0) {
                // «امسح آخر ملاحظة» was answered by reading the note out (swept 20 December): deleting is not
                // something this app does, and saying so is better than doing a different thing well
                String[] w = ReadOut.words(said);
                for (int i = 0; i < Cannot.REMOVE.length; i++) {
                    if (WordMatch.has(said, Normalize.of(Cannot.REMOVE[i]))) {
                        return new Reply(NOTE_READ, "مش بعرف أمسح ملاحظة — الملاحظات بتتزود وبتتقرا بس", "", 0);
                    }
                }
                return null;
            }
            if (ReadOut.readLead(said)) return null;
            // A VOICE REQUEST IS NOT A NOTE (main, 31 December): «سجل الصوت» was written down as a note called
            // «الصوت». The app does not record sound at all, so the request is refused with the thing named, before
            // anything is written - the same shape the send path already uses for a voice message.
            if (asksToRecordSound(said)) {
                return new Reply(NOTE_READ, "مش بعرف أسجل صوت — التطبيق بيكتب كلام بس", "", 0);
            }
            String body = Clock.text(said);
            if (body.length() == 0) body = stripVerb(said);
            if (body.length() == 0) return new Reply(NOTE, "قوللي الملاحظة نفسها", "", 0);
            // NO EMPTY NOTE (main, 31 December): a note he did not ask for, or one with nothing in it, looks to him
            // like the data was lost. A note verb with a single word behind it that is not a target («للمحاسبة»،
            // «للجزار» are targets and stay notes) is a request with the content missing: «سجل الفاتورة» asks what
            // about the invoice, and «سجل بسرعة» asks what to record at all.
            String[] bw = body.trim().split("\\s+");
            if (bw.length == 1 && bw[0].length() > 0 && !bw[0].startsWith("ل")) {
                for (int i = 0; i < FILLER.length; i++) {
                    if (bw[0].equals(FILLER[i])) return new Reply(NOTE, "أسجل إيه؟", "", 0);
                }
                return new Reply(NOTE, "أسجل إيه عن " + bw[0] + "؟", "", 0);
            }
            return new Reply(NOTE, "كتبت ملاحظة: " + body, "", 0);
        }
        if ("ALARM".equals(intent)) {
            Clock.Alarm a = Clock.alarm(said, now);
            if (a.at == 0) return new Reply(ALARM, a.say, "", 0);
            return new Reply(ALARM, "", a.say + " — أظبطه؟", a.at);
        }
        if ("TIMER".equals(intent)) {
            Clock.Timer t = Clock.timer(said, now);
            if (t.ms <= 0) return new Reply(TIMER, t.say, "", 0);
            return new Reply(TIMER, "", t.say + " — أظبطه؟", t.firesAt);
        }
        if ("REMIND".equals(intent)) {
            Clock.Timer t = Clock.reminder(said, now);
            if (t.ms <= 0) return new Reply(REMIND, t.say, "", 0);
            return new Reply(REMIND, "", t.say + " — أفكرك؟", t.firesAt);
        }
        if ("CALENDAR".equals(intent)) {
            // A REPEATING APPOINTMENT BECOMES A REPEATING REMINDER, AND THE LINE SAYS WHAT HAPPENED (main, 25 December,
            // decision (ب) and «السطر لازم يقول اللي حصل بالحرف»). The calendar has no repeat at all - CalendarWrite
            // writes one event - so «حطلي موعد كل يوم ٧ الصبح» wrote a single appointment and never mentioned the «كل
            // يوم» it had just heard, while the reminder said it back. Writing an RRULE into his phone's calendar is
            // the other way, and it is untested on a phone: that is a DEVICE-CHECKS item, not a fix. The reminder does
            // repeat and is measured, so the sentence becomes one - and it never happens in silence.
            // a length is not a repeat: «حطلي موعد بعد يومين» carries «يومين», which the repeat reader takes for a
            // two-day rule, and reading it as one turned a row that must ask the hour into an appointment (the
            // held-out set caught it the same hour: 3 wrong).
            String repeatRule = Clock.duration(said) > 0 ? "" : Every.parse(NameSlot.norm(said));
            if (repeatRule.length() > 0) {
                When.Out wr = When.resolve(said, now);
                if (!wr.ok()) return new Reply(CALENDAR, wr.why, "", 0);
                return new Reply(REMIND, "", "موعد متكرر مش هقدر أكتبه في التقويم. هفكرك "
                        + Every.spoken(repeatRule, NameSlot.norm(said)) + " " + When.readBack(wr.at, "")
                        + " — تمام؟", wr.at);
            }
            // a day to come with no hour asks the hour as an offer, the same shape the alarm and the reminder use
            // (main, 23 December): «حطلي موعد بعد يومين» wrote an appointment two days out at a time nobody said
            String offC = Clock.dayOffsetWords(said);
            if (offC.length() > 0) return new Reply(CALENDAR, "أحطه " + offC + " الساعة ٨ الصبح؟", "", 0);
            // an hour with no half of the day is the same question in the appointment as in the alarm and the reminder
            // (found 25 December, the verb sweep: «حطلي موعد الساعة ١٠» went into the calendar as ten in the morning while
            // «حط منبه الساعة ١٠» asked). BUILD DECISION, 25 December: one rule for the three families, asked from
            // Clock.hourWithoutPart so it cannot drift family by family again.
            // AND SINCE 2 JANUARY THE RULE ITSELF MOVED (main's decision on «نبهني ٧» and «٥ ونص»): a stated clock time
            // is its next coming round, and the line says the day and the half out loud. The alarm and the reminder
            // took that decision the same night; the appointment kept asking «الساعة ٥ الصبح ولا بالليل؟» for the same
            // words, which is the drift this comment was written to prevent. The clock rule is asked once, from Clock,
            // and the appointment takes its answer when it has one.
            if (Clock.hourWithoutPart(said)) {
                Clock.Alarm clock = Clock.alarm(said, now);
                if (clock.at > 0) return new Reply(CALENDAR, "", "موعد " + When.readBack(clock.at, said) + " — أضيفه في التقويم؟", clock.at);
                return new Reply(CALENDAR, Clock.hourQuestion(said), "", 0);
            }
            When.Out w = When.resolve(said, now);
            // the day said and the hour not: «أحطه الأحد الساعة ٨ الصبح؟», the same short shape as the alarm and the
            // reminder (owner, 19 December: one rule for all three)
            if (!w.ok() && When.clockHour(NameSlot.norm(said)) < 0 && When.namesDay(said)) {
                return new Reply(CALENDAR, "أحطه " + w.why, "", 0);
            }
            if (!w.ok()) return new Reply(CALENDAR, w.why, "", 0);
            return new Reply(CALENDAR, "", "موعد " + w.said + " — أضيفه في التقويم؟", w.at);
        }
        return null;
    }

    /** «اكتب ملاحظة اشتري فاكهة» → «اشتري فاكهة»: the words after the verb. */
    /** The words for sound, so a request to record it is answered instead of written down as a note. */
    static final String[] SOUND = {"صوت", "صوتية", "صوتيه", "فويس", "voice", "تسجيل", "ميكروفون"};

    /** The verbs that ask for a recording, in the forms he uses. */
    static final String[] RECORD_VERBS = {"سجل", "سجّل", "سجلي", "سجلى", "سجلوا", "سجلولي"};

    /** A word behind the verb that carries no content: «سجل بسرعة» has nothing to write down. */
    static final String[] FILLER = {"بسرعة", "بسرعه", "حالا", "حالاً", "دلوقتي", "دلوقتى", "كده", "كدا",
            "شوية", "شويه", "ببطء"};

    /** Whether the sentence asks for a recording: a record verb and a word for sound. Word identity, not a substring. */
    static boolean asksToRecordSound(String said) {
        String[] t = NameSlot.norm(said).trim().split("\\s+");
        boolean verb = false;
        boolean sound = false;
        for (int i = 0; i < t.length; i++) {
            // «الصوت» and «صوت» are the same word here: the definite article is on it in «سجل الصوت» and off it in
            // «سجل صوت لبابا», and the request is the same request
            String w = t[i];
            String b = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
            for (int k = 0; k < RECORD_VERBS.length; k++) {
                if (w.equals(NameSlot.norm(RECORD_VERBS[k]))) verb = true;
            }
            for (int k = 0; k < SOUND.length; k++) {
                String s = NameSlot.norm(SOUND[k]);
                String bs = s.startsWith("ال") && s.length() > 3 ? s.substring(2) : s;
                if (w.equals(s) || b.equals(bs)) sound = true;
            }
        }
        return verb && sound;
    }

    static String stripVerb(String said) {
        String s = said.trim();
        // the noun is stripped in both spellings, and a sentence that is only a verb and a noun («اكتب ملحظه»)
        // leaves no body at all so the app asks «أكتب إيه؟» instead of saving the noun as the note
        // (swept 20 December: «اكتب ملحظه» saved «ملحظه» while «اكتب ملاحظة» asked)
        // the longest first: the verb with the object's pronoun stuck on it has to be taken off before the bare verb,
        // or «سجلهها عندك» loses only «سجل» and keeps «هها عندك» as the note (eighth seed, 21 December)
        String[] verbs = {"سجلهها", "اكتبهها", "احفظهها", "سجلها", "سجلهم", "اكتبها", "اكتبهم", "احفظها", "سجله",
                "اكتبه",
                "اكتب ملاحظة", "سجل ملاحظة", "اكتب عندك ملاحظة", "دوّن عندك", "دون عندك", "دوّن ملاحظة",
                "اكتبلي ملاحظة", "سجللي ملاحظة", "احفظ ملاحظة", "دوّن", "دون", "اكتب عندك", "سجل عندك",
                "اكتبلي", "سجللي", "احفظ", "اكتب", "سجل", "ملاحظة", "ملحظه", "الملاحظة", "الملاحظه"};
        for (int i = 0; i < verbs.length; i++) {
            if (s.startsWith(verbs[i])) {
                String rest = s.substring(verbs[i].length()).trim();
                if (rest.startsWith("عن ")) rest = rest.substring(3).trim();
                // the note noun on its own is not a note: «اكتب ملاحظة» asks what to write
                String[] nouns = {"ملاحظة", "ملحظه", "الملاحظة", "الملاحظه", "ملاحظه", "جديدة", "جديده",
                        "في الملاحظات", "في الملاحظه", "في النوتة",
                        // what is left after the verb with nothing of his own in it is not a note either
                        "عندك", "عندي", "عندنا", "ده", "دي", "كده", "كدا", "عندك ده", "عندك دي"};
                for (int k = 0; k < nouns.length; k++) if (rest.equals(nouns[k])) return "";
                return rest;
            }
        }
        return s;
    }
}
