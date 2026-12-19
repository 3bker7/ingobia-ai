package ai.ingobia.voice;

/**
 * «اقفل واتساب»: a request to close a program, which the app cannot do.
 *
 * <p>Owner's seventh set, U37 (19 December): the app asked a question instead of saying it cannot. Asking suggests it might, and
 * a man who is told «مش فاهم» about something the app will never do will keep asking. The honest answer names what it cannot do
 * and where the button is.
 */
public final class CloseApp {

    private CloseApp() { }

    public static final String LINE = "مش بقدر أقفل البرامج — اقفله من زرار الهوم، أو اسحبه من تحت لفوق واقفله";

    static final String[] VERBS = {"اقفل", "اقفلي", "قفل", "سكر", "سكّر", "غلق", "اطفي", "أطفي"};

    /** True when the sentence asks to close an app: a closing verb and an app the table knows. */
    public static boolean is(String said) {
        if (said == null) return false;
        String n = NameSlot.norm(Normalize.of(said));
        String[] w = n.split("\\s+");
        if (w.length < 2) return false;
        boolean verb = false;
        for (int i = 0; i < w.length; i++) {
            for (int j = 0; j < VERBS.length; j++) {
                if (w[i].equals(NameSlot.norm(Normalize.of(VERBS[j])))) verb = true;
            }
        }
        if (!verb) return false;
        // the screen is not an app: «اقفل الشاشة» is the lock and keeps its own path
        if (n.contains("الشاشه") || n.contains("الشاشة") || n.contains("التليفون") || n.contains("الموبايل")) return false;
        for (int i = 0; i < w.length; i++) {
            if (KnownApps.exact(w[i])) return true;
            if (KnownApps.close(w[i]).length() > 0) return true;
        }
        return false;
    }
}
