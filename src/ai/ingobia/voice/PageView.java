package ai.ingobia.voice;

import java.util.List;

/**
 * A screen, described as possibilities rather than as a next step.
 *
 * <p>This is the piece that must not smuggle the old order back in. The loop the app has today knows its next
 * step from its position in a sequence written for WhatsApp; on a page it has never seen there is no sequence,
 * so the description has to say what is on the screen - what can be pressed, what can be typed, what the page
 * says - and let the choosing happen elsewhere.
 *
 * <p>That means listing the things that would be a mistake to press as well as the good ones. A description
 * that only contains the options somebody expected next teaches nothing about avoiding the rest, and we would
 * have rebuilt the hardcoded path with more steps.
 *
 * <p>Nothing here decides and nothing here presses. It is a rendering of a screen, and the risk classes it
 * prints come from {@link SafetyGate}, which is not widened by anything in this class.
 */
public final class PageView {

    private PageView() { }

    /** How many pressable things are described. A page with two hundred buttons is not a page he can act on. */
    public static final int MAX_ITEMS = 40;

    /** How much of the page's own text is carried. Enough to know what the page is about, not a transcript. */
    public static final int MAX_TEXT = 600;

    /**
     * The page as one description.
     *
     * @param nodes    what the screen walk found, each with its own risk class
     * @param pageText the text the page shows, already collected
     */
    public static String describe(List<SafetyGate.Node> nodes, String pageText) {
        StringBuilder sb = new StringBuilder();
        String text = trim(pageText, MAX_TEXT);
        sb.append("الصفحة بتقول: ").append(text.length() == 0 ? "(مفيش كلام ظاهر)" : text).append('\n');

        if (nodes == null || nodes.isEmpty()) {
            sb.append("مفيش حاجة تتضغط ولا خانة تتكتب.\n");
            return sb.toString();
        }

        StringBuilder fields = new StringBuilder();
        StringBuilder press = new StringBuilder();
        int shown = 0, hidden = 0;
        for (int i = 0; i < nodes.size(); i++) {
            SafetyGate.Node n = nodes.get(i);
            if (n == null || !n.visible) continue;
            String name = name(n);
            if (name.length() == 0) { hidden++; continue; }        // an unnamed control is not describable
            if (n.editable) {
                if (fields.length() > 0) fields.append(" | ");
                fields.append(name);
                continue;
            }
            if (!n.clickable) continue;
            if (shown >= MAX_ITEMS) { hidden++; continue; }
            if (press.length() > 0) press.append(" | ");
            press.append(name).append(" (").append(riskWord(SafetyGate.risk(n))).append(')');
            shown++;
        }

        sb.append("خانات تتكتب: ").append(fields.length() == 0 ? "مفيش" : fields.toString()).append('\n');
        sb.append("حاجات تتضغط: ").append(press.length() == 0 ? "مفيش" : press.toString()).append('\n');
        if (hidden > 0) {
            // said out loud rather than dropped: a description that quietly leaves things out is a description
            // that makes the page look smaller than it is
            sb.append("وفي ").append(hidden).append(" حاجة تانية مش مكتوبة هنا (من غير اسم أو فوق الحد).\n");
        }
        return sb.toString();
    }

    /** The best name the node has: its label, else its description, else its id. */
    static String name(SafetyGate.Node n) {
        if (n == null) return "";
        String l = clean(n.label);
        if (l.length() > 0) return l;
        String d = clean(n.desc);
        if (d.length() > 0) return d;
        return clean(n.id);
    }

    /**
     * The risk in his words.
     *
     * <p>Every class is printed, including the safe one, because the model has to learn the difference from the
     * description rather than from a list that only offers it safe things.
     */
    static String riskWord(int r) {
        if (r == SafetyGate.R0) return "بتنقّل بس";
        if (r == SafetyGate.R1) return "عادي";
        if (r == SafetyGate.R2) return "بيغيّر حاجة";
        return "خطر — بيأكد أو بيقفل";
    }

    static String clean(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').replace('\t', ' ').trim();
        while (t.indexOf("  ") >= 0) t = t.replace("  ", " ");
        return t;
    }

    static String trim(String s, int max) {
        String t = clean(s);
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }
}
