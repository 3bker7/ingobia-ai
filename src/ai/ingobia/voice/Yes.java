package ai.ingobia.voice;

/**
 * A yes, said the way he says it: «آه»، «أيوه»، «تمام»، «ماشي»، «طيب»، «ينفع»، «كمّل».
 *
 * <p>It exists because the app now asks before doing two requests one after the other, and the answer has to be
 * read the same way every time. A no is not a yes: anything that is not one of these words is a no, and the two
 * requests are dropped rather than run because he said something else.
 */
public final class Yes {

    static final String[] WORDS = {"آه", "أه", "اه", "أيوه", "ايوه", "أيوة", "ايوة", "أيوا", "تمام", "ماشي",
            "طيب", "ينفع", "اكمل", "أكمل", "كمّل", "كمل", "يلا", "براحتك", "أوكي", "اوكي", "ok"};

    /** What turns a yes into a no when it comes after it: «آه بس لأ» is not a yes. */
    static final String[] NO = {"لأ", "لا", "مش", "بلاش", "بعدين", "بعد", "بعدين", "لاحقا", "لاحقًا", "استنى",
        "مش دلوقتي", "مش حالا"};

    private Yes() { }

    /** Whether what he said is a yes. */
    public static boolean of(String said) {
        if (said == null) return false;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        String[] t = n.split("\\s+");
        // a one-word answer, or a short one that starts with a yes: «آه اعملهم» is a yes, «ماشي بس بعدين» is not
        for (int i = 0; i < WORDS.length; i++) {
            String w = NameSlot.norm(Normalize.of(WORDS[i])).trim();
            if (n.equals(w)) return true;
        }
        if (t.length <= 3) {
            for (int i = 0; i < WORDS.length; i++) {
                String w = NameSlot.norm(Normalize.of(WORDS[i])).trim();
                if (t[0].equals(w)) {
                    // a yes with a no inside it is a no: «آه بس لأ», «ماشي بس بعدين»
                    for (int j = 1; j < t.length; j++) {
                        for (int k = 0; k < NO.length; k++) {
                            if (t[j].equals(NameSlot.norm(Normalize.of(NO[k])).trim())) return false;
                        }
                    }
                    return true;
                }
            }
        }
        return false;
    }
}
