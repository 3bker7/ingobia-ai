package ai.ingobia.voice;

/**
 * A phrase that describes something is not the name of an app.
 *
 * <p>Owner's fourth set, 18 December: «افتح نفس الأغنية اللي شغلتها امبارح» opened an app by that name. The mark here is a
 * relative clause («اللي»، «الذي») or a pointing-at-the-past word («نفس») - a name is a name, a description is a description.
 * Deliberately narrow: the wider rule "not in the list, so not an app" cost 67 held-out rows, because the mirror's app list
 * is not the phone's.
 */
public final class Describes {

    private Describes() { }

    static final String[] MARKS = {"اللي", "اللى", "الذي", "التي", "نفس", "اللي شغلتها", "امبارح", "امس"};

    /** The question, in his words. */
    public static final String ASK = "تقصد أنهي برنامج؟";

    /** True when the target describes something instead of naming it. */
    public static boolean is(String target) {
        if (target == null) return false;
        String t = " " + NameSlot.norm(Normalize.of(target)).trim() + " ";
        if (t.trim().length() == 0) return false;
        for (int i = 0; i < MARKS.length; i++) {
            String w = NameSlot.norm(Normalize.of(MARKS[i]));
            if (t.contains(" " + w + " ")) return true;
        }
        return false;
    }
}
