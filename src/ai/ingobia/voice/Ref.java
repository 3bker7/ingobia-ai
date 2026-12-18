package ai.ingobia.voice;

/**
 * A word that points at one of several, instead of naming it: «التاني»، «الأول»، «اللي بعده»، «ده»، «دي».
 *
 * <p>Owner's third review, 18 December: taking «التاني» out of the sentence-level list was right, but the gap is real - a
 * target made of a pointing word names nothing, and opening or calling whatever it happens to match is a guess. The rule
 * here is on the **target**, not the sentence, so a sentence that uses «التاني» as an ordinary word is untouched.
 */
public final class Ref {

    private Ref() { }

    static final String[] WORDS = {"التاني", "التانيه", "التانية", "الاول", "الاولى", "الأول", "الأولى",
        "اللي بعده", "اللي بعدها", "اللي بعدو", "ده", "دي", "دا", "دول"};

    /** The question, in his words. */
    public static final String ASK = "أنهي واحد؟";

    /** True when the target is only pointing: «التطبيق التاني»، «التاني»، «ده». */
    public static boolean has(String target) {
        if (target == null) return false;
        String t = " " + NameSlot.norm(Normalize.of(target)).trim() + " ";
        if (t.trim().length() == 0) return false;
        for (int i = 0; i < WORDS.length; i++) {
            String w = NameSlot.norm(Normalize.of(WORDS[i]));
            if (t.contains(" " + w + " ")) return true;
        }
        return false;
    }
}
