import ai.ingobia.voice.ClockQ;

/**
 * The time, the date and the day (owner's fifth list, 18 December). The app could set an alarm for «٧ الصبح» and could
 * not answer «الساعة كام». Two fixed instants are used so the answers can be read: 19 December 2026, 23:53 in Cairo.
 */
public final class ClockQTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    // 2026-12-19 23:53 Africa/Cairo, and 2026-12-20 09:05 Africa/Cairo
    static final long LATE = 1797717180000L;
    static final long MORNING = 1797750300000L;

    public static void main(String[] a) throws Exception {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        // the three questions, in the words he uses
        ok("«الساعة كام» is the time", ClockQ.TIME.equals(ClockQ.which("الساعة كام")));
        ok("«الساعه كام» too", ClockQ.TIME.equals(ClockQ.which("الساعه كام")));
        ok("«الوقت كام» too", ClockQ.TIME.equals(ClockQ.which("الوقت كام")));
        ok("«كام الساعة» too", ClockQ.TIME.equals(ClockQ.which("كام الساعة")));
        ok("«النهاردة كام» is the date", ClockQ.DATE.equals(ClockQ.which("النهاردة كام")));
        ok("«تاريخ النهاردة» too", ClockQ.DATE.equals(ClockQ.which("تاريخ النهاردة")));
        ok("«بكرة يوم إيه» is the day", ClockQ.DAY.equals(ClockQ.which("بكرة يوم إيه")));
        ok("«يوم إيه بكرة» too", ClockQ.DAY.equals(ClockQ.which("يوم إيه بكرة")));
        // Muse's fifth set, S04 and S05 (19 December): the month, and how much is left until tomorrow
        ok("«إحنا في شهر إيه» is the month", ClockQ.MONTH.equals(ClockQ.which("إحنا في شهر إيه")));
        ok("«الشهر كام» too", ClockQ.MONTH.equals(ClockQ.which("الشهر كام")));
        ok("and the answer names it: " + ClockQ.answer(ClockQ.MONTH, LATE), ClockQ.answer(ClockQ.MONTH, LATE).contains("ديسمبر"));
        ok("«فاضل كام على بكرة» is how much is left", ClockQ.LEFT.equals(ClockQ.which("فاضل كام على بكرة")));
        ok("and it counts the minutes: " + ClockQ.answer(ClockQ.LEFT, LATE), ClockQ.answer(ClockQ.LEFT, LATE).contains("٧ دقيقة"));
        ok("«فاضل كام على الفطار» is not this question", ClockQ.which("فاضل كام على الفطار").length() == 0);
        // Muse's fifth set, S07 (19 December): the time asked for in English
        ok("«قولي الوقت بالإنجليزي» is the time", ClockQ.TIME.equals(ClockQ.which("قولي الوقت بالإنجليزي")));
        ok("and the app says which language it speaks: " + ClockQ.answerFor("قولي الوقت بالإنجليزي", LATE),
                ClockQ.answerFor("قولي الوقت بالإنجليزي", LATE).contains("بالعربي"));
        ok("«قولي الوقت» on its own is the time too", ClockQ.TIME.equals(ClockQ.which("قولي الوقت")));
        ok("and it is answered plainly", !ClockQ.answerFor("قولي الوقت", LATE).contains("بالعربي بس"));
        // and what is not a question about now
        ok("«نبهني الساعة ٧» is not a question", ClockQ.which("نبهني الساعة ٧").length() == 0);
        ok("«فكرني بكرة الصبح» is not a question", ClockQ.which("فكرني بكرة الصبح").length() == 0);
        ok("«افتح الساعة» is not a question", ClockQ.which("افتح الساعة").length() == 0);
        // the answers, read off two fixed instants
        String late = ClockQ.answer(ClockQ.TIME, LATE);
        ok("the time is said in his words: " + late, late.contains("١١") && late.contains("٥٣") && late.contains("بالليل"));
        String morning = ClockQ.answer(ClockQ.TIME, MORNING);
        ok("and the morning half: " + morning, morning.contains("٩") && morning.contains("٥") && morning.contains("الصبح"));
        String date = ClockQ.answer(ClockQ.DATE, LATE);
        ok("the date is the day, the month and the year: " + date, date.contains("١٩") && date.contains("ديسمبر") && date.contains("٢٠٢٦"));
        String day = ClockQ.answer(ClockQ.DAY, LATE);
        ok("the day names today and tomorrow: " + day, day.contains("السبت") && day.contains("الأحد"));
        // «قول الوقت» and «وقت إيه؟» are the same question as «الساعة كام» (the external set, 23 December): «الوقت»
        // with the article was in the list and the bare «وقت» was not, and «قولي» was there but «قول» was not.
        ok("«قول الوقت» is the time", ClockQ.TIME.equals(ClockQ.which("قول الوقت")));
        ok("«وقت إيه؟» is the time", ClockQ.TIME.equals(ClockQ.which("وقت إيه؟")));
        ok("and an alarm is still an alarm", !ClockQ.TIME.equals(ClockQ.which("نبهني الساعة ٧")));
        System.out.println("ClockQTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
