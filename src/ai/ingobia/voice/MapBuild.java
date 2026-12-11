package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns one captured screen into a map entry: the package, the signature, and the actionable nodes. The
 * per-node labels it learns at runtime are capped and dated, so the file cannot grow without limit on his
 * phone, and an old label is dropped rather than kept forever.
 */
public final class MapBuild {

    private MapBuild() { }

    /** How many learned labels one screen may carry, and how long a learned label stays usable. */
    public static final int MAX_LABELS_PER_SCREEN = 40;
    public static final long LABEL_TTL_MS = 30L * 24 * 60 * 60 * 1000;

    /** One captured node, as the accessibility tree reports it. */
    public static final class Captured {
        public final String label;
        public final String id;
        public final String kind;   // CLICK, EDIT, BACK
        public Captured(String label, String id, String kind) {
            this.label = label == null ? "" : label;
            this.id = id == null ? "" : id;
            this.kind = kind == null ? "CLICK" : kind;
        }
    }

    /** The screen built from a capture, or null when the capture has nothing usable. */
    public static AppMap.Screen screen(String pkg, String title, List<Captured> captured) {
        if (pkg == null || pkg.length() == 0) return null;
        List<AppMap.Node> nodes = new ArrayList<AppMap.Node>();
        for (int i = 0; i < captured.size() && nodes.size() < MAX_LABELS_PER_SCREEN; i++) {
            Captured c = captured.get(i);
            if (c.label.length() == 0 && c.id.length() == 0) continue;
            nodes.add(new AppMap.Node(c.label, c.id, c.kind, ""));
        }
        if (nodes.isEmpty()) return null;
        String sig = Signature.of(pkg, Signature.anchors(nodes));
        AppMap.Screen s = new AppMap.Screen(pkg, sig, title == null ? "" : title);
        for (int i = 0; i < nodes.size(); i++) s.add(nodes.get(i));
        return s;
    }

    /** True when a learned label is still fresh enough to be used for a decision. */
    public static boolean fresh(long learnedAt, long now) {
        return learnedAt > 0 && now - learnedAt <= LABEL_TTL_MS;
    }
}
