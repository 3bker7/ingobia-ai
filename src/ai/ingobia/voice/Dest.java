package ai.ingobia.voice;

import java.util.ArrayList;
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
    /** The chat list inside an app, and a person by the name he said: the other two places he asks for. */
    public static final String CHAT = "chat", PERSON = "person";

    public static final String AMBIGUOUS = "لقيت أكتر من مكان ممكن يكون كذا، ومش قادر أحدد الصح بأمان";

    /**
     * The floor a candidate must reach to count at all. A word that merely appears somewhere scores 60 and
     * is below it: without a floor, the best of a bad set always wins and the app presses the nearest wrong
     * thing with confidence. A starting constant, tuned from the log, not evidence.
     */
    public static final int MIN = 80;

    /**
     * Evidence in named classes, strongest first. A candidate is judged by its strongest class, and context
     * can only promote inside that class: a bottom-tab position never turns a partial word match into an
     * exact label. The class is carried out with the choice so the log can say what the decision rested on.
     */
    public static final int C_ID = 1, C_DESC = 2, C_LABEL = 3, C_PARTIAL = 4, C_NONE = 0;

    /** The strongest class this candidate matches for that destination. */
    public static int evidence(Cand c, String dest) {
        if (c == null || dest == null) return C_NONE;
        if (exactId(c, dest) > 0) return C_ID;
        if (exactDesc(c, dest) > 0) return C_DESC;
        if (exactLabel(c, dest) > 0) return C_LABEL;
        if (score(c, dest) > 0) return C_PARTIAL;
        return C_NONE;
    }

    static int exactLabel(Cand c, String dest) {
        String label = NameSlot.norm(Normalize.of(c.label));
        for (int i = 0; i < WORDS.length; i++) {
            if (!WORDS[i][0].equals(dest)) continue;
            for (int j = 1; j < WORDS[i].length; j++) {
                if (label.length() > 0 && label.equals(NameSlot.norm(Normalize.of(WORDS[i][j])))) return 1;
            }
        }
        return 0;
    }

    public static String className(int evidence) {
        if (evidence == C_ID) return "EXACT_ID";
        if (evidence == C_DESC) return "EXACT_DESCRIPTION";
        if (evidence == C_LABEL) return "EXACT_LABEL";
        if (evidence == C_PARTIAL) return "PARTIAL";
        return "NONE";
    }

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
        public final int evidence;     // the class the decision rested on
        Pick(Cand node, boolean ambiguous, String say) { this(node, ambiguous, say, C_NONE); }
        Pick(Cand node, boolean ambiguous, String say, int evidence) {
            this.node = node; this.ambiguous = ambiguous; this.say = say == null ? "" : say;
            this.evidence = evidence;
        }
        public boolean found() { return node != null; }
    }

    private static final String[][] WORDS = {
            // profile
            {PROFILE, "profile", "me", "myprofile", "بروفايل", "الملف الشخصي", "حسابي", "صفحتي", "بروفايلي"},
            // search
            {SEARCH, "search", "بحث", "ابحث", "دور"},
            // compose: writing something new, never pressing send
            {COMPOSE, "compose", "newpost", "status", "ستوري", "حالة", "منشور", "بوست"},
            // the chat list: a different place from writing something, and the two must never be each other
            {CHAT, "chat", "chats", "messages", "messenger", "محادثات", "المحادثات", "شات", "الشات",
                    "رسائل", "الرسائل", "دردشة", "الدردشة"}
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
                // a substring inside a longer word is not evidence: «me» inside «menu» made every menu item
                // the profile. A term has to be a whole segment of the id, and at least four letters long.
                else if (latin.length() >= 4 && segmentHit(id, latin)) best = Math.max(best, 80);
                else if (term.length() > 0 && desc.equals(term)) best = Math.max(best, 90);
                else if (term.length() > 0 && label.equals(term)) best = Math.max(best, 85);
                else if (term.length() > 0 && (desc.contains(term) || label.contains(term))) best = Math.max(best, 60);
            }
        }
        if (best > 0 && c.groupIndex >= 0) best += 5;    // a bottom tab is where these usually live
        if (best > 0 && !c.clickable) best -= 30;        // it may be the label of the thing that is pressable
        return Math.max(0, best);
    }

    /** True when the latin term is a whole segment of the view id, never a piece of a longer word. */
    static boolean segmentHit(String id, String latin) {
        if (id == null || latin == null || latin.length() == 0) return false;
        String[] parts = id.split("[^a-z0-9]+");
        for (int i = 0; i < parts.length; i++) if (parts[i].equals(latin)) return true;
        return false;
    }

    /**
     * The single best candidate, or AMBIGUOUS when two cannot be separated. Never the first of a tie.
     * Candidacy is decided by evidence class, not by the blended score: an exact id, description or label
     * qualifies even when the node is not clickable (the gate refuses it later, which is a different
     * decision), while a partial word match has to clear the floor to count at all.
     */
    public static Pick find(List<Cand> nodes, String dest) {
        if (nodes == null || nodes.isEmpty()) return new Pick(null, false, "مفيش حاجة على الشاشة دي تشبه " + name(dest));
        Cand best = null;
        int bestClass = C_NONE, bestScore = 0;
        for (int i = 0; i < nodes.size(); i++) {
            Cand c = nodes.get(i);
            int cls = evidence(c, dest);
            if (!qualifies(cls, score(c, dest))) continue;
            if (best == null || cls < bestClass || (cls == bestClass && score(c, dest) > bestScore)) {
                best = c; bestClass = cls; bestScore = score(c, dest);
            }
        }
        if (best == null) return new Pick(null, false, "مفيش حاجة على الشاشة دي تشبه " + name(dest));
        // every candidate at the top class and score, not just the second one: a tie of three was being
        // settled by comparing the first with the second while the third was still indistinguishable
        List<Cand> top = new ArrayList<Cand>();
        for (int i = 0; i < nodes.size(); i++) {
            Cand c = nodes.get(i);
            if (evidence(c, dest) != bestClass || score(c, dest) != bestScore) continue;
            if (!qualifies(evidence(c, dest), score(c, dest))) continue;
            top.add(c);
        }
        if (top.size() == 1) return new Pick(top.get(0), false, "", bestClass);
        Cand survivor = top.get(0);
        for (int i = 1; i < top.size(); i++) {
            Cand byEvidence = closer(survivor, top.get(i), dest, 1);
            if (byEvidence == null) return new Pick(null, true, AMBIGUOUS, bestClass);
            survivor = byEvidence;
        }
        // and the survivor has to beat every other one: a tie that only looked resolved is still a tie
        for (int i = 0; i < top.size(); i++) {
            if (top.get(i) == survivor) continue;
            if (closer(survivor, top.get(i), dest, 1) == null) return new Pick(null, true, AMBIGUOUS, bestClass);
        }
        return new Pick(survivor, false, "", bestClass);
    }

    /** An exact class always qualifies; a partial one has to clear the floor. */
    static boolean qualifies(int cls, int score) {
        if (cls == C_ID || cls == C_DESC || cls == C_LABEL) return true;
        return cls == C_PARTIAL && score >= MIN;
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
        if (CHAT.equals(dest)) return "المحادثات";
        if (PERSON.equals(dest)) return "الشخص";
        return "الحاجة اللي طلبتها";
    }

    /**
     * The person he named, among the rows on the screen: exact name first, then a row that carries it.
     *
     * <p>Two rows carrying the same name are AMBIGUOUS with the same sentence a tie gets anywhere else - a wrong
     * person in a social app is not a small mistake - and the tie-break order is the one this class already uses.
     */
    public static Pick findNamed(List<Cand> nodes, String name) {
        String want = name == null ? "" : NameSlot.norm(Normalize.of(name)).trim();
        if (nodes == null || nodes.isEmpty() || want.length() == 0) {
            return new Pick(null, false, "مفيش حاجة على الشاشة دي تشبه " + (want.length() == 0 ? "الشخص" : want));
        }
        Cand best = null;
        int bestScore = 0;
        for (int i = 0; i < nodes.size(); i++) {
            int sc = scoreName(nodes.get(i), want);
            if (sc <= bestScore) continue;
            best = nodes.get(i);
            bestScore = sc;
        }
        if (best == null || bestScore < MIN) return new Pick(null, false, "مش لاقي «" + want + "» على الشاشة دي");
        List<Cand> top = new ArrayList<Cand>();
        for (int i = 0; i < nodes.size(); i++) if (scoreName(nodes.get(i), want) == bestScore) top.add(nodes.get(i));
        if (top.size() == 1) return new Pick(top.get(0), false, "", bestScore >= 90 ? C_LABEL : C_PARTIAL);
        Cand survivor = top.get(0);
        for (int i = 1; i < top.size(); i++) {
            if (closer(survivor, top.get(i), PERSON, 4) == null) return new Pick(null, true, AMBIGUOUS, C_LABEL);
            survivor = closer(survivor, top.get(i), PERSON, 4);
        }
        return new Pick(survivor, false, "", C_LABEL);
    }

    /** A name is exact when the whole label or description is it, and partial only as a whole word inside it. */
    static int scoreName(Cand c, String want) {
        if (c == null || want.length() == 0) return 0;
        String label = NameSlot.norm(Normalize.of(c.label));
        String desc = NameSlot.norm(Normalize.of(c.desc));
        if (label.equals(want)) return 95;
        if (desc.equals(want)) return 92;
        if (wordInside(label, want) || wordInside(desc, want)) return 80;
        return 0;
    }

    /** The name as whole words inside a longer label, never a piece of a word: «سيد» is not inside «سيدة». */
    static boolean wordInside(String text, String want) {
        if (text == null || text.length() == 0 || want.length() == 0) return false;
        String padded = " " + text + " ";
        return padded.contains(" " + want + " ");
    }
}
