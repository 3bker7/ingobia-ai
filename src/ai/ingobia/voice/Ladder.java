package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * How a recorded step finds its element again: identity first, coordinates last, and never a press it cannot justify.
 *
 * <p>Ahmed and the review, 16 December: the ladder is `viewId` → the words on it (`text` / `content-desc`) → its place in
 * the tree → coordinates. Coordinates are relative to the screen and carry the orientation they were recorded in. **No
 * press on a path or on coordinates without checking the element is the same kind** - same `className`, same
 * `clickable`, same `editable`. If it is not sure, it stops and says so; an unverified press is worse than a stop.
 */
public final class Ladder {

    /** What was recorded for the element. */
    public static final class Want {
        public String viewId = "", text = "", cls = "";
        public boolean clickable, editable;
        public int path = -1;          // its place in the tree when it was recorded
        public double rx = -1, ry = -1; // relative coordinates, 0..1, -1 when unknown
        public String orientation = ""; // portrait / landscape when it was recorded

        public Want viewId(String v) { this.viewId = v; return this; }
        public Want text(String t) { this.text = t; return this; }
        public Want cls(String c) { this.cls = c; return this; }
        public Want clickable(boolean b) { this.clickable = b; return this; }
        public Want editable(boolean b) { this.editable = b; return this; }
        public Want path(int p) { this.path = p; return this; }
        public Want at(double x, double y) { this.rx = x; this.ry = y; return this; }
        public Want orientation(String o) { this.orientation = o; return this; }
    }

    /** One element on the screen now. */
    public static final class Node {
        public final String viewId, text, cls;
        public final boolean clickable, editable;
        public final int path;
        public double rx = -1, ry = -1;
        public Node(String viewId, String text, String cls, boolean clickable, boolean editable, int path) {
            this.viewId = viewId == null ? "" : viewId;
            this.text = text == null ? "" : text;
            this.cls = cls == null ? "" : cls;
            this.clickable = clickable; this.editable = editable; this.path = path;
        }
    }

    /** The answer: the element to press and how it was found, or the reason it will not press anything. */
    public static final class Pick {
        public final String how;     // viewId, نص, ترتيب, إحداثيات, or "" when it refuses
        public final Node node;
        public final String why;     // the real reason when it refuses
        Pick(String how, Node node, String why) { this.how = how; this.node = node; this.why = why; }
        public boolean ok() { return node != null; }
        public String toString() { return ok() ? how + " «" + node.text + "»" : why; }
    }

    private Ladder() { }

    /**
     * Find it. The first rung that matches and is the same kind wins; a rung that matches but is a different kind is
     * refused, not tried again lower down - a button that became a text field is not the button that was recorded.
     */
    public static Pick find(Want want, List<Node> nodes) {
        if (want == null) return new Pick("", null, "الخطوة مفيهاش حاجة أدور عليها");
        if (nodes == null || nodes.isEmpty()) return new Pick("", null, "الشاشة فاضية — مفيش حاجة أدوس عليها");
        if (want.viewId != null && want.viewId.length() > 0) {
            for (int i = 0; i < nodes.size(); i++) {
                if (want.viewId.equals(nodes.get(i).viewId)) return same(want, nodes.get(i), "viewId");
            }
        }
        if (want.text != null && want.text.length() > 0) {
            for (int i = 0; i < nodes.size(); i++) {
                if (want.text.equals(nodes.get(i).text)) return same(want, nodes.get(i), "نص");
            }
        }
        if (want.path >= 0) {
            for (int i = 0; i < nodes.size(); i++) {
                if (nodes.get(i).path == want.path) return same(want, nodes.get(i), "ترتيب");
            }
        }
        // coordinates: only as a hint, and only when the element under them is the same kind
        if (want.rx >= 0 && want.ry >= 0) {
            Node nearest = nearest(nodes, want);
            if (nearest != null) return same(want, nearest, "إحداثيات");
            return new Pick("", null, "مفيش عنصر في المكان اللي اتسجل، ومش هدوس على الفراغ");
        }
        return new Pick("", null, "مش لاقي «" + (want.text == null ? "" : want.text) + "» على الشاشة دي");
    }

    /** The same element, or a refusal that says which kind changed. */
    static Pick same(Want want, Node node, String how) {
        if (want.cls != null && want.cls.length() > 0 && node.cls.length() > 0 && !want.cls.equals(node.cls)) {
            return new Pick("", null, "العنصر اللي في المكان ده نوعه اتغير («" + node.cls + "» مش «" + want.cls + "»)، ومش هدوس عليه");
        }
        if (want.clickable && !node.clickable) {
            return new Pick("", null, "العنصر بقى مش بيتداس عليه، ومش هدوس عليه");
        }
        if (want.editable && !node.editable) {
            return new Pick("", null, "الخانة بقت مش خانة كتابة، ومش هكتب فيها");
        }
        return new Pick(how, node, "");
    }

    /** The closest element to the recorded point, within a small distance, or null. */
    static Node nearest(List<Node> nodes, Want want) {
        Node best = null;
        double bestD = 0.08;    // an eighth of the screen: beyond that the layout moved, and it is not the same place
        for (int i = 0; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            if (n.rx < 0 || n.ry < 0) continue;
            double d = Math.hypot(n.rx - want.rx, n.ry - want.ry);
            if (d < bestD) { bestD = d; best = n; }
        }
        return best;
    }
}
