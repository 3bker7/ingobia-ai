package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Choosing the control a step names, by five rules that each close one way the old matcher went wrong.
 *
 * The old matcher merged the element's own text, its description and its id into one string, walked the tree and
 * took the first thing that matched, clickable or not, with no notion of how sure it was. On a screen with two
 * «إرسال» labels that is a coin toss, and a coin toss that presses is how a message goes to the wrong person.
 *
 * The rules, in the order they apply:
 *
 *   1. the element's own text is stronger evidence than its description, and they are never merged: a label whose
 *      description happens to contain the word is not the label.
 *   2. only something that can be pressed is a candidate. A match on a label that cannot be pressed is not a match;
 *      the pressable thing above it is a different element and has to win on its own evidence.
 *   3. the view id is a second, stable key: it survives a text change and an app update, so an exact id match
 *      counts even when the text is empty.
 *   4. one normaliser for the sentence and for the screen, so a comparison never fails because the two sides were
 *      cleaned differently.
 *   5. a confidence is computed, and then it is allowed to refuse: two candidates within a hair of each other are
 *      a question with two options, never a silent pick.
 */
public final class Match {

    /** What the screen offers about one element. No Android types: this is the part that can be tested. */
    public static final class Node {
        public final String text;
        public final String desc;
        public final String viewId;
        public final boolean clickable;
        public final Object tag;        // the caller's own handle, so it can map the answer back

        public Node(String text, String desc, String viewId, boolean clickable, Object tag) {
            this.text = text == null ? "" : text;
            this.desc = desc == null ? "" : desc;
            this.viewId = viewId == null ? "" : viewId;
            this.clickable = clickable;
            this.tag = tag;
        }

        @Override public String toString() {
            String label = text.length() > 0 ? text : desc;
            return label.length() > 0 ? label : viewId;
        }
    }

    /** The answer: one element, or two to ask him about, or nothing. */
    public static final class Pick {
        public final Node one;          // the winner, or null
        public final Node a;            // the two sides of a tie, when there is one
        public final Node b;
        public final int score;
        public final String why;        // which rule produced it, for the log line

        Pick(Node one, Node a, Node b, int score, String why) {
            this.one = one;
            this.a = a;
            this.b = b;
            this.score = score;
            this.why = why == null ? "" : why;
        }

        public boolean found() { return one != null; }

        public boolean tie() { return a != null && b != null; }

        /** The question, when two things could be the one he meant. */
        public String ask() {
            if (!tie()) {
                return "";
            }
            return "فيه اتنين «" + a + "» و«" + b + "». أنهي واحد؟";
        }
    }

    /** Scores, so the ordering is a decision and not a side effect of the walk order. */
    public static final int TEXT_EXACT = 100;
    static final int ID_EXACT = 90;
    static final int TEXT_CONTAINS = 70;
    static final int DESC_EXACT = 60;
    static final int TEXT_NEAR = 50;
    static final int DESC_CONTAINS = 40;
    /** Two candidates closer than this are a question. */
    public static final int TIE_MARGIN = 10;

    private Match() {
    }

    /** One candidate's score against what the step wants. Zero means it is not a candidate at all. */
    public static int score(Node n, String want) {
        if (n == null || !n.clickable) {
            return 0;       // rule 2: if it cannot be pressed it is not the control
        }
        String w = ArabicText.normText(want);
        if (w.length() == 0) {
            return 0;
        }
        String text = ArabicText.normText(n.text);
        String desc = ArabicText.normText(n.desc);
        String id = n.viewId;
        int slash = id.lastIndexOf('/');
        String idTail = slash >= 0 ? id.substring(slash + 1) : id;
        // rule 1 and 3: the element's own text first, then its id, then its description. Never a merged string.
        if (text.length() > 0 && text.equals(w)) {
            return TEXT_EXACT;
        }
        if (idTail.length() > 0 && ArabicText.normText(idTail).equals(w)) {
            return ID_EXACT;
        }
        if (text.length() > 0 && text.contains(w)) {
            return TEXT_CONTAINS;
        }
        if (text.length() > 0 && ArabicText.near(text, w)) {
            return TEXT_NEAR;
        }
        if (desc.length() > 0 && desc.equals(w)) {
            return DESC_EXACT;
        }
        if (desc.length() > 0 && desc.contains(w)) {
            return DESC_CONTAINS;
        }
        return 0;
    }

    /**
     * The winner, or a question. Two candidates inside the tie margin are never resolved by walk order: the one
     * that came first in the tree is not more likely to be the one he meant.
     */
    public static Pick pick(List<Node> nodes, String want) {
        if (nodes == null || nodes.isEmpty()) {
            return new Pick(null, null, null, 0, "لا حاجة على الشاشة");
        }
        int best = 0;
        List<Node> top = new ArrayList<Node>();
        for (Node n : nodes) {
            int s = score(n, want);
            if (s == 0) {
                continue;
            }
            if (s > best) {
                best = s;
                top.clear();
                top.add(n);
            } else if (s == best) {
                top.add(n);
            }
        }
        if (top.isEmpty()) {
            return new Pick(null, null, null, 0, "مفيش حاجة اسمها «" + want + "»");
        }
        if (top.size() == 1) {
            return new Pick(top.get(0), null, null, best, "وحده بـ" + best);
        }
        // two or more at the same score, or the runner-up within the margin: ask
        Node a = top.get(0);
        Node b = top.get(1);
        for (int i = 1; i < top.size(); i++) {
            if (same(a, top.get(i))) {
                continue;
            }
            b = top.get(i);
            break;
        }
        if (same(a, b)) {
            return new Pick(a, null, null, best, "التكرار هو نفس العنصر");
        }
        return new Pick(null, a, b, best, "اتنين بنفس الدرجة " + best);
    }

    private static boolean same(Node a, Node b) {
        return a == b || (a.text.equals(b.text) && a.viewId.equals(b.viewId) && a.desc.equals(b.desc));
    }
}
