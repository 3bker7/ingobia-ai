import ai.ingobia.voice.Clock;

/**
 * A reminder at an hour with no part of the day is two different hours, exactly as an alarm is.
 *
 * <p>Blind set six, T04 (19 December): «فكرني ٧» set a reminder with nothing to remind him of and rang at an hour the
 * app had picked for him. The alarm family had learned to ask that question; the reminder family had not, though it
 * reads the same hour from the same words.
 */
public final class RemindAskTest {

    static final long NOW = 1797685200000L;   // Saturday 19 December 2026, 15:00 Cairo
    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // a day part misspelt by one letter is still the day part: «١١ العظهر» was read as an hour with no part of
        // the day and answered «الساعة ١١ الصبح ولا بالليل؟» for a sentence that said noon (19 December)
        Clock.Alarm noon = Clock.alarm("عايز أصحى ١١ العظهر", NOW);
        ok(noon.at > 0, "«عايز أصحى ١١ العظهر» is set at an hour, not asked about: " + noon.say);
        // the same sentence with a word that is NOT a day part: it must not be read as one. Before the bare-hour
        // decision (2 January) that showed up as a question; now the hour is stated, so the half comes off the clock
        // and the word pins nothing. What the row still guards is the thing it was written for: a junk word must not
        // become a part of the day, so the line must not claim a half the word chose.
        Clock.Alarm junk = Clock.alarm("عايز أصحى ١١ الكمبيوتر", NOW);
        ok(junk.at > NOW && junk.say.contains("١١:٠٠"),
                "a word that is not a day part does not choose the half: " + junk.say);
        // A DEFAULT HOUR IS USED, NOT ASKED (main, 31 December): the day he named is set at the app's hour and the line
        // says both, so the day he spelt with a letter wrong is still the day, and the hour is said out loud.
        ok(Clock.alarm("حط منبه الأد الجاي", NOW).at > 0,
                "a misspelt day is set, not asked about: " + Clock.alarm("حط منبه الأد الجاي", NOW).say);
        ok(Clock.alarm("حط منبه الأد الجاي", NOW).say.indexOf("٨:٠٠ ص") > 0,
                "and the line says the hour it used: " + Clock.alarm("حط منبه الأد الجاي", NOW).say);
        // a day misspelt by one letter is still the day (decision 178): «السسبت الصبح» is Saturday morning at eight,
        // and the app asked which hour it was for a sentence that named its day
        ok(Clock.alarm("عايز أصحى السسبت الصبح", NOW).at > 0, "«السسبت الصبح» is a day, not a question");
        ok(Clock.alarm("عايز أصحى السبت الصبح", NOW).at == Clock.alarm("عايز أصحى السسبت الصبح", NOW).at,
                "and it sets the same moment as the day spelt right");
        // the same repair on the reminder side (decision 177): «ذكرني ٦ المرب» said sunset and was asked which half
        // of the day, because the repair lived only in the alarm
        ok(Clock.reminder("ذكرني ٦ المرب أدفع الفاتورة", NOW).ms > 0,
                "«ذكرني ٦ المرب» is a time, not a question: " + Clock.reminder("ذكرني ٦ المرب أدفع الفاتورة", NOW).say);

        // CHANGED BY DECISION, 2 January: the bare hour now follows the clock rule («نبهني ٧» and «٥ ونص» are the same
        // shape of statement, and main ruled they get one behaviour). This pair used to say "sets nothing, asks which
        // half of the day"; it now says the reminder is set at the next seven and the line names the day and the half.
        // On the code before the change these two lines failed, which is the proof they measure it.
        Clock.Timer t = Clock.reminder("فكرني ٧", NOW);
        ok(t.ms > 0 && t.firesAt > NOW, "«فكرني ٧» is set at the next seven, not asked about: " + t.say);
        ok(t.say.contains("٧:٠٠") && (t.say.contains("النهاردة") || t.say.contains("بكرة")),
                "«فكرني ٧» says the day and the half out loud: " + t.say);

        Clock.Timer night = Clock.reminder("فكرني ٧ بالليل", NOW);
        ok(night.ms > 0, "«فكرني ٧ بالليل» is set, not asked about");
        ok(night.firesAt > NOW && night.firesAt - NOW <= 5L * 3600 * 1000, "«فكرني ٧ بالليل» is seven tonight");

