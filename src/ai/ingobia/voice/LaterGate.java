package ai.ingobia.voice;

/**
 * A request that acts now but carries a time to come does not run now, whichever door read it.
 *
 * <p>BUILD DECISION, 22 December (main's order): the rule was in the local path only, and the phone showed what
 * that costs. Rows 283-308 of the corpus are one family - «أنا عايز تشغل الفيسبوك بعد ما أرجع», «تقدر تشغل
 * الواتساب بكرة الصبح», «محتاج تشغل واتساب بزنس بكرة الصبح» - 19 rows that all opened the app on the spot. The
 * local grammar said UNKNOWN to the wish frame, the model proposed an open, and the open ran: the gate sat before
 * the model, and the model's command never passed it. One function answers both doors now, and it is called where
 * every command passes (`ListeningService.run`), not in one path.
 *
 * <p>A time inside the words of a message is part of the message: «ابعت لمحمود إني هعدي الساعة ٨» is sent now,
 * and reading it as a plan was the gate mistaking his message for a schedule (owner's blind set, 18 December).
 */
public final class LaterGate {

    private LaterGate() { }

    /** What he hears when the request acts now and he asked for it later. */
    public static final String LINE = "مش بعرف أعملها في وقت جاي — أعملها دلوقتي لو تحب";

    /**
     * True when the words of a message name a time: those words are the message, and the message goes now.
     */
    public static boolean inTheBody(Command c) {
        if (c == null || c.type != Command.WA_MESSAGE) return false;
        if (c.text == null || c.text.trim().length() == 0) return false;
        return NextTime.has(c.text) || timeWords(c.text);
    }

    /**
     * The whole decision, in one place: does this command have to wait because he named a time to come?
     *
     * @param c    the command about to run
     * @param said the sentence it came from, as he said it
     */
    public static boolean blocks(Command c, String said) {
        if (c == null) return false;
        if (!NextTime.actsNow(c)) return false;
        if (!NextTime.has(said)) return false;
        return !inTheBody(c);
    }

    /**
     * A time word inside a message. «بعد» is not one: it is «بعد إذنك» and «من بعد» as often as it is a time, and a
     * word that sometimes means a time is not a time (BUILD DECISION, 18 December).
     */
    public static boolean timeWords(String text) {
        String t = NameSlot.norm(Normalize.of(text == null ? "" : text));
        String[] marks = {"الساعه", "بكره", "النهارده", "الصبح", "بالليل", "الاسبوع", "الشهر", "السنه", "الجمعه"};
        for (int i = 0; i < marks.length; i++) if (t.contains(marks[i])) return true;
        return false;
    }
}
