package ai.ingobia.voice;

/**
 * What «وريني» shows: the last thing the app heard, in the app's own words.
 *
 * <p>Ahmed's screen review, 19 December, item 6: «وريني» opened a developer log page with English in it and a privacy
 * statement. «وريني» means show me - it is not a request for a log. So it shows the sentence it heard last, big, and
 * one line saying what to do if that sentence is wrong.
 */
public final class LastPlan {

    public static final String TITLE = "آخر حاجة سمعتها";

    /** When nothing has been heard yet. */
    public static final String EMPTY = "لسه ما سمعتش حاجة — اضغط المايك واتكلم";

    /** Under the sentence, always the same: what to do if it is not what he said. */
    public static final String AGAIN = "لو دي مش اللي قلتها، اضغط المايك وقولها تاني";

    /** The button that goes back. */
    public static final String BACK = "رجوع";

    private LastPlan() { }

    /** The sentence, quoted the way the app quotes his words elsewhere. */
    public static String heard(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return EMPTY;
        return "«" + s + "»";
    }

    /** Whether there is anything to show. */
    public static boolean has(String said) {
        return said != null && said.trim().length() > 0;
    }
}
