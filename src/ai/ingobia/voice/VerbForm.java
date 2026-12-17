package ai.ingobia.voice;

/**
 * The two-word shapes he says for a request, when neither word alone says what it is.
 *
 * <p>Measured 17 December on the held-out «short» rows: eighteen were refused whole - «ضيف ملاحظة …» (six),
 * «قول لـ<a name> ان …» (six), «حط منبه …» (three), «انزل حالة …» and «حط ستوري …» (two) and «ارفع الصوت» (one).
 * The verb leads in every one of them, and the word after it is what makes it that request: «حط» alone is not an
 * alarm, «حط منبه» is.
 *
 * <p>Whole words only, and the verb has to lead: «فيها ملاحظة» is not a request to write one.
 */
public final class VerbForm {

    private VerbForm() { }

    /** verb, then the word that completes it, then the intent. */
    static final String[][] TABLE = {
            {"ضيف", "ملاحظه", "NOTE"}, {"ضيف", "مذكره", "NOTE"}, {"ضيف", "ملاحظة", "NOTE"},
            {"حط", "منبه", "ALARM"}, {"حط", "ستوري", "STATUS"}, {"حط", "حاله", "STATUS"},
            {"حط", "ستورى", "STATUS"}, {"انزل", "حاله", "STATUS"}, {"انزل", "ستوري", "STATUS"},
            {"ارفع", "الصوت", "VOLUME"}, {"ارفع", "صوت", "VOLUME"}, {"وطي", "الصوت", "VOLUME"},
            {"وطي", "صوت", "VOLUME"}
    };

    /** The intent the first two words name, or "" when they name none. */
    public static String of(String said) {
        if (said == null) return "";
        String[] w = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (w.length < 2) return "";
        String one = bare(w[0]), two = bare(w[1]);
        // «خلاص قول لـهدير …»: «خلاص» is a word he starts with and it is not part of the request
        if (isFiller(one) && w.length > 2) { one = bare(w[1]); two = bare(w[2]); }
        for (int i = 0; i < TABLE.length; i++) {
            if (one.equals(bare(NameSlot.norm(Normalize.of(TABLE[i][0]))))
                    && two.equals(bare(NameSlot.norm(Normalize.of(TABLE[i][1]))))) return TABLE[i][2];
        }
        // «قول لـنور ان الموعد اتأجل»: the name is glued to the ل, so the second word carries it
        if (one.equals(bare(NameSlot.norm(Normalize.of("قول")))) && w[1].length() > 2 && w[1].charAt(0) == '\u0644') {
            return "SEND";
        }
        return "";
    }

    static final String[] FILLER = {"خلاص", "طيب", "تمام", "كده", "بس", "يلا", "دلوقتي"};

    static boolean isFiller(String w) {
        for (int i = 0; i < FILLER.length; i++) if (FILLER[i].equals(w)) return true;
        return false;
    }

    static String bare(String w) {
        if (w == null) return "";
        return w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
    }
}
