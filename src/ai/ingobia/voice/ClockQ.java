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
        boolean asks = has(t, "كام") || has(t, "كم") || has(t, "ايه") || has(t, "إيه");
        boolean clock = has(t, "الساعه") || has(t, "الساعة") || has(t, "الوقت") || has(t, "ساعه");
        boolean day = has(t, "يوم");
        boolean date = has(t, "تاريخ") || has(t, "التاريخ");
        boolean today = has(t, "النهارده") || has(t, "النهاردة") || has(t, "اليوم") || has(t, "دلوقتي");
        // the day of a date is the day question, and it comes first: «بكرة يوم إيه» has no clock in it
        if (day && (today || has(t, "بكره") || has(t, "بكرة") || has(t, "امبارح"))) return DAY;
        // «تاريخ النهاردة» carries no question word and is still the question: the word «تاريخ» with today asks it.
        // «تاريخ الميلاد» has no today in it and is not this question.
        if (date && (today || asks)) return DATE;
        if (clock && !day && asks) return TIME;
        if (today && !clock && asks) return DATE;
        return "";
    }

    /** The answer, said in his words. `now` is the phone's clock in milliseconds. */
    public static String answer(String kind, long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        if (TIME.equals(kind)) return time(c);
        if (DATE.equals(kind)) return "النهاردة " + Calc.toArabicDigits("" + c.get(Calendar.DAY_OF_MONTH))
                + " " + MONTHS[c.get(Calendar.MONTH)] + " " + Calc.toArabicDigits("" + c.get(Calendar.YEAR));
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
