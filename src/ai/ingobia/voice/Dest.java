package ai.ingobia.voice;

import java.util.List;

/**
 * Which node on a screen leads to the destination he named, decided from what the screen says rather than
 * from where things sit in pixels: the view id's suffix, the Arabic and English text, the content
 * description, the class, and whether the node sits in a repeated bottom group.
 *
 * It never picks the first of a tie. Two candidates that cannot be separated by exact id, then exact
 * description, then parent context, then clickability, then group membership are reported as AMBIGUOUS
 * with a sentence, because a wrong tap in a social app is not a small mistake.
 */
public final class Dest {

    public static final String PROFILE = "profile", SEARCH = "search", COMPOSE = "compose";

    public static final String AMBIGUOUS = "لقيت أكتر من مكان ممكن يكون كذا، ومش قادر أحدد الصح بأمان";

    /**
     * The floor a candidate must reach to count at all. A word that merely appears somewhere scores 60 and
     * is below it: without a floor, the best of a bad set always wins and the app presses the nearest wrong
     * thing with confidence. A starting constant, tuned from the log, not evidence.
     */
    public static final int MIN = 80;

    private Dest() { }

    /** What a candidate looks like, independent of the accessibility classes so it can be tested. */
    public static final class Cand {
        public final String id, label, desc, cls, parentText;
        public final boolean clickable;
        public final int groupIndex;      // -1 when not in a repeated bottom group
        public Cand(String id, String label, String desc, String cls, String parentText,
                    boolean clickable, int groupIndex) {
            this.id = id == null ? "" : id;
            this.label = label == null ? "" : label;
            this.desc = desc == null ? "" : desc;
            this.cls = cls == null ? "" : cls;
            this.parentText = parentText == null ? "" : parentText;
            this.clickable = clickable;
            this.groupIndex = groupIndex;
        }
    }

    /** The outcome: the node to press, or nothing plus the sentence that says why. */
    public static final class Pick {
        public final Cand node;
        public final boolean ambiguous;
        public final String say;
        Pick(Cand node, boolean ambiguous, String say) {
            this.node = node; this.ambiguous = ambiguous; this.say = say == null ? "" : say;
        }
        public boolean found() { return node != null; }
    }

    private static final String[][] WORDS = {
            // profile
            {PROFILE, "profile", "me", "myprofile", "بروفايل", "الملف الشخصي", "حسابي", "صفحتي", "بروفايلي"},
            // search
            {SEARCH, "search", "بحث", "ابحث", "دور"},
            // compose: writing something new, never pressing send
            {COMPOSE, "compose", "newpost", "status", "ستوري", "حالة", "منشور", "بوست"}
    };

    /** Score one candidate for one destination: id suffix first, then description, then text, then class. */
    public static int score(Cand c, String dest) {
        if (c == null || dest == null) return 0;
        String id = c.id.toLowerCase(java.util.Locale.ROOT);
        String label = NameSlot.norm(Normalize.of(c.label));
        String desc = NameSlot.norm(Normalize.of(c.desc));
        int best = 0;
        for (int i = 0; i < WORDS.length; i++) {
            if (!WORDS[i][0].equals(dest)) continue;
            for (int j = 1; j < WORDS[i].length; j++) {
                String term = NameSlot.norm(Normalize.of(WORDS[i][j]));
                String latin = WORDS[i][j].toLowerCase(java.util.Locale.ROOT);
                if (id.endsWith("/" + latin) || id.endsWith("_" + latin) || id.endsWith(":" + latin)) best = Math.max(best, 100);
                else if (id.contains(latin)) best = Math.max(best, 80);
                else if (term.length() > 0 && desc.equals(term)) best = Math.max(best, 90);
                else if (term.length() > 0 && label.equals(term)) best = Math.max(best, 85);
                else if (term.length() > 0 && (desc.contains(term) || label.contains(term))) best = Math.max(best, 60);
            }
        }
        if (best > 0 && c.groupIndex >= 0) best += 5;    // a bottom tab is where these usually live
        if (best > 0 && !c.clickable) best -= 30;        // it may be the label of the thing that is pressable
        return Math.max(0, best);
    }

