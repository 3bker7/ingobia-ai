package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What he says to see the buttons on his screen, and what is kept after he has looked at the names.
 *
 * <p>His rule, 15 December: the map is read off the screen and shown to him before anything is saved, and the name
 * kept is the name on the screen letter for letter ({@link ScreenNames}). Nothing is learned on its own, and nothing
 * is guessed: the app reads, says what it is about to keep, and waits.
 *
 * <p>The floor is the map's own floor: fewer than three names is not a screen, and saving it would make a signature
 * so weak that another screen could match it (MapBuild.MIN_NODES).
 */
public final class ScreenMap {

    /** What he says to ask what is on the screen. */
    static final String[] ASK = {"شوف الشاشه دي فيها ايه", "الشاشه دي فيها ايه", "ايه الازرار هنا",
        "قوللي الازرار اللي على الشاشه", "علمني الشاشه دي", "ايه اللي على الشاشه دي"};

    private ScreenMap() { }

    /** Whether he is asking to read the screen he is on. */
    public static boolean asks(String said) {
        if (said == null) return false;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        for (int i = 0; i < ASK.length; i++) {
            if (n.equals(NameSlot.norm(Normalize.of(ASK[i])).trim())) return true;
        }
        // «شوف الشاشة» alone is a request to look, not to map: only the whole question counts
        return false;
    }

    /**
     * The names that stay after he says which ones are not buttons. A name is removed only when he says it as it is
     * on the screen - «الستوري» removes «الستوري» and not «ستوري» - and the rest keep their order.
     */
    public static List<String> keep(List<String> names, List<String> notButtons) {
        List<String> out = new ArrayList<String>();
        if (names == null) return out;
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            boolean drop = false;
            if (notButtons != null) {
                for (int j = 0; j < notButtons.size(); j++) {
                    if (name.equals(ScreenNames.trimSpace(notButtons.get(j)))) drop = true;
                }
            }
            if (!drop) out.add(name);
        }
        return out;
    }

    /** «هحفظ: … — قوللي اللي مش زرار وأنا أشيله» — the names themselves, before anything is saved. */
    public static String askLine(List<String> names) {
        if (names == null || names.isEmpty()) return Capture.NOTHING;
        return ScreenNames.line(names) + " — قوللي اللي مش زرار وأنا أشيله";
    }

    /** Whether what is left is a screen worth saving. */
    public static boolean canSave(int kept) {
        return kept >= MapBuild.MIN_NODES;
    }

    /** What he hears after it is saved, or why nothing was saved. */
    public static String saveLine(int kept) {
        if (!canSave(kept)) {
            return "مش هحفظ — " + Calc.toArabicDigits(String.valueOf(kept)) + " أسماء قليلين على شاشة، محتاج تلاتة على الأقل";
        }
        return "حفظت " + Calc.toArabicDigits(String.valueOf(kept)) + " من الشاشة";
    }
}
