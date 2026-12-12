package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * One read of the screen, as a value: what was on it, when, and whether the walk finished.
 *
 * A general tap has to know what is under it, and on API 28 there is no screenshot to ask, so the accessibility
 * tree is the only evidence. That makes this class the expensive part of every action, and it is built to be
 * bounded rather than complete: the walk stops at a node ceiling and says so, instead of pretending it saw
 * everything and tapping a control it missed.
 *
 * Pure: no Android types, so the decisions built on it can be tested.
 */
public final class Screen {

    /** A walk that stopped at the ceiling is not a full screen, and nothing may be concluded from absence. */
    public static final int MAX_NODES = 400;
    public static final int MAX_DEPTH = 12;

    public static final class Node {
        public final String id, text, desc, cls;
        public final int left, top, right, bottom;
        public final boolean clickable, editable, enabled, visible, password;

        public Node(String id, String text, String desc, String cls, int left, int top, int right, int bottom,
                    boolean clickable, boolean editable, boolean enabled, boolean visible, boolean password) {
            this.id = id == null ? "" : id;
            this.text = text == null ? "" : text;
            this.desc = desc == null ? "" : desc;
            this.cls = cls == null ? "" : cls;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.clickable = clickable;
            this.editable = editable;
            this.enabled = enabled;
            this.visible = visible;
            this.password = password;
        }

        public int width() { return Math.max(0, right - left); }
        public int height() { return Math.max(0, bottom - top); }
        public int cx() { return left + width() / 2; }
        public int cy() { return top + height() / 2; }

        /** The words a person would read on it: the text, else the description. */
        public String label() { return text.length() > 0 ? text : desc; }

        public boolean contains(int x, int y) {
            return x >= left && x <= right && y >= top && y <= bottom;
        }

        /** The same control, as far as a second read can tell: same identity and same place. */
        public boolean sameAs(Node o) {
            if (o == null) return false;
            return id.equals(o.id) && text.equals(o.text) && cls.equals(o.cls)
                    && left == o.left && top == o.top && right == o.right && bottom == o.bottom;
        }
    }

    public final String pkg;
    public final int width, height;
    public final long at;
    public final List<Node> nodes;
    /** True when the walk finished inside its ceilings. False means "I did not see all of it". */
    public final boolean complete;

    private Screen(String pkg, int width, int height, long at, List<Node> nodes, boolean complete) {
        this.pkg = pkg == null ? "" : pkg;
        this.width = width;
        this.height = height;
        this.at = at;
        this.nodes = nodes == null ? new ArrayList<Node>() : nodes;
        this.complete = complete;
    }

    public static Screen of(String pkg, int width, int height, long at, List<Node> nodes, boolean complete) {
        return new Screen(pkg, width, height, at, nodes, complete);
    }

    public static Screen empty(String pkg, long at) {
        return new Screen(pkg, 0, 0, at, new ArrayList<Node>(), false);
    }

    public int count() { return nodes.size(); }

    /** The first node whose view id ends with this id, which is how WhatsApp's ids are addressed. */
    public Node byId(String wanted) {
        if (wanted == null || wanted.length() == 0) return null;
        String w = wanted.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < nodes.size(); i++) {
            String id = nodes.get(i).id.toLowerCase(java.util.Locale.ROOT);
            if (id.equals(w) || id.endsWith(":id/" + w) || id.endsWith("/" + w)) return nodes.get(i);
        }
        return null;
    }

    /** The first visible node whose label contains this text, exactly or as a whole word. */
    public Node byText(String wanted) {
        if (wanted == null || wanted.trim().length() == 0) return null;
        String w = wanted.trim();
        for (int i = 0; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            if (n.label().equals(w)) return n;
        }
        for (int i = 0; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            if (n.label().indexOf(w) >= 0) return n;
        }
        return null;
    }

    /** The smallest node containing a point: what a tap at that place would actually land on. */
    public Node at(int x, int y) {
        Node best = null;
        long bestArea = Long.MAX_VALUE;
        for (int i = 0; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            if (!n.visible || !n.contains(x, y)) continue;
            long area = (long) n.width() * (long) n.height();
            if (area > 0 && area < bestArea) {
                bestArea = area;
                best = n;
            }
        }
        return best;
    }

    /** The first editable field, which is where typing goes when the plan did not name one. */
    public Node firstEditable() {
        for (int i = 0; i < nodes.size(); i++) if (nodes.get(i).editable) return nodes.get(i);
        return null;
    }

    /**
     * Two reads agree: the same package, the same number of nodes, and every node in the same place with the
     * same words. A screen that fails this is moving, and a tap on a moving screen is a guess.
     */
    public boolean settledWith(Screen other) {
        if (other == null) return false;
        if (!pkg.equals(other.pkg)) return false;
        if (nodes.size() != other.nodes.size()) return false;
        for (int i = 0; i < nodes.size(); i++) if (!nodes.get(i).sameAs(other.nodes.get(i))) return false;
        return true;
    }

    /** A stable identity for the screen, for the log and for a cache key: no text, only shape. */
    public String signature() {
        StringBuilder b = new StringBuilder();
        b.append(pkg).append('|').append(nodes.size()).append('|');
        for (int i = 0; i < nodes.size() && i < 12; i++) {
            Node n = nodes.get(i);
            b.append(Skel.role(n.cls)).append(Skel.cell(n.left, n.top, width, height)).append(',');
        }
        return b.toString();
    }
}
