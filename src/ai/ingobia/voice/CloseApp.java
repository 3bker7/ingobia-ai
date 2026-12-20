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

    /**
     * What it says after it takes him home. It does not claim the program is closed: Android does not let one app
     * close another, and a line that says «قفلت واتساب» would be a lie he can check in one press (owner's decision,
     * 20 December: take him to the home screen and say plainly the program is still open in the background).
     */
    public static final String LINE = "رجعتك للشاشة الرئيسية — البرنامج لسه مفتوح في الخلفية، ولو عايز تقفله اسحبه من تحت لفوق";

    static final String[] VERBS = {"اقفل", "اقفلي", "قفل", "سكر", "سكّر", "غلق", "اطفي", "أطفي"};

    /** The phone's own switches: a sentence about one of these is not a request to close a program. */
    static final String[] SETTINGS = {"الطيران", "طيران", "الداتا", "داتا", "البلوتوث", "بلوتوث", "الشبكه",
        "شبكه", "النت", "نت", "الانترنت", "انترنت", "الشاشه", "شاشه", "الصوت", "صوت", "النغمه", "نغمه",
        "السطوع", "سطوع", "الواي", "فاي", "الموبايل", "موبايل", "التليفون", "تليفون"};

    /** The app he named, in his words, or "" when the sentence names none. */
    public static String name(String said) {
        if (said == null || !is(said)) return "";
        String[] w = NameSlot.norm(Normalize.of(said)).split("\\s+");
        for (int i = 0; i < w.length; i++) {
            if (KnownApps.exact(w[i])) return w[i];
            String near = KnownApps.close(w[i]);
            if (near.length() > 0) return near;
        }
        return "";
    }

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
        // a setting is not an app either: «اقفل الطيران» and «أطفي الداتا» were read as programs called «شي ان»
        // and «الهاتف», and the app took him to the home screen instead of answering (measured 20 December,
        // sweeping every capability word with every verb)
        for (int i = 0; i < w.length; i++) {
            for (int j = 0; j < SETTINGS.length; j++) if (w[i].equals(SETTINGS[j])) return false;
        }
        // the screen is not an app: «اقفل الشاشة» is the lock and keeps its own path
        if (n.contains("الشاشه") || n.contains("الشاشة") || n.contains("التليفون") || n.contains("الموبايل")) return false;
        for (int i = 0; i < w.length; i++) {
            if (KnownApps.exact(w[i])) return true;
            if (KnownApps.close(w[i]).length() > 0) return true;
        }
        return false;
    }
}
