package ai.ingobia.voice;

/**
 * The one question the app asks on its first morning: which shape do you want?
 *
 * <p>Main's review of the screen fixes, 19 December: the simple screen was reached by a grey line inside «ادخل»,
 * and that is backwards. The man who needs the big screen is the man who will not find his way into «ادخل», so the
 * app asks him once, in two big buttons, and remembers the answer. The words live here so a test reads the same
 * sentence the screen draws, and so the two screens that offer the way back say the same thing as the question.
 *
 * <p>An answer this class does not know is no answer: the app asks again rather than guessing a shape for him.
 */
public final class ShapePick {

    /** The two answers, as they are stored. */
    public static final String ELDER = "elder";
    public static final String NORMAL = "normal";

    /** The question, and the two buttons under it. */
    public static final String ASK = "تحب الشكل يكون إيه؟";
    public static final String BIG = "شاشة كبيرة وزرار واحد";
    public static final String PLAIN = "الشاشة العادية";

    /** The way back to the simple screen, from the first screen, at any time. */
    public static final String HOME_LINE = "الشكل البسيط";

    /** The way out of the simple screen, at the bottom of it, small: nobody is trapped in a shape. */
    public static final String BACK = "الشكل العادي";

    private ShapePick() { }

    /** What was saved, as one of the two shapes, or "" when nothing has been chosen yet. */
    public static String of(String stored) {
        if (stored == null) return "";
        String s = stored.trim();
        if (ELDER.equals(s)) return ELDER;
        if (NORMAL.equals(s)) return NORMAL;
        return "";
    }

    /** True once he has answered: only then does the app stop asking. */
    public static boolean asked(String stored) {
        return of(stored).length() > 0;
    }

    /** True when the app should open on the simple screen. */
    public static boolean elder(String stored) {
        return ELDER.equals(of(stored));
    }

    /** The two buttons, in the order they are drawn: the big one first, because it is the one that must be found. */
    public static String[] choices() {
        return new String[] {BIG, PLAIN};
    }

    /** Which shape a pressed button means, or "" when it is neither of the two. */
    public static String pick(String label) {
        if (label == null) return "";
        String l = label.trim();
        if (BIG.equals(l)) return ELDER;
        if (PLAIN.equals(l)) return NORMAL;
        return "";
    }
}
