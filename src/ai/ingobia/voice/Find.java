package ai.ingobia.voice;

/**
 * The last thing the app tries when it does not know a place: a search on the network, and a strict test of what
 * comes back.
 *
 * <p>Ahmed, 15 December: the network answers about an app in general, not about the screen in front of him, so a
 * path built from a page can be right for another phone and wrong on his. An answer is only used when it names the
 * app he asked about, names the place he asked for, and says what to press. Anything else is «ماجاش حاجة مؤكدة» and
 * he is asked instead.
 */
public final class Find {

    /** What is asked of the network: his words, not ours. */
    public static String query(String app, String place) {
        String a = app == null ? "" : app.trim();
        String p = place == null ? "" : place.trim();
        if (p.length() == 0) return "إزاي ألاقي " + a;
        return "إزاي أفتح " + p + " في " + a;
    }

    /** The words a page uses when it is telling someone what to press. */
    static final String[] STEPS = {"دوس", "اضغط", "اختار", "افتح", "من تحت", "من فوق", "في الشريط", "اضغط على",
        "تضغط", "تختار"};

    /**
     * Whether an answer is certain enough to act on: it names the app, names the place, and says what to press. An
     * answer missing any of the three is not an answer.
     */
    public static boolean certain(String answer, String app, String place) {
        if (answer == null || answer.trim().length() == 0) return false;
        String a = NameSlot.norm(Normalize.of(answer)).trim();
        String appName = NameSlot.norm(Normalize.of(app == null ? "" : app)).trim();
        String placeName = NameSlot.norm(Normalize.of(place == null ? "" : place)).trim();
        if (appName.length() > 1 && a.indexOf(appName) < 0) return false;
        if (placeName.length() > 1 && a.indexOf(placeName) < 0) return false;
        for (int i = 0; i < STEPS.length; i++) {
            if (a.indexOf(NameSlot.norm(Normalize.of(STEPS[i]))) >= 0) return true;
        }
        return false;
    }

    /** What is kept when the answer is certain: the app, the place, and the words that were used. */
    public static String key(String app, String place) {
        return "screen:" + (app == null ? "" : app.trim()) + ":" + (place == null ? "" : place.trim());
    }
}
