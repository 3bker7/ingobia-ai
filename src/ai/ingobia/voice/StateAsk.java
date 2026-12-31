package ai.ingobia.voice;

/**
 * A question about the state of the phone, not a request to change it.
 *
 * <p>BUILD DECISION, 17 December: «الصوت واطي» and «الفلاش مفتوح» are questions about the phone, and the answer is
 * the real state - the volume it is on, whether the torch is lit - never an app opened. Where the phone cannot read
 * the state, the answer is that it cannot, in his words.
 *
 * <p>Word identity: the volume words with «واطي» / «عالي» / «كام» are a question, and «وطّي الصوت» with the verb is
 * the command it already knows. A torch question is answered by the phone's own TORCH_STATE capability, so the
 * question forms are named there and the switch phrases stay with TORCH_ON / TORCH_OFF.
 */
public final class StateAsk {

    private StateAsk() { }

    static final String[] VOLUME = {"الصوت", "صوت"};
    static final String[] ASK = {"واطي", "عالي", "كام", "قد", "ايه", "إيه", "مستواه", "شحنه"};
    static final String[] TORCH = {"الفلاش", "فلاش", "الفلاشه", "الفلاشة", "الكشاف", "كشاف", "النور"};
    static final String[] TORCH_STATE = {"مفتوح", "مقفول", "قافل", "منور", "شغال", "طافي"};

    /** True when he is asking what the volume is, not asking to change it. */
    public static boolean volume(String said) {
        String[] w = words(said);
        if (w.length == 0) return false;
        if (!has(w, VOLUME)) return false;
        // a request to change it is not a question about it: «الصوت واطي» raises and «عايز الصوت عالي» raises
        // (owner order, 17 December: act at once, one step, and say the truth when it is already at the end).
        // a state word on its own is a statement about the level: answered with the level, then the offer to move it
        if (Volume.stateOnly(said)) return true;
        // The direction is Volume's decision, so the two rules cannot disagree about the same sentence.
        if (Volume.is(said)) return false;
        // «عايز الصوت عالي» is a request to raise it, not a question: every way he asks for the change is here
        if (has(w, new String[]{"وطي", "علي", "زود", "قلل", "ارفع", "نزل", "خلي", "خليه", "عايز", "عاوز",
                "أرفع", "كبر", "خفض", "حط", "هات", "وريني"})) return false;
        return has(w, ASK);
    }

    /** True when he is asking whether the torch is on, not asking to switch it. */
    public static boolean torch(String said) {
        String[] w = words(said);
        if (w.length == 0) return false;
        if (!has(w, TORCH)) return false;
        if (has(w, new String[]{"شغل", "ولع", "طفي", "اقفل", "اطفي", "قفل"})) return false;
        return has(w, TORCH_STATE);
    }

    /** What to say when the volume is read: «الصوت على ٧ من ١٥». */
    public static String volumeLine(int level, int max) {
        return line(level, max, "الصوت");
    }

    /** The same line about the sound he named: «الرنة على ٣ من ٧» when he said «الرنة» and not «الصوت». */
    public static String line(int level, int max, String what) {
        if (max <= 0 || level < 0) return "مش بعرف أقولك " + what + " كام";
        return what + " على " + level + " من " + max;
    }

    /** What to say when the torch state cannot be read. */
    public static String torchLine() {
        return "مش بعرف أقرا الفلاش — أقدر أولّعه أو أطفيه";
    }

    static String[] words(String said) {
        if (said == null) return new String[0];
        String t = NameSlot.norm(Normalize.of(said)).trim();
        if (t.length() == 0) return new String[0];
        // «الكشاف شغال؟»: the question mark is not part of the word
        String[] raw = t.split("\\s+");
        for (int i = 0; i < raw.length; i++) raw[i] = raw[i].replaceAll("[\\p{Punct}؟،]", "");
        return raw;
    }

    static boolean has(String[] w, String[] list) {
        for (int i = 0; i < w.length; i++) {
            String b = w[i].startsWith("ال") && w[i].length() > 3 ? w[i].substring(2) : w[i];
            for (int j = 0; j < list.length; j++) {
                String t = NameSlot.norm(Normalize.of(list[j]));
                if (w[i].equals(t) || b.equals(t)) return true;
            }
        }
        return false;
    }
}
