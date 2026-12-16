package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Confirming the buttons of a screen with his eye instead of his voice: the names it read are shown to him, he taps
 * the ones that are not buttons, and nothing is saved until he taps save.
 *
 * <p>Ahmed, 15 December: the name that is saved is the name on the screen, letter for letter - so what he taps is
 * matched by that exact name and nothing is tidied. And the floor stands: fewer than three names is not a screen, and
 * the save button refuses instead of saving a screen with two buttons in it.
 *
 * <p>What is new here, and why it is its own place: the walk is a reading, so a screen read and never confirmed writes
 * nothing. {@link #kept} returns an empty list unless he actually tapped save.
 */
public final class Confirm {

    /** The same floor the voice path uses: fewer than three names is not a screen. */
    public static final int MIN = 3;

    private Confirm() { }

    /** What he is shown: the names in the order the screen has them, each once, with only the space taken off. */
    public static List<String> offered(List<String> names) {
        List<String> out = new ArrayList<String>();
        if (names == null) return out;
        for (int i = 0; i < names.size(); i++) {
            String n = ScreenNames.trimSpace(names.get(i));
            if (n.length() == 0 || out.contains(n)) continue;
            out.add(n);
        }
        return out;
    }

    /**
     * What gets saved. Empty unless he tapped save, because a screen read and not confirmed writes nothing; and empty
     * when what is left is under the floor, because a screen with two buttons in it is not a screen.
     */
    public static List<String> kept(List<String> names, List<String> ticked, boolean tappedSave) {
        if (!tappedSave) return new ArrayList<String>();
        List<String> left = ScreenMap.keep(offered(names), ticked == null ? new ArrayList<String>() : ticked);
        if (!ScreenMap.canSave(left.size())) return new ArrayList<String>();
        return left;
    }

    /** Whether the save button may be pressed at all: the floor, said plainly. */
    public static boolean canSave(List<String> names, List<String> ticked) {
        List<String> left = ScreenMap.keep(offered(names), ticked == null ? new ArrayList<String>() : ticked);
        return ScreenMap.canSave(left.size());
    }

    /** A count in his words: the dual is said as it is, without a number in front of it. */
    static String count(int n, String one, String two, String few, String many) {
        if (n == 1) return one;
        if (n == 2) return two;
        return Coverage.digits(n) + " " + Coverage.plural(n, one, two, few, many);
    }

    /** The line on the screen above the list: what these names are, and what he does with them. */
    public static String askLine(int count) {
        return "دي " + count(count, "اسم واحد", "اسمين", "أسماء", "اسم")
                + " شفتهم على الشاشة — دوس على اللي مش زرار";
    }

    /** What he hears before he taps save, and what he hears if the floor stops him. */
    public static String countLine(int total, int ticked) {
        int left = total - ticked;
        if (left < MIN) {
            return "مش هحفظ — فاضل " + count(left, "اسم واحد", "اسمين", "أسماء", "اسم") + "، قليلين على شاشة";
        }
        String kept = "هحفظ " + count(left, "زرار واحد", "زرارين", "زرار", "زرار");
        if (ticked == 0) return kept;
        return kept + "، وشلت " + count(ticked, "اسم واحد", "اسمين", "أسماء", "اسم");
    }
}
