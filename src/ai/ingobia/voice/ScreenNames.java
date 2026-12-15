package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The names of the buttons on his screen, kept exactly as the screen says them.
 *
 * <p>His rule, 15 December: the name that is saved is the name on the screen, letter for letter. No tidying, no
 * improvement, no translation. A button that says «الستوري» is saved as «الستوري» and not «ستوري», because this
 * is the text the app will look for on the screen later, and a name we edited is a name it will not find.
 *
 * <p>Before anything is saved he sees the names themselves - «هحفظ: الستوري، الإعدادات، الإشعارات» - so what is
 * kept is something he has read, not something the app decided.
 */
public final class ScreenNames {

    /** The same ceiling the map has: forty names is a screen, more is a list of everything. */
    public static final int MAX = MapBuild.MAX_LABELS_PER_SCREEN;

    private ScreenNames() { }

    /**
     * The names from a capture, in the order the screen has them. Only the space around a name is taken off - the
     * text itself is untouched - and a name that appears twice is kept once. A password field is not a name.
     */
    public static List<String> exact(List<MapBuild.Captured> captured) {
        List<String> out = new ArrayList<String>();
        if (captured == null) return out;
        for (int i = 0; i < captured.size() && out.size() < MAX; i++) {
            MapBuild.Captured c = captured.get(i);
            if (c == null || c.secret) continue;
            String name = "EDIT".equals(c.kind) ? c.hint : c.label;
            name = trimSpace(name);
            if (name.length() == 0) continue;
            if (out.contains(name)) continue;
            out.add(name);
        }
        return out;
    }

    /** Only the space around it: the letters are his screen's, not ours. */
    static String trimSpace(String s) {
        if (s == null) return "";
        int a = 0, b = s.length();
        while (a < b && (s.charAt(a) == ' ' || s.charAt(a) == '\n' || s.charAt(a) == '\t')) a++;
        while (b > a && (s.charAt(b - 1) == ' ' || s.charAt(b - 1) == '\n' || s.charAt(b - 1) == '\t')) b--;
        return s.substring(a, b);
    }

    /** «هحفظ: الستوري، الإعدادات، الإشعارات» — the names themselves, before anything is saved. */
    public static String line(List<String> names) {
        if (names == null || names.isEmpty()) return Capture.NOTHING;
        StringBuilder b = new StringBuilder("هحفظ: ");
        for (int i = 0; i < names.size() && i < 8; i++) {
            if (i > 0) b.append("، ");
            b.append(names.get(i));
        }
        if (names.size() > 8) b.append("، وكمان ").append(Calc.toArabicDigits(String.valueOf(names.size() - 8)));
        return b.toString();
    }

    /** What the measurement has to say: how many names are right, how many are noise, and how many were missed. */
    public static final class Score {
        public final int right;
        public final int noise;
        public final int missing;
        public Score(int right, int noise, int missing) {
            this.right = right;
            this.noise = noise;
            this.missing = missing;
        }
        public String line() {
            return "صح " + Calc.toArabicDigits(String.valueOf(right))
                + "، زحمة " + Calc.toArabicDigits(String.valueOf(noise))
                + "، ضاع " + Calc.toArabicDigits(String.valueOf(missing));
        }
    }

    /**
     * The three numbers, against the buttons that are really on the screen as he reads them. A name is right only
     * when it matches letter for letter, because that is the only kind of match the app can use later.
     */
    public static Score score(List<String> shown, List<String> real) {
        List<String> s = shown == null ? new ArrayList<String>() : shown;
        List<String> r = real == null ? new ArrayList<String>() : real;
        int right = 0;
        for (int i = 0; i < s.size(); i++) if (r.contains(s.get(i))) right++;
        int missing = 0;
        for (int i = 0; i < r.size(); i++) if (!s.contains(r.get(i))) missing++;
        return new Score(right, s.size() - right, missing);
    }
}
