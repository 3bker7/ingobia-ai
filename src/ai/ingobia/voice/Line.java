package ai.ingobia.voice;

/**
 * The one line he sees after a command: what the app heard, what it understood, and what it did.
 *
 * <p>main, 26 December: «شاشة تقول له بعد كل أمر: سمعت كذا / فهمت كذا / عملت كذا — بجملة واحدة قصيرة، وكل جزء فيها
 * يتصلّح بكلمة واحدة». The three parts existed in three places - the home screen showed «سمعت: …», the dictionary
 * showed «سمعت · فهمت» only when it repaired a name, and the confirmation card said «فهمت كده» - so a wrong reading
 * could be visible in one place and invisible in the next. One composer, and every part that did not happen is left
 * out rather than printed empty.
 *
 * <p>And one breath (main, same message): «ماتزيدش عن حد النفس — لو الجزء التالت طويل، اختصره. المستخدم الكبير مش
 * هيستنى عشر ثواني كلام بعد كل أمر». So the whole line has a cap, and the third part is the one that gives way: it is
 * the only part that can be a sentence of its own.
 */
public final class Line {

    /** What each part starts with, so he learns to read the same three words every time. */
    public static final String HEARD = "سمعت";
    public static final String UNDERSTOOD = "فهمت";
    public static final String DID = "عملت";

    /** The whole line, in characters: about one breath read aloud at his font size. */
    static final int MAX = 92;

    /** The third part on its own, when the first two are already on the line. */
    static final int MAX_DID = 46;

    private Line() { }

    /**
     * The line, in one string, from the parts that happened.
     *
     * <p>A part that is empty is not printed: an empty «فهمت» after a sentence the app did not have to repair would
     * be a slot with nothing in it, which is the defect the sentence guard already forbids.
     */
    public static String one(String heard, String understood, String did) {
        StringBuilder b = new StringBuilder();
        add(b, HEARD, quoted(heard));
        add(b, UNDERSTOOD, short1(understood));
        add(b, DID, short1(did));
        return b.toString();
    }

    /** The line with the third part cut to fit: used when the app's own sentence is long. */
    public static String one(String heard, String understood, String did, boolean didIsLong) {
        return one(heard, understood, didIsLong ? cut(did, MAX_DID) : did);
    }

    /**
     * What the screen shows: the three parts when they fit one breath, and the app's own sentence when they do not.
     *
     * <p>The third part can be the app's question («فيه تلاتة باسم هدير: هدى، منى، سعاد — مين؟»), and cutting a question
     * is worse than dropping the two labels in front of it: he still hears what was done, and the question stays whole.
     */
    public static String display(String heard, String understood, String did) {
        String full = one(heard, understood, did);
        if (fits(full)) return full;
        String d = short1(did);
        return d.length() > 0 ? d : full;
    }

    /** Whether the line fits one breath. The guard on the screen and the test both read this, not the length twice. */
    public static boolean fits(String line) {
        return line == null || line.length() <= MAX;
    }

    private static void add(StringBuilder b, String label, String part) {
        if (part == null) return;
        String p = part.trim();
        if (p.length() == 0) return;
        if (b.length() > 0) b.append(" · ");
        b.append(label).append(' ').append(p);
    }

    /** What he said, in the app's quotation marks, so the heard part can never be mistaken for the app's words. */
    private static String quoted(String heard) {
        String h = short1(heard);
        if (h.length() == 0) return "";
        return "«" + h + "»";
    }

    /** One line: no newline inside a part, no run of spaces. */
    private static String short1(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').replace('\r', ' ').trim();
        while (t.indexOf("  ") >= 0) t = t.replace("  ", " ");
        return t;
    }

    /**
     * The part, cut at a word boundary, with «…» so he can see it was cut rather than wonder where the rest went.
     *
     * <p>Cut at the last space before the limit: half a word is worse than one word fewer.
     */
    public static String cut(String s, int max) {
        String t = short1(s);
        if (t.length() <= max) return t;
        int at = t.lastIndexOf(' ', max - 1);
        if (at < max / 2) at = max - 1;
        return t.substring(0, at).trim() + "…";
    }
}
