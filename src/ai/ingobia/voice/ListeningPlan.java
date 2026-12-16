package ai.ingobia.voice;

/**
 * The words of the listening screen: «بيسمعك…», the sentence as it lands letter by letter, the line that says
 * what the app understood, and the one way out. Pure, so a test can hold the rules without a phone.
 *
 * <p>His rule that shapes it: silence is the worst answer, and acting on the wrong meaning is worse than asking.
 * So the «فهمت» line only appears when the sentence really resolved to something, and it repeats his words back
 * instead of naming an intent.
 */
public final class ListeningPlan {

    public static final String TITLE = "بيسمعك…";
    public static final String LEAVE = "سيب المايك لما تخلص";
    public static final String CANCEL = "إلغاء";
    public static final String CURSOR = "|";

    private ListeningPlan() {
    }

    /** What he has heard so far, with the cursor where his voice stopped. */
    public static String live(String heard) {
        String t = heard == null ? "" : heard.trim();
        return t + CURSOR;
    }

    /**
     * «فهمت: …» - and only when the understanding is not the same words he already sees.
     *
     * <p>Ahmed, 16 December: the big line and «فهمت» said the same sentence twice, and that looks wrong. So the
     * line appears only when the app understood something more or repaired something: a corrected sentence, or
     * what it broke the sentence into (the act, who, what, when). When the understanding is his own sentence
     * word for word, the screen stays quiet.
     */
    public static String understood(String sentence, String resolved, String breakdown) {
        String s = flat(sentence);
        String r = flat(resolved);
        String b = flat(breakdown);
        if (s.length() == 0) return "";
        // only his own language: an intent name is not something he can read
        if (b.length() > 0 && !b.equals(s) && hasArabic(b)) return "فهمت: " + b;
        if (r.length() > 0 && !r.equals(s) && hasArabic(r)) return "فهمت: " + r;
        return "";
    }

    static boolean hasArabic(String t) {
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= 0x0600 && c <= 0x06FF) return true;
        }
        return false;
    }

    /** The same words with one space between them, so a difference is a real difference. */
    static String flat(String v) {
        if (v == null) return "";
        String t = v.trim().replace('\n', ' ').replace('\r', ' ');
        while (t.indexOf("  ") >= 0) t = t.replace("  ", " ");
        return t;
    }

    /** True when the screen should show a sentence at all: an empty box is not a listening screen. */
    public static boolean showsSentence(String heard) {
        return heard != null && heard.trim().length() > 0;
    }
}
