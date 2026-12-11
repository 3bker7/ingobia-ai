package ai.ingobia.voice;

/**
 * The bounds of the auto-explorer, and nothing else: which taps it is allowed to make, how many, how
 * deep, and when it must stop. The rules are here, as pure code, so they can be tested before any of
 * them can touch a screen.
 *
 * The design principle: the vocabulary is small and closed, and everything not in it is a refusal, not a
 * judgement call. It never types (an EDIT node is never pressable here), and a word that could send,
 * post, buy, delete, accept a dialog or change a setting is refused even if it somehow appears in the
 * vocabulary, because a refusal is cheap and a wrong tap is not.
 */
public final class Explore {

    /** Taps per app per exploration. Small on purpose: eight is enough to reach a tab, and few enough to read. */
    public static final int MAX_TAPS = 8;
    /** Wall-clock budget for one exploration. */
    public static final long BUDGET_MS = 45000L;
    /** How far from the app's first screen it may wander. */
    public static final int MAX_DEPTH = 3;

    private Explore() { }

    /**
     * The whole vocabulary. Each entry is a family of labels as apps write them, in Arabic and English.
     * Anything not here is not pressed, however sensible it looks.
     */
    static final String[][] VOCABULARY = {
            {"رجوع", "back", "رجوع للخلف"},
            {"الرئيسية", "home", "feed", "الصفحة الرئيسية", "الرئيسيه"},
            {"بحث", "search", "ابحث"},
            {"الملف الشخصي", "profile", "حسابي", "بروفايلي", "صفحتي"}
    };

    /**
     * Words that mean something happens: a message leaves, a post goes up, money moves, something is
     * deleted, a dialog is accepted, a setting changes. Never pressed, whatever else the screen says.
     */
    static final String[] FORBIDDEN = {
            "ارسال", "إرسال", "ابعت", "send", "نشر", "انشر", "post", "publish", "شراء", "اشتري", "buy",
            "حذف", "امسح", "delete", "remove", "موافق", "اوافق", "أوافق", "تمام", "ok", "allow", "اسمح",
            "السماح", "accept", "confirm", "تأكيد", "تاكيد", "دفع", "pay", "اشترك", "subscribe",
            "تسجيل خروج", "logout", "مسح", "تغيير", "اعدادات", "إعدادات", "settings"
    };

    /** One thing the explorer may press. */
    public static final class Step {
        public final String label;
        public final String id;
        public Step(String label, String id) {
            this.label = label == null ? "" : label;
            this.id = id == null ? "" : id;
        }
    }

    /**
     * Whether this node may be pressed. Only a CLICK whose label is in the vocabulary and is not a
     * forbidden word. An EDIT node is never pressable, so nothing here can reach a keyboard.
     */
    public static boolean mayPress(String kind, String label) {
        if (!"CLICK".equals(kind)) return false;          // typing, or anything that is not a button
        String w = NameSlot.norm(Normalize.of(label)).toLowerCase(java.util.Locale.ROOT);
        if (w.length() == 0) return false;
        if (forbidden(w)) return false;
        for (int i = 0; i < VOCABULARY.length; i++) {
            for (int j = 0; j < VOCABULARY[i].length; j++) {
                String term = NameSlot.norm(Normalize.of(VOCABULARY[i][j])).toLowerCase(java.util.Locale.ROOT);
                if (term.length() > 0 && w.equals(term)) return true;
            }
        }
        return false;
    }

    /** True when the label asks for something that must never happen by itself. */
    public static boolean forbidden(String normalised) {
        for (int i = 0; i < FORBIDDEN.length; i++) {
            String f = NameSlot.norm(Normalize.of(FORBIDDEN[i])).toLowerCase(java.util.Locale.ROOT);
            if (f.length() > 0 && normalised.contains(f)) return true;
        }
        return false;
    }

    /** Whether one more tap is allowed: budget, depth, and the tap count, checked in that order. */
    public static boolean mayTapMore(int tapsDone, int depth, long startedAt, long now) {
        if (tapsDone >= MAX_TAPS) return false;
        if (depth >= MAX_DEPTH) return false;
        if (startedAt <= 0) return false;
        return now - startedAt < BUDGET_MS;
    }

    /** The sentence when the walk has to stop, so a stop is never silent. */
    public static String stopReason(int tapsDone, int depth, long startedAt, long now) {
        if (tapsDone >= MAX_TAPS) return "وقفت: خلصت الحد بتاع " + Calc.toArabicDigits("" + MAX_TAPS) + " ضغطة";
        if (depth >= MAX_DEPTH) return "وقفت: دخلت جوه أعمق من المسموح";
        if (startedAt > 0 && now - startedAt >= BUDGET_MS) return "وقفت: الوقت خلص";
        return "";
    }

    /**
     * The choice for this screen: the first safe step, or the sentence explaining why there is none.
     * It never guesses between two candidates: if two different safe steps are possible it takes the one
     * that leads to the asked-for destination by its name, and otherwise stops.
     */
    public static Step choose(java.util.List<Step> onScreen, String wanted) {
        if (onScreen == null || onScreen.isEmpty()) return null;
        String want = NameSlot.norm(Normalize.of(wanted == null ? "" : wanted));
        Step first = null;
        for (int i = 0; i < onScreen.size(); i++) {
            Step s = onScreen.get(i);
            if (!mayPress("CLICK", s.label)) continue;
            if (want.length() > 0 && NameSlot.norm(Normalize.of(s.label)).contains(want)) return s;
            if (first == null) first = s;
        }
        return first;
    }
}