    /** The single best candidate, or AMBIGUOUS when two cannot be separated. Never the first of a tie. */
    public static Pick find(List<Cand> nodes, String dest) {
        if (nodes == null || nodes.isEmpty()) return new Pick(null, false, "مفيش حاجة على الشاشة دي تشبه " + name(dest));
        Cand best = null;
        int bestScore = 0;
        for (int i = 0; i < nodes.size(); i++) {
            int s = score(nodes.get(i), dest);
            if (s < MIN) continue;                     // nothing under the floor is a candidate at all
            if (s > bestScore) { bestScore = s; best = nodes.get(i); }
        }
        if (best == null) return new Pick(null, false, "مفيش حاجة على الشاشة دي تشبه " + name(dest));
        // a tie at the top is not broken by order: it is broken by evidence, and if that fails it is asked
        Cand tie = null;
        for (int i = 0; i < nodes.size(); i++) {
            Cand c = nodes.get(i);
            if (c == best && score(c, dest) == bestScore) continue;
            if (score(c, dest) == bestScore) { tie = c; break; }
        }
        if (tie != null) {
            Cand byId = closer(best, tie, dest, 1);
            if (byId != null) return new Pick(byId, false, "");
            return new Pick(null, true, AMBIGUOUS);
        }
        return new Pick(best, false, "");
    }

    /** The tie-break order the spec names: exact id, exact description, parent context, clickability, group. */
    private static Cand closer(Cand a, Cand b, String dest, int step) {
        if (step == 1) {
            int sa = exactId(a, dest), sb = exactId(b, dest);
            if (sa != sb) return sa > sb ? a : b;
            return closer(a, b, dest, 2);
        }
        if (step == 2) {
            int sa = exactDesc(a, dest), sb = exactDesc(b, dest);
            if (sa != sb) return sa > sb ? a : b;
            return closer(a, b, dest, 3);
        }
        if (step == 3) {
            // parent context counts only when one side's parent actually names the destination and the
            // other's does not. A longer parent text is not evidence, and preferring it was a defect.
            String term = NameSlot.norm(Normalize.of(name(dest)));
            boolean pa = a.parentText.length() > 0 && NameSlot.norm(Normalize.of(a.parentText)).contains(term);
            boolean pb = b.parentText.length() > 0 && NameSlot.norm(Normalize.of(b.parentText)).contains(term);
            if (pa != pb) return pa ? a : b;
            return closer(a, b, dest, 4);
        }
        if (step == 4) {
            if (a.clickable != b.clickable) return a.clickable ? a : b;
            return closer(a, b, dest, 5);
        }
        if (a.groupIndex >= 0 && b.groupIndex < 0) return a;
        if (b.groupIndex >= 0 && a.groupIndex < 0) return b;
        return null;
    }

    private static int exactId(Cand c, String dest) {
        String id = c.id.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < WORDS.length; i++) {
            if (!WORDS[i][0].equals(dest)) continue;
            for (int j = 1; j < WORDS[i].length; j++) {
                String latin = WORDS[i][j].toLowerCase(java.util.Locale.ROOT);
                if (id.endsWith("/" + latin) || id.endsWith("_" + latin) || id.endsWith(":" + latin)) return 1;
            }
        }
        return 0;
    }

    private static int exactDesc(Cand c, String dest) {
        String desc = NameSlot.norm(Normalize.of(c.desc));
        for (int i = 0; i < WORDS.length; i++) {
            if (!WORDS[i][0].equals(dest)) continue;
            for (int j = 1; j < WORDS[i].length; j++) {
                if (desc.length() > 0 && desc.equals(NameSlot.norm(Normalize.of(WORDS[i][j])))) return 1;
            }
        }
        return 0;
    }

    /** The Arabic name of a destination, for the sentences. */
    public static String name(String dest) {
        if (PROFILE.equals(dest)) return "الملف الشخصي";
        if (SEARCH.equals(dest)) return "البحث";
        if (COMPOSE.equals(dest)) return "الكتابة";
        return "الحاجة اللي طلبتها";
    }
}