        Clock.Timer later = Clock.reminder("فكرني بعد ساعتين أروح للدكتور", NOW);
        ok(later.ms == 2L * 3600 * 1000, "«فكرني بعد ساعتين» is two hours, not a question: " + later.ms);
        ok(later.what.contains("دكتور"), "«فكرني بعد ساعتين أروح للدكتور» keeps what he said: " + later.what);

        // AMENDED 25 December, with a decision written down (kb/decisions.jsonl, decision-1061's successor): this line
        // used to say «names its day, so the hour is settled» - and that is not true. «بكرة ٧» is seven in the morning
        // or seven at night; the day says nothing about the half of it, and the alarm family asked the same question
        // for the same words all along. What a day word did was switch the question off, which is a guess written as a
        // test (RULES 28). Found by sweeping the three families against each other.
        Clock.Timer tomorrow = Clock.reminder("فكرني بكرة ٧", NOW);
        ok(tomorrow.ms == 0 && tomorrow.say.contains("الصبح ولا بالليل"),
                "«فكرني بكرة ٧» asks which half of the day, as the alarm does: " + tomorrow.say);

        // a day and a part of the day is a time, and the alarm family reads it that way: «نبهني السبت الصبح» is set
        // at eight with no question. The reminder asked about the same words whenever the day was named rather than
        // counted, which is one sentence with two rulers in one app (build decision, 21 December, decision-1061: it
        // sets at eight, and the 19 December example is amended, not its rule - a day alone still asks)
        Clock.Timer sat = Clock.reminder("فكرني السبت الصبح", NOW);
        ok(sat.ms > 0, "«فكرني السبت الصبح» is set, not asked about: " + sat.say);
        ok(sat.firesAt == Clock.alarm("نبهني السبت الصبح", NOW).at,
                "and it is the same moment the alarm sets for the same words: " + sat.firesAt
                        + " vs " + Clock.alarm("نبهني السبت الصبح", NOW).at);
        Clock.Timer nextSun = Clock.reminder("ذكرني الأحد الجاي الصبح", NOW);
        ok(nextSun.ms > 0, "«ذكرني الأحد الجاي الصبح» is set, not asked about: " + nextSun.say);
        ok(nextSun.firesAt == Clock.alarm("نبهني الأحد الجاي الصبح", NOW).at,
                "and it is the same moment the alarm sets for the same words");
        // main, 31 December: a day with no hour is SET at eight in the morning and the line says the hour and the
        // assumption - the question cost him a whole turn for an hour the app already knows, and one word changes it.
        Clock.Timer bareDay = Clock.reminder("ذكرني السبت", NOW);
        ok(bareDay.ms > 0, "«ذكرني السبت» is set, not asked: " + bareDay.say);
        ok(bareDay.say.contains("٨:٠٠ ص"), "and the line says the hour it used: " + bareDay.say);
        ok(bareDay.say.indexOf("قولي لو عايز وقت تاني") > 0, "and invites the correction: " + bareDay.say);
        Clock.Timer satNight = Clock.reminder("ذكرني السبت بالليل", NOW);
        ok(satNight.ms > 0, "«ذكرني السبت بالليل» is set, not asked about: " + satNight.say);

        // CHANGED BY THE SAME DECISION (2 January): the alarm and the reminder now give one answer for one shape of
        // statement, so this line says the alarm is set at the next seven too. Before the change it asserted at == 0.
        Clock.Alarm al = Clock.alarm("نبهني ٧", NOW);
        ok(al.at > NOW && al.say.contains("٧:٠٠"), "the alarm family sets the next seven as the reminder does: " + al.say);

        // «نص الليل» names its hour, midnight: the alarm asked «الليل يعني الساعة كام؟» and the reminder left «الليل»
        // in the thing he is to be reminded of, so it said it would remind him of the night (found 21 December)
        Clock.Alarm midnight = Clock.alarm("نبهني نص الليل", NOW);
        ok(midnight.at > 0, "«نبهني نص الليل» is midnight, not a question: " + midnight.say);
        Clock.Timer midRem = Clock.reminder("فكرني نص الليل", NOW);
        ok(midRem.ms > 0, "«فكرني نص الليل» is set at midnight: " + midRem.say);
        ok(midRem.what.length() == 0, "and the night is not left as the thing to remind him of: «" + midRem.what + "»");
        Clock.Alarm andForget = Clock.alarm("نبهني نص الليل ومتنساش", NOW);
        ok(andForget.at > 0, "«نبهني نص الليل ومتنساش» is an alarm, not a reminder: " + andForget.say);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
