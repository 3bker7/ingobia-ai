package ai.ingobia.voice;

import java.util.Calendar;

/**
 * The three questions about now: the time, the date and the day (owner's fifth list, 18 December).
 *
 * <p>The app could set an alarm for «٧ الصبح» and could not answer «الساعة كام». The question is read as a question and
 * answered from the phone's own clock - nothing is acted on, nothing is stored, and no word of it is a command.
 *
 * <p>Short and exact on purpose: the question needs a question word («كام»، «إيه») in the same sentence as the thing it
 * asks about. «نبهني الساعة ٧» has no question word and is an alarm, not a question; «الساعة كام» has one and is a
 * question, not an alarm.
 */
public final class ClockQ {

    public static final String TIME = "TIME";
    public static final String DATE = "DATE";
    public static final String DAY = "DAY";
    public static final String MONTH = "MONTH";
    public static final String LEFT = "LEFT";

    static final String[] MONTHS = {
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };

    /** Saturday first, the way the week is said here. */
    static final String[] DAYS = {
        "السبت", "الأحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة"
    };

    private ClockQ() { }

    /** "TIME", "DATE", "DAY", or "" when the sentence asks none of the three. */
    public static String which(String said) {
        String t = " " + NameSlot.norm(Normalize.of(said)) + " ";
        // «قولي الوقت» carries no question word and is still the question (Muse's fifth set, S07, 19 December)
        boolean asks = has(t, "كام") || has(t, "كم") || has(t, "ايه") || has(t, "إيه")
                || has(t, "قولي") || has(t, "قولى") || has(t, "قول") || has(t, "هات") || has(t, "اعرف")
                // «اعرفني الوقت لو سمحت» is the same question as «قولي الوقت»
                || has(t, "اعرفني") || has(t, "اعرفلى") || has(t, "اعرفلي");
        // «وقت» without the article is the same word: «وقت إيه؟» and «قول الوقت» both asked «مفهمتش» on the set written
        // by somebody else (23 December), while «قولي الوقت» was answered. «قول» is the same request as «قولي».
        boolean clock = has(t, "الساعه") || has(t, "الساعة") || has(t, "الوقت") || has(t, "ساعه") || has(t, "وقت");
        boolean day = has(t, "يوم");
        boolean date = has(t, "تاريخ") || has(t, "التاريخ");
        boolean today = has(t, "النهارده") || has(t, "النهاردة") || has(t, "اليوم") || has(t, "دلوقتي");
        // how much is left until tomorrow: «فاضل كام على بكرة» (Muse's fifth set, S05, 19 December)
        boolean left = has(t, "فاضل") || has(t, "باقي") || has(t, "باقى") || has(t, "فاضل");
        if (left && (has(t, "بكره") || has(t, "بكرة")) && asks) return LEFT;
        // the month is its own question: «إحنا في شهر إيه» (Muse's fifth set, S04, 19 December)
        if ((has(t, "شهر") || has(t, "الشهر")) && asks && !day) return MONTH;
        // the day of a date is the day question, and it comes first: «بكرة يوم إيه» has no clock in it
        if (day && (today || has(t, "بكره") || has(t, "بكرة") || has(t, "امبارح"))) return DAY;
        // «تاريخ النهاردة» carries no question word and is still the question: the word «تاريخ» with today asks it.
        // «تاريخ الميلاد» has no today in it and is not this question.
        if (date && (today || asks)) return DATE;
        if (clock && !day && asks) return TIME;
        if (today && !clock && asks) return DATE;
        return "";
    }

    /**
     * The answer for the whole sentence: the same clock answers, and when he asked for it in English the app says which
     * language it speaks instead of staying silent (Muse's fifth set, S07, 19 December: «قولي الوقت بالإنجليزي»).
     */
    public static String answerFor(String said, long now) {
        String part = dayPart(said);
        if (part.length() > 0) return part;
        String kind = which(said);
        if (kind.length() == 0) return "";
        String line = answer(kind, now);
        String t = " " + NameSlot.norm(Normalize.of(said)) + " ";
        boolean english = has(t, "انجليزي") || has(t, "الانجليزي") || has(t, "انجليزى") || has(t, "english")
                || has(t, "بالانجليزي") || has(t, "بالانجليزى") || has(t, "بالانكليزي");
        if (english && TIME.equals(kind)) return "بقول الوقت بالعربي بس — " + line;
        return line;
    }

