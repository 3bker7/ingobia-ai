package ai.ingobia.voice;

import java.util.List;
import java.util.Locale;

/**
 * The size of the status text, and what the stage line says when it could not be set.
 *
 * WhatsApp opens the text composer at its own default size, so a status posted without touching the size
 * control is small: the wrong thing for the person this app is for. The composer has one control that opens the
 * sizes, and the app asks for the largest and nothing else, which is why the target is a named constant rather
 * than a setting.
 *
 * The matching lives here, away from Android, for one reason: it can then be tested on a set of labels written
 * before any of it ran. The service only walks the tree, asks this class which node is which, and taps it.
 *
 * A size that cannot be found is not a failure. The status still goes, at the default size, and the stage line
 * says which of the two happened instead of leaving him to notice.
 */
public final class StatusSize {

    /** The stages of the one sizing attempt, so the service never has to hold a bare int. */
    public static final int NOT_TRIED = 0, OPENED = 1, PICKED = 2, DONE = 3;

    /** How many looks a sheet gets before the app stops trying and posts at the default size. */
    public static final int LOOKS = 2;

    /** The only size this app asks for. */
    public static final String WANTED = "largest";

    /** Labels on the control that opens the sizes, folded. */
    private static final String[] CONTROL_LABELS = {
            "aa", "a", "حجم الخط", "حجم", "خط", "font", "font size", "text size", "size"
    };

    /** Ids that only a font control carries. Bare "size" is deliberately absent: it is too common. */
    private static final String[] CONTROL_IDS = {
            "font", "text_size", "font_size", "size_button", "sizebutton", "textformat", "text_format"
    };

    /** The words that name the largest option outright, when the version spells it out. */
    private static final String[] LARGE_WORDS = {
            "كبير", "أكبر", "اكبر", "large", "largest", "big", "biggest"
    };

    private StatusSize() { }

    /** One node as the service found it: what it says, and how big and where it sits on screen. */
    public static final class Choice {
        public final String label, desc, id;
        public final int height, right;
        /** True for the control that was tapped to open the sheet, so it is never mistaken for a size. */
        public final boolean sameAsControl;

        public Choice(String label, String desc, String id, int height, int right, boolean sameAsControl) {
            this.label = label == null ? "" : label;
            this.desc = desc == null ? "" : desc;
            this.id = id == null ? "" : id;
            this.height = height;
            this.right = right;
            this.sameAsControl = sameAsControl;
        }
    }

    private static String fold(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT).replace("\u00a0", " ");
    }

    private static boolean has(String folded, String[] wanted) {
        for (int i = 0; i < wanted.length; i++) if (folded.equals(wanted[i])) return true;
        return false;
    }

    private static boolean idHas(String id, String[] parts) {
        String low = fold(id);
        if (low.length() == 0) return false;
        for (int i = 0; i < parts.length; i++) if (low.indexOf(parts[i]) >= 0) return true;
        return false;
    }

    /**
     * The control that opens the sizes. The label is matched whole: a box that happens to contain the word
     * "size" in a sentence is not this control, and a tap on the wrong box is a tap on the wrong thing.
     */
    public static boolean isControl(String label, String desc, String id) {
        String l = fold(label), d = fold(desc);
        if (has(l, CONTROL_LABELS) || has(d, CONTROL_LABELS)) return true;
        return idHas(id, CONTROL_IDS);
    }

    /** One of the sizes inside the sheet: the same labels, and never the control that opened it. */
    public static boolean isOption(Choice c) {
        if (c == null || c.sameAsControl) return false;
        if (isControl(c.label, c.desc, c.id)) return true;
        String l = fold(c.label);
        return has(l, LARGE_WORDS);
    }

    /**
     * Which option is the largest: the one that says so, else the tallest, and on a tie the rightmost, because
     * the sizes are laid out small to large. Never a guess when there is nothing to choose from: -1.
     */
    public static int largest(List<Choice> options) {
        if (options == null) return -1;
        int named = -1, tall = -1;
        for (int i = 0; i < options.size(); i++) {
            Choice c = options.get(i);
            if (!isOption(c)) continue;
            if (named < 0 && has(fold(c.label), LARGE_WORDS)) named = i;
            if (tall < 0 || better(c, options.get(tall))) tall = i;
        }
        if (named >= 0) return named;
        return tall;
    }

    /** Taller wins; on the same height the rightmost wins. */
    private static boolean better(Choice a, Choice b) {
        if (a.height != b.height) return a.height > b.height;
        return a.right > b.right;
    }

    /** The stage line: what happened to the size, in the same breath as the post. */
    public static String said(boolean sized) {
        return sized ? "كبرت خط الحالة"
                : "الحالة هتتنشر بالحجم الافتراضي — مش لاقي زر الحجم";
    }

    /** The line for the log, a token rather than a sentence. */
    public static String code(boolean sized) {
        return sized ? "largest" : "default";
    }
}
