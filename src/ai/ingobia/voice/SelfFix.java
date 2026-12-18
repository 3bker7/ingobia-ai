package ai.ingobia.voice;

/**
 * «لا مش ده، التاني»: he changed his mind inside the sentence, so the name in it is not the name he wants.
 *
 * <p>Owner's blind set, 18 December: «افتح… لا مش ده، التاني» opened the app named before the correction. Opening the wrong
 * app is not a small thing - it puts a screen in front of him and, in this app, may type into it. A sentence that takes
 * itself back asks which one he means.
 */
public final class SelfFix {

    private SelfFix() { }

    /** The ways a sentence takes itself back. */
    static final String[][] MARKS = {
        {"لا", "مش"}, {"لا", "مش", "ده"}, {"لا", "مش", "دي"}, {"مش", "ده"}, {"مش", "دي"},
        {"قصدي"}, {"أقصد"}, {"اقصد"}
    };

    /** The question, in his words. */
    public static final String ASK = "أنهي واحد بالظبط؟";

    /**
     * True when the sentence takes itself back, in words that only mean that: «لا مش ده»، «قصدي».
     *
     * <p>«التاني» and «بدل» were in the first list and cost nine held-out rows that used to work - they are ordinary words
     * in a sentence, and a word that sometimes means a correction is not a correction (18 December, the same mistake as
     * the wide «و» rule).
     */
    public static boolean has(String said) {
        if (said == null) return false;
        String[] t = IngobiaModel.norm(said).split(" ");
        for (int m = 0; m < MARKS.length; m++) {
            String[] want = MARKS[m];
            for (int i = 0; i + want.length <= t.length; i++) {
                boolean all = true;
                for (int k = 0; k < want.length; k++) {
                    if (!t[i + k].equals(NameSlot.norm(Normalize.of(want[k])))) { all = false; break; }
                }
                if (all) return true;
            }
        }
        return false;
    }
}