    /**
     * «امتى الضهر»: when a part of the day begins, answered with the hour people mean by it.
     *
     * <p>Owner's seventh set, U45 (19 December): the app asked a question back. The parts of the day have hours people agree on,
     * and the answer is short.
     */
    public static String dayPart(String said) {
        String t = " " + NameSlot.norm(Normalize.of(said)) + " ";
        boolean when = has(t, "امتى") || has(t, "إمتى") || has(t, "امتي") || has(t, "امته");
        if (!when) return "";
        // the five that are also prayers say so: the hour is the one people mean, and the app has no prayer times
        // (owner's seventh set, U45, 20 December: «امتى الضهر» answered «الضهر الساعة ١٢» as if that were the prayer)
        String[][] parts = {{"الضهر", "١٢", "1"}, {"الظهر", "١٢", "1"}, {"العصر", "٣", "1"}, {"المغرب", "٦", "1"},
            {"الفجر", "٤", "1"}, {"الصبح", "٦", ""}, {"بالليل", "٧", ""}, {"العشا", "٨", "1"}};
        for (int i = 0; i < parts.length; i++) {
            if (!has(t, parts[i][0])) continue;
            String line = parts[i][0] + " الساعة " + parts[i][1];
            if (parts[i][2].length() > 0) line += PRAYER;
            return line;
        }
        return "";
    }

    /** Said after a part of the day that is also a prayer: the hour is the one people mean, and the rest is the truth. */
    public static final String PRAYER = " — دي الساعة اللي الناس بتقصدها، أنا مابعرفش مواقيت الصلاة";

    /** The answer, said in his words. `now` is the phone's clock in milliseconds. */
    public static String answer(String kind, long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        if (TIME.equals(kind)) return time(c);
        if (DATE.equals(kind)) return "النهاردة " + Calc.toArabicDigits("" + c.get(Calendar.DAY_OF_MONTH))
                + " " + MONTHS[c.get(Calendar.MONTH)] + " " + Calc.toArabicDigits("" + c.get(Calendar.YEAR));
        if (MONTH.equals(kind)) return "إحنا في " + MONTHS[c.get(Calendar.MONTH)];
        if (LEFT.equals(kind)) {
            // from now to midnight, the way he would say it out loud
            Calendar midnight = Calendar.getInstance();
            midnight.setTimeInMillis(now);
            midnight.set(Calendar.HOUR_OF_DAY, 24);
            midnight.set(Calendar.MINUTE, 0);
            midnight.set(Calendar.SECOND, 0);
            midnight.set(Calendar.MILLISECOND, 0);
            long ms = midnight.getTimeInMillis() - now;
            if (ms < 0) ms = 0;
            int hours = (int) (ms / 3600000L);
            int mins = (int) ((ms % 3600000L) / 60000L);
            String h = hours == 0 ? "" : Calc.toArabicDigits("" + hours) + (hours == 1 ? " ساعة" : " ساعات");
            String m = mins == 0 ? "" : Calc.toArabicDigits("" + mins) + " دقيقة";
            if (h.length() == 0) return "فاضل " + m + " على بكرة";
            if (m.length() == 0) return "فاضل " + h + " على بكرة";
            return "فاضل " + h + " و" + m + " على بكرة";
        }
        if (DAY.equals(kind)) {
            // the calendar's Sunday is 1; the table starts at Saturday
            int idx = c.get(Calendar.DAY_OF_WEEK) % 7;
            return "النهاردة " + DAYS[idx] + "، وبكرة " + DAYS[(idx + 1) % 7];
        }
        return "";
    }

    static String time(Calendar c) {
        int h = c.get(Calendar.HOUR_OF_DAY);
        int m = c.get(Calendar.MINUTE);
        String half = h < 12 ? "الصبح" : (h < 17 ? "بعد الضهر" : "بالليل");
        int twelve = h % 12;
        if (twelve == 0) twelve = 12;
        String mins = m == 0 ? "" : " و" + Calc.toArabicDigits("" + m) + " دقيقة";
        return "الساعة " + Calc.toArabicDigits("" + twelve) + mins + " " + half;
    }

    /** The word as a whole word, never inside another word. */
    static boolean has(String spaced, String word) {
        return (" " + spaced + " ").indexOf(" " + word + " ") >= 0;
    }
}
