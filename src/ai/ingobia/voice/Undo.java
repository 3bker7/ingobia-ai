package ai.ingobia.voice;

/**
 * «ارجع اللي عملته»: the last thing the app did, taken back (owner's fifth list, 19 December).
 *
 * <p>Only what can honestly be taken back is kept: a reminder the app set on his phone, which it can cancel. A message
 * that has left, a call that was placed and an app that was opened are not kept as undoable, because the app cannot put
 * them back - saying «شلت الرسالة» about a message that is already with someone would be a lie, and a lie is worse than
 * «مش قادر أرجّع ده».
 *
 * <p>Short on purpose: five minutes. «ارجع» a day later is not about the last thing that happened.
 */
public final class Undo {

    public static final long TTL_MS = 300000L;
    public static final String REMINDER = "REMINDER";

    private static String kind = "";
    private static long at;
    private static String what = "", reminderId = "";
    private static long when;

    private Undo() { }

    /** Records the thing that was just done, when it is a thing that can be taken back. */
    public static synchronized void remember(String k, long atMs, String said, long now) {
        kind = k == null ? "" : k;
        at = atMs;
        what = said == null ? "" : said;
        when = now;
        reminderId = "";
    }

    public static synchronized void rememberReminder(Reminders.Item item, long now) {
        remember(REMINDER, item.at, item.what, now);
        reminderId = item.id;
    }

    public static synchronized String reminderId(long now) { return has(now) ? reminderId : ""; }

    /** True when something can still be taken back: a known kind, inside the window. */
    public static synchronized boolean has(long now) {
        if (kind.length() == 0) return false;
        if (now - when > TTL_MS) { kind = ""; what = ""; return false; }
        return true;
    }

    public static synchronized String kind(long now) { return has(now) ? kind : ""; }

    public static synchronized long at(long now) { return has(now) ? at : 0L; }

    public static synchronized String what(long now) { return has(now) ? what : ""; }

    public static synchronized void clear() { kind = ""; what = ""; at = 0L; when = 0L; reminderId = ""; }

    /**
     * The words he uses for it. «تراجع» on its own is the whole request; the others need the object, so «ارجع البيت» is
     * not an undo and neither is «رجّع المنبه» (that is a different sentence with a name in it).
     */
    public static boolean asks(String said) {
        if (said == null) return false;
        String t = " " + NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", " ") + " ";
        t = t.replaceAll("\\s+", " ");
        if (t.trim().equals("تراجع")) return true;
        // «شيل» and «امسح» are the same request as «ارجع»: a blind set of thirty sentences written for the five new
        // features (19 December) found «شيل آخر حاجة عملتها» still asking
        boolean back = has(t, "ارجع") || has(t, "رجّع") || has(t, "ارجّع") || has(t, "رجع")
                || has(t, "شيل") || has(t, "امسح") || has(t, "امسحي");
        boolean thing = has(t, "اللي") && (has(t, "عملته") || has(t, "عملتها"))
                || has(t, "اخر") && has(t, "حاجه") || has(t, "آخر") && has(t, "حاجة");
        // «الغي آخر حاجة» is the same request with the verb of cancelling. It needs «آخر حاجة»: «الغي المنبه» names a
        // thing and is a different sentence, which the cancel rule already reads.
        boolean cancel = has(t, "الغي") || has(t, "الغى") || has(t, "الغيه");
        if (cancel && (has(t, "اخر") || has(t, "آخر")) && (has(t, "حاجه") || has(t, "حاجة"))) return true;
        return back && thing;
    }

    /**
     * True when the sentence names a day that has passed: «ارجع اللي عملته امبارح» is not «ارجع» (Muse's fifth set, S22,
     * 19 December). The app keeps five minutes, so a yesterday request would undo a thing from five minutes ago that has
     * nothing to do with what he asked - a wrong action he would never catch.
     */
    public static boolean pastDay(String said) {
        if (said == null) return false;
        String t = " " + NameSlot.norm(Normalize.of(said)) + " ";
        t = t.replaceAll("\\s+", " ");
        return has(t, "امبارح") || has(t, "أمس") || has(t, "امس") || has(t, "البارحه") || has(t, "البارحة")
                || has(t, "قبل") && has(t, "كده") || has(t, "اسبوع") || has(t, "شهر");
    }

    /** Said instead, so he hears why the recent thing is not what he asked about. */
    public static final String PAST = "مش بقدر أرجّع حاجة من يوم فات — التطبيق بيرجّع آخر حاجة عملها في آخر خمس دقايق بس";

    public static final String ONLY_REMINDER = "الرجوع للتذكير بس — المنبه والرسالة اللي اتبعتت مش بيرجعوا";
    public static final String ONE_ONLY = "الرجوع لحاجة واحدة بس — آخر حاجة عملتها";

    /**
     * The limits of the undo, said out loud (Muse's fifth set, S20 and S23, 19 December): the alarm and the sent message
     * cannot be taken back, and the undo is one thing, not a list. Asking instead of refusing hid both behind a question.
     */
    public static String limit(String said) {
        if (said == null) return "";
        String t = " " + NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", " ") + " ";
        t = t.replaceAll("\\s+", " ");
        boolean back = has(t, "ارجع") || has(t, "رجّع") || has(t, "رجع") || has(t, "شيل") || has(t, "امسح");
        if (!back) return "";
        // the sentence has to be shaped like an undo: «رجّع المنبه» is not this request at all
        boolean shape = has(t, "اخر") || has(t, "آخر") || has(t, "اللي")
                || has(t, "حاجتين") || has(t, "اتنين") || has(t, "التنين")
                || has(t, "تلاته") || has(t, "التلاته") || has(t, "تلات");
        if (!shape) return "";
        // more than one thing
        if (has(t, "حاجتين") || has(t, "اتنين") || has(t, "التنين") || has(t, "تلاته") || has(t, "التلاته")
                || has(t, "تلات") || has(t, "كل") && has(t, "حاجه")) return ONE_ONLY;
        // a thing that cannot be taken back
        if (has(t, "منبه") || has(t, "المنبه") || has(t, "مؤقت") || has(t, "المؤقت")
                || has(t, "رساله") || has(t, "الرساله") || has(t, "رسالة") || has(t, "الرسالة")
                || has(t, "مكالمه") || has(t, "مكالمة") || has(t, "المكالمه")) return ONLY_REMINDER;
        return "";
    }

    /** The answer after a reminder was taken back. */
    public static String line(long atMs, String whatSaid) {
        String when = When.readBack(atMs, "");
        String tail = whatSaid != null && whatSaid.trim().length() > 0 ? " («" + whatSaid.trim() + "»)" : "";
        return "شلت التذكير اللي كان " + when + tail;
    }

    /** Nothing to take back: said out loud, never silence. */
    public static final String NOTHING = "مفيش حاجة عملتها في آخر خمس دقايق أقدر أرجّعها";

    /** Something happened but it cannot be put back, and the app says which. */
    public static final String CANNOT = "آخر حاجة عملتها مش من النوع اللي أقدر أرجّعه — التطبيق بيرجّع التذكير اللي بيظبطه";

    static boolean has(String spaced, String word) {
        return (" " + spaced.trim() + " ").indexOf(" " + word + " ") >= 0;
    }
}
