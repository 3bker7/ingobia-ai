package ai.ingobia.voice;

/**
 * «زود الإضاءة مش بشوف»، «اطفي الوضع الليلي»، «زود حجم الخط مش بقرا كويس»: the app has no brightness, night-mode or
 * font-size capability at all, and saying «مش فاهم» to a man who cannot see well is the worst answer.
 *
 * <p>Main's rule is that the app never invents a capability it does not have and never leaves him in silence: it says
 * plainly that it cannot change this from here, and offers the one thing it can do - open the phone's display settings
 * where the switch lives - with the same single yes the other offers use.
 */
public final class DisplaySay {

    public static final long LIFE_MS = 90000L;

    /** What the sentence is about. */
    public static final String BRIGHT = "BRIGHT", NIGHT = "NIGHT", FONT = "FONT";

    static final String[] BRIGHTW = {"الاضاءة", "الاضاءه", "اضاءة", "إضاءة", "السطوع", "brightness"};
    // «الوضع الداكن» is the same thing in his other words: the two were answered differently - one with the line,
    // the other with a question about a program (measured 26 December)
    static final String[] NIGHTW = {"الوضع الليلي", "الوضع الليلى", "الوضع الداكن", "الوضع الداكنه", "الدارك مود",
            "dark mode"};
    static final String[] FONTW = {"حجم الخط", "حجم الكتابة", "حجم خط", "font size"};

    /** A request to change it, or the complaint that makes it one. */
    static final String[] VERB = {"زود", "كبر", "كبرلي", "علي", "علّي", "اعلي", "أعلي", "ارفع", "أرفع", "خفت", "قلل",
            "صغر", "وطي", "نزل", "اطفي", "شغل", "خلي", "غير", "مش بشوف", "مش بقرا", "مش شايف", "بتؤذيني"};

    private static String waiting;
    private static long at;

    private DisplaySay() { }

    static String norm(String w) { return NameSlot.norm(Normalize.of(w)).trim(); }

    static boolean has(String n, String[] list) {
        for (int i = 0; i < list.length; i++) {
            if (WordMatch.has(n, norm(list[i]))) return true;
        }
        return false;
    }

    /** Which of the three this sentence is about, or "" when it is not one of them. */
    public static String kind(String said) {
        if (said == null) return "";
        String n = norm(said);
        if (n.length() == 0) return "";
        boolean change = has(n, VERB);
        if (has(n, NIGHTW)) return NIGHT;
        if (!change) return "";
        if (has(n, FONTW)) return FONT;
        if (has(n, BRIGHTW)) return BRIGHT;
        return "";
    }

    /** The verbs that take it away, and the ones that take it down. */
    public static final String[] OFF = {"اطفي", "أطفي", "طفي", "اقفل", "أقفل", "قفل", "شيل", "بطل"};
    public static final String[] DOWN = {"خفت", "قلل", "صغر", "وطي", "نزل"};

    /**
     * Which side of the change he asked for: what the line has to name back.
     *
     * <p>Main, 26 December: a line that says «مش بعرف أشغل الوضع الليلي» to a man asking to switch it OFF is the app
     * reading his sentence and then answering a different one. The side is in his own verb, and the app already
     * carries the verb lists; the line reads them instead of assuming the switch on.
     */
    public static String side(String said) {
        if (said == null) return "";
        String n = norm(said);
        if (n.length() == 0) return "";
        if (has(n, OFF)) return "OFF";
        if (has(n, DOWN)) return "DOWN";
        return "ON";
    }

    /** The sentence he hears: what the app cannot do, and the one thing it offers. */
    public static String line(String kind) {
        return line(kind, "");
    }

    /** The same line, with the side he asked for named in it. */
    public static String line(String kind, String said) {
        String s = side(said);
        boolean off = "OFF".equals(s), down = "DOWN".equals(s);
        if (FONT.equals(kind)) return "مش بعرف " + (down ? "أصغّر" : "أكبّر") + " الخط من هنا. أفتحلك إعدادات الشاشة؟";
        if (NIGHT.equals(kind)) return "مش بعرف " + (off ? "أقفل" : "أشغل") + " الوضع الليلي من هنا. أفتحلك إعدادات الشاشة؟";
        if (BRIGHT.equals(kind)) return "مش بعرف " + (down ? "أوطّي" : "أزوّد") + " إضاءة الشاشة من هنا. أفتحلك إعدادات الشاشة؟";
        return "";
    }

    /** The line when he says no, or says nothing, and no screen was opened. */
    public static String waitingLine() { return "مستني. قول أيوه لو عايز أفتحلك إعدادات الشاشة."; }

    /** Keeps the offer waiting for his answer, and returns the sentence he hears. */
    public static synchronized String arm(String kind, long now) {
        return arm(kind, "", now);
    }

    /** Keeps the offer waiting, and answers with the side he asked for. */
    public static synchronized String arm(String kind, String said, long now) {
        waiting = kind;
        at = now;
        return line(kind, said);
    }

    /** The offer waiting for an answer, or null when nothing is waiting or the time is up. */
    public static synchronized String pending(long now) {
        if (waiting == null) return null;
        if (now - at > LIFE_MS) { waiting = null; return null; }
        return waiting;
    }

    /** The offer, once: spent whether he said yes or no. */
    public static synchronized String take() {
        String w = waiting;
        waiting = null;
        return w;
    }

    public static synchronized void clear() { waiting = null; }
}
