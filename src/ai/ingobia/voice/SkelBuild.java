package ai.ingobia.voice;

import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the screen in front of him into the compact structure that may leave the phone.
 *
 * This is the only place that reads a screen for a plan, and it hands every node through Skel.Raw, which
 * keeps the text for exactly as long as it takes to compute a type marker and never stores it. The list it
 * returns has no content in it: roles, view ids, cells, flags and markers.
 */
public final class SkelBuild {

    /** Bounded so a long list stays sendable and a plan stays readable. */
    public static final int MAX_NODES = 60;

    private SkelBuild() { }

    /** The structure of the window in front, or an empty skeleton when nothing can be read. */
    public static Skel of(AccessibilityNodeInfo root, int screenW, int screenH) {
        return Skel.of(raws(root), screenW, screenH, MAX_NODES);
    }

    /** Every node worth describing, breadth first, with the content read once and not kept. */
    public static List<Skel.Raw> raws(AccessibilityNodeInfo root) {
        List<Skel.Raw> out = new ArrayList<Skel.Raw>();
        if (root == null) return out;
        List<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 3000 && out.size() < MAX_NODES * 3) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            try {
                android.graphics.Rect r = new android.graphics.Rect();
                n.getBoundsInScreen(r);
                CharSequence t = n.getText();
                CharSequence d = n.getContentDescription();
                String id = n.getViewIdResourceName();
                String cls = n.getClassName() == null ? "" : n.getClassName().toString();
                out.add(new Skel.Raw(cls, id, r.left, r.top, r.width(), r.height(),
                        n.isClickable(), n.isEditable(), n.isScrollable(),
                        t == null ? "" : t.toString(), d == null ? "" : d.toString()));
                int count = n.getChildCount();
                for (int i = 0; i < count; i++) {
                    AccessibilityNodeInfo ch = n.getChild(i);
                    if (ch != null) queue.add(ch);
                }
            } catch (Throwable ignored) { }
        }
        return out;
    }
}
