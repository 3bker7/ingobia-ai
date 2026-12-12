package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * A screen as structure, not as content: the roles of the nodes on it, their view-id names, where they
 * sit on a coarse grid, whether they can be tapped, and a type marker instead of any text.
 *
 * This is what may leave the phone when a model has to plan inside an app the app has never seen. The
 * text of a screen is his: his messages, his contacts, his numbers. A marker says "a short word was
 * here" and nothing about which word, so a plan can be made and checked without the words travelling.
 */
public final class Skel {

    /** How many cells the screen is cut into, so a plan does not depend on the phone's resolution. */
    public static final int COLS = 6, ROWS = 10;

    /** What a walker reads off one node, content included. It is reduced before anything is kept. */
    public static final class Raw {
        public final String role, id, text, desc;
        public final int x, y, w, h;
        public final boolean clickable, editable, scrollable;
        public Raw(String role, String id, int x, int y, int w, int h, boolean clickable, boolean editable,
                   boolean scrollable, String text, String desc) {
            this.role = role == null ? "" : role;
            this.id = id == null ? "" : id;
            this.x = x; this.y = y; this.w = w; this.h = h;
            this.clickable = clickable; this.editable = editable; this.scrollable = scrollable;
            this.text = text; this.desc = desc;
        }
    }

    /** One node, with no content in it at all. */
    public static final class Node {
        public final String role, id, cell, marker;
        public final boolean clickable, editable, scrollable;
        Node(String role, String id, String cell, String marker, boolean clickable, boolean editable, boolean scrollable) {
            this.role = role; this.id = id; this.cell = cell; this.marker = marker;
            this.clickable = clickable; this.editable = editable; this.scrollable = scrollable;
        }
        String line() {
            StringBuilder sb = new StringBuilder();
            sb.append(role).append('|').append(id).append('|').append(cell).append('|')
              .append(clickable ? 'c' : '-').append(editable ? 'e' : '-').append(scrollable ? 's' : '-')
              .append('|').append(marker);
            return sb.toString();
        }
    }

    public final List<Node> nodes = new ArrayList<Node>();

    private Skel() { }

    /** The nodes worth keeping, in the order they were walked, bounded so a long list stays sendable. */
    public static Skel of(List<Raw> raws, int screenW, int screenH, int max) {
        Skel s = new Skel();
        if (raws == null) return s;
        for (int i = 0; i < raws.size() && s.nodes.size() < max; i++) {
            Raw r = raws.get(i);
            if (r == null) continue;
            String role = role(r.role);
            String id = idTail(r.id);
            String marker = marker(r.text, r.desc);
            // a node with nothing to say about structure is noise, and noise in a plan is a wrong tap
            if (role.equals("unknown") && id.length() == 0 && !r.clickable && !r.editable && marker.length() == 0) continue;
            s.nodes.add(new Node(role, id, cell(r.x, r.y, screenW, screenH), marker,
                    r.clickable, r.editable, r.scrollable));
        }
        return s;
    }

    /** The class name as one of a small set of roles, so a plan does not depend on a vendor's naming. */
    static String role(String cls) {
        String c = cls == null ? "" : cls;
        if (c.length() == 0) return "unknown";
        String low = c.toLowerCase(java.util.Locale.ROOT);
        if (low.endsWith("button")) return "button";
        if (low.endsWith("edittext")) return "field";
        if (low.endsWith("imageview") || low.endsWith("imagebutton")) return "image";
        if (low.endsWith("checkbox") || low.endsWith("switch") || low.endsWith("togglebutton")) return "switch";
        if (low.endsWith("textview")) return "text";
        if (low.endsWith("listview") || low.endsWith("recyclerview") || low.endsWith("gridview")) return "list";
        if (low.endsWith("scrollview")) return "scroll";
        if (low.endsWith("viewgroup") || low.endsWith("layout") || low.endsWith("framelayout")
                || low.endsWith("linearlayout") || low.endsWith("relativelayout")) return "group";
        return "unknown";
    }

    /** The last part of a view id, which is the part a vendor keeps stable; "" when there is none. */
    static String idTail(String id) {
        if (id == null) return "";
        int slash = id.lastIndexOf('/');
        String t = slash >= 0 ? id.substring(slash + 1) : id;
        // an id that is only digits is generated per run and cannot be planned against
        boolean anyLetter = false;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || ch == '_') { anyLetter = true; break; }
        }
        return anyLetter ? t : "";
    }

    /**
     * A type marker instead of the text: how long it is, and whether it is only digits. Two different
     * words of the same length look the same here, which is the point - the content never survives.
     */
    static String marker(String text, String desc) {
        String t = text != null && text.length() > 0 ? text : desc;
        if (t == null || t.trim().length() == 0) return "";
        String s = t.trim();
        boolean digits = true;
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == ' ') continue;
            n++;
            boolean arabicDigit = ch >= '\u0660' && ch <= '\u0669';
            if (!((ch >= '0' && ch <= '9') || arabicDigit)) digits = false;
        }
        if (digits && n > 0) return "num";
        if (n <= 3) return "tiny";
        if (n <= 10) return "word";
        if (n <= 30) return "line";
        return "para";
    }

    /** The coarse grid cell, so the same button on another resolution lands in the same cell. */
    static String cell(int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return "0,0";
        int cx = (int) Math.floor(x * (double) COLS / w);
        int cy = (int) Math.floor(y * (double) ROWS / h);
        if (cx < 0) cx = 0; if (cx >= COLS) cx = COLS - 1;
        if (cy < 0) cy = 0; if (cy >= ROWS) cy = ROWS - 1;
        return cx + "," + cy;
    }

    /** The whole screen in one text, one node per line. Nothing here came from the content of the screen. */
    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < nodes.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(nodes.get(i).line());
        }
        return sb.toString();
    }

    /** A short stable hash, so a plan can carry an expectation without carrying the screen. */
    public String digest() {
        return hash(encode());
    }

    static String hash(String s) {
        long h = 1469598103934665603L;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 1099511628211L;
        }
        String hex = Long.toHexString(h);
        return hex.length() > 12 ? hex.substring(hex.length() - 12) : hex;
    }

    /** True when a node with this id tail is on the screen. */
    public boolean hasId(String id) {
        if (id == null || id.length() == 0) return false;
        for (int i = 0; i < nodes.size(); i++) if (id.equals(nodes.get(i).id)) return true;
        return false;
    }

    /** True when a node with this role is on the screen. */
    public boolean hasRole(String role) {
        for (int i = 0; i < nodes.size(); i++) if (nodes.get(i).role.equals(role)) return true;
        return false;
    }

    /** True when nothing at all was read, which is not the same as a screen with nothing on it. */
    public boolean empty() { return nodes.isEmpty(); }
}
