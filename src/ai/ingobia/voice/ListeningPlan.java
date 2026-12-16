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

    /** «فهمت: …» with his own words, and nothing at all while there is nothing understood. */
    public static String understood(String sentence, String resolved) {
        String s = sentence == null ? "" : sentence.trim();
        String r = resolved == null ? "" : resolved.trim();
        if (s.length() == 0 || r.length() == 0) return "";
        return "فهمت: " + s;
    }

    /** True when the screen should show a sentence at all: an empty box is not a listening screen. */
    public static boolean showsSentence(String heard) {
        return heard != null && heard.trim().length() > 0;
    }
}
