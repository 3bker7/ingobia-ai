package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What a learned route is keyed on, and how much it is trusted.
 *
 * A route learned on one screen breaks when the app updates or the screen changes, and a count of clean runs on
 * its own is not evidence that the screen is still the same screen. So the key is the package, the version it was
 * learned on, and a fingerprint of the screen: the actionable things on it, with volatile text masked, compared by
 * overlap rather than equality. A clock or a counter moving does not invalidate a route; a genuinely different
 * screen does.
 *
 * Trust is complete clean replays: down on any unverified step, zero on a version change or a correction, and a
 * route is only offered at two clean runs, and even then it runs only by his press.
 */
public final class RouteKey {

    /** How much of the learned screen has to still be there. Below this it is a different screen, not a changed one. */
    public static final double SAME_SCREEN = 0.75;

    /** Clean complete runs before a route may be offered at all. */
    public static final int NEEDED_RUNS = 2;

    private RouteKey() { }

    /** The screen's fingerprint: what can be pressed or typed, in a stable order, with volatile text taken out. */
    public static List<String> fingerprint(List<AppMap.Node> nodes) {
        List<String> out = new ArrayList<String>();
        if (nodes == null) return out;
        for (int i = 0; i < nodes.size(); i++) {
            AppMap.Node n = nodes.get(i);
            if (n == null) continue;
            String label = volatileText(n.label) ? "" : n.label;
            out.add(n.kind + ":" + NameSlot.norm(label));
        }
        return stable(out);
    }

    /** The same fingerprint taken from a walked screen. */
    public static List<String> of(Skel skel) {
        List<String> out = new ArrayList<String>();
        if (skel == null) return out;
        for (int i = 0; i < skel.nodes.size(); i++) {
            Skel.Node n = skel.nodes.get(i);
            if (n == null) continue;
            if (!n.clickable && !n.editable) continue;
            String label = volatileText(n.marker) ? "" : n.marker;
            out.add(n.role + ":" + NameSlot.norm(label));
        }
        return stable(out);
    }

    /**
     * Text that changes while the screen stays the same screen: a clock, a counter, a price, a badge, a date.
     * Masked rather than compared, because otherwise every screen looks new.
     */
    public static boolean volatileText(String label) {
        if (label == null) return true;
        String t = label.trim();
        if (t.length() == 0) return true;
        int letters = 0, digits = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isDigit(c)) digits++;
            else if (Character.isLetter(c)) letters++;
        }
        // "12:45", "99+", "٢٥", "3" — nothing to recognise the screen by
        if (letters == 0 && digits > 0) return true;
        // a counter or a badge glued to a word: "٣ رسايل" is fine, "12 new" is not evidence of anything
        if (digits > 0 && digits >= letters) return true;
        return false;
    }

    /** The key a route is stored under: the app, the version it was learned on, and the screen it starts on. */
    public static String key(String pkg, int versionCode, List<String> fingerprint) {
        String p = pkg == null ? "" : pkg.trim();
        return p + "@" + versionCode + "#" + Signature.of(p, fingerprint);
    }

    /** The version part alone, so a caller can tell a version change from a screen change. */
    public static int versionIn(String key) {
        if (key == null) return -1;
        int at = key.indexOf('@');
        int hash = key.indexOf('#');
        if (at < 0 || hash < at) return -1;
        try {
            return Integer.parseInt(key.substring(at + 1, hash));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** How much two screens share: the intersection over the union, so both a lost and a new control count. */
    public static double overlap(List<String> a, List<String> b) {
        if (a == null || b == null) return 0d;
        Set<String> left = new LinkedHashSet<String>(a);
        Set<String> right = new LinkedHashSet<String>(b);
        left.remove("");
        right.remove("");
        if (left.isEmpty() || right.isEmpty()) return 0d;
        int shared = 0;
        for (String s : left) if (right.contains(s)) shared++;
        int union = left.size() + right.size() - shared;
        return union == 0 ? 0d : (double) shared / (double) union;
    }

    /** Whether the screen in front of the phone is still the screen the route was learned on. */
    public static boolean sameScreen(List<String> learned, List<String> now) {
        return overlap(learned, now) >= SAME_SCREEN;
    }

    /**
     * The confidence in a route. Every change goes through here, so the rule is in one place and a caller cannot
     * quietly raise it: only a complete clean run raises it, any unverified step lowers it, and a correction or a
     * version change puts it back to nothing.
     */
    public static final class Trust {
        private int runs;
        private int version;

        public Trust(int runs, int version) {
            this.runs = Math.max(0, runs);
            this.version = version;
        }

        public int runs() { return runs; }

        public int version() { return version; }

        /** A complete clean replay. */
        public void clean() { runs++; }

        /** A step that could not be verified: the whole route drops a run, it does not stay where it was. */
        public void unverified() { if (runs > 0) runs--; }

        /** He corrected it: what was learned is not what he meant. */
        public void corrected() { runs = 0; }

        /** The app updated: the screen may be the same shape and is not the same screen. */
        public void versionChanged(int now) { version = now; runs = 0; }

        /** Whether the route may be offered, and even then it only runs by his press. */
        public boolean mayRun(boolean hisPress) { return hisPress && runs >= NEEDED_RUNS; }

        public String line() {
            if (runs == 0) return "المسار ده محتاج يتعلم من جديد";
            if (runs < NEEDED_RUNS) return "المسار ده اشتغل مرة واحدة — محتاج مرة كمان قبل ما أستخدمه لوحدي";
            return "مسار اتعلمته واشتغل " + Calc.toArabicDigits(String.valueOf(runs)) + " مرات";
        }
    }

    private static List<String> stable(List<String> in) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < in.size(); i++) {
            String s = in.get(i);
            if (s != null && s.length() > 0) out.add(s);
        }
        Collections.sort(out);
        return out;
    }
}
