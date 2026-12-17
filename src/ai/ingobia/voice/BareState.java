package ai.ingobia.voice;

/**
 * A state word on its own is a question, not a switch.
 *
 * <p>Owner order (Muse's state table, 17 December): «الفلاش»، «الصوت»، «المنبه» alone must be asked about, not
 * acted on. The bare name is the door to every wrong action in the family - «الفلاش» switched the torch on, and
 * «المنبه» set an alarm at midnight - because the name carries no verb and the app supplied one of its own.
 *
 * <p>What it does not touch: a name with a verb in front («شغل الفلاش» is a switch, «اقفل الصوت» is a change) and
 * a name inside a longer request («الفلاش مش شغال» is a state he is telling the app about).
 */
public final class BareState {

    private BareState() { }

    /** The words that name a state and nothing else. */
    static final String[] NAMES = {"الفلاش", "فلاش", "الفلاشه", "الفلاشة", "الكشاف", "كشاف", "النور", "نور",
            "الصوت", "صوت", "المنبه", "منبه", "الصامت", "صامت", "الوضع الصامت"};

    /** True when the whole sentence is one of those names. */
    public static boolean asks(String said) {
        String[] w = words(said);
        if (w.length == 0) return false;
        if (w.length > 1) return false;
        for (int i = 0; i < NAMES.length; i++) {
            if (w[0].equals(NameSlot.norm(Normalize.of(NAMES[i])))) return true;
        }
        return false;
    }

    /** What the app asks back, in his words, so the press after it is one word. */
    public static String question(String said) {
        String[] w = words(said);
        String one = w.length > 0 ? w[0] : "";
        for (int i = 0; i < NAMES.length; i++) {
            if (!one.equals(NameSlot.norm(Normalize.of(NAMES[i])))) continue;
            if (i <= 7) return "أولّع الفلاش؟";        // the torch family
            if (i <= 9) return "أعلي الصوت ولا أوطّيه؟";
            if (i <= 11) return "أنبهك امتى؟";
            return "أخلي الموبايل صامت؟";
        }
        return "أعمل إيه فيه؟";
    }

    static String[] words(String said) {
        if (said == null) return new String[0];
        String t = NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", "").trim();
        return t.length() == 0 ? new String[0] : t.split("\\s+");
    }
}
