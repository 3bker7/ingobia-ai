package ai.ingobia.voice;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The Android side of Screen and Touch: one bounded read of the live tree, and one gesture with an honest answer
 * about whether it ran.
 *
 * <p>Two rules are the whole reason this class exists rather than the calls being inlined where they are needed:
 * a walk that hit its ceiling comes back marked incomplete, so nobody concludes "the button is not there" from a
 * look that stopped early; and a gesture that the system refused or never answered comes back refused or timed
 * out, never as success, because the callback is asynchronous and silence is not agreement.
 */
public final class Live {

    /** How long to wait for the gesture callback before calling it a timeout. */
    public static final long GESTURE_TIMEOUT_MS = 3000L;

    private Live() { }

    /**
     * The whole read: one breadth-first pass with the ceilings in {@link Screen}, carrying the incomplete flag
     * faithfully. Depth is tracked with the node, not guessed afterwards.
     */
    public static Screen read(AccessibilityService svc, String expectedPkg) {
        if (svc == null) return null;
        AccessibilityNodeInfo root;
        try { root = svc.getRootInActiveWindow(); } catch (Throwable t) { return null; }
        if (root == null) return null;
        long at = SystemClock.uptimeMillis();
        List<Screen.Node> nodes = new ArrayList<Screen.Node>();
        ArrayDeque<Object[]> q = new ArrayDeque<Object[]>();
        q.add(new Object[]{root, Integer.valueOf(0)});
        boolean complete = true;
        while (!q.isEmpty()) {
            Object[] item = q.poll();
            AccessibilityNodeInfo n = (AccessibilityNodeInfo) item[0];
            int depth = ((Integer) item[1]).intValue();
            if (nodes.size() >= Screen.MAX_NODES || depth > Screen.MAX_DEPTH) { complete = false; break; }
            nodes.add(node(n));
            int kids = 0;
            try { kids = n.getChildCount(); } catch (Throwable ignored) { }
            for (int i = 0; i < kids; i++) {
                AccessibilityNodeInfo c = null;
                try { c = n.getChild(i); } catch (Throwable ignored) { }
                if (c != null) q.add(new Object[]{c, Integer.valueOf(depth + 1)});
            }
        }
        // the package is read from the screen, never taken from the caller: a caller that names the app it expects
        // gets that expectation checked against the app in front, and a different app is a refused read rather than
        // a tree labelled with the name the caller hoped for
        String pkg = foreground(svc, root);
        if (expectedPkg != null && !expectedPkg.equals(pkg)) {
            try { root.recycle(); } catch (Throwable ignored) { }
            return null;
        }
        try { root.recycle(); } catch (Throwable ignored) { }
        return Screen.of(pkg, 0, 0, at, nodes, complete);
    }

    /** The package in front, read from the window that is actually there. Empty when it cannot be read. */
    public static String foreground(AccessibilityService svc) {
        if (svc == null) return "";
        AccessibilityNodeInfo root;
        try { root = svc.getRootInActiveWindow(); } catch (Throwable t) { return ""; }
        String pkg = foreground(svc, root);
        try { root.recycle(); } catch (Throwable ignored) { }
        return pkg;
    }

    static String foreground(AccessibilityService svc, AccessibilityNodeInfo root) {
        if (root == null) return "";
        try {
            CharSequence p = root.getPackageName();
            return p == null ? "" : p.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    static Screen.Node node(AccessibilityNodeInfo n) {
        String text = str(n, 0), desc = str(n, 1), id = str(n, 2), cls = str(n, 3);
        Rect r = new Rect();
        try { n.getBoundsInScreen(r); } catch (Throwable ignored) { }
        boolean clickable = false, editable = false, visible = false, enabled = false;
        try { clickable = n.isClickable(); } catch (Throwable ignored) { }
        try { editable = n.isEditable(); } catch (Throwable ignored) { }
        try { visible = n.isVisibleToUser(); } catch (Throwable ignored) { }
        try { enabled = n.isEnabled(); } catch (Throwable ignored) { }
        boolean password = false;
        try { password = n.isPassword(); } catch (Throwable ignored) { }
        return new Screen.Node(id, text, desc, cls, r.left, r.top, r.right, r.bottom,
                clickable, editable, enabled, visible, password);
    }

    private static String str(AccessibilityNodeInfo n, int which) {
        try {
            CharSequence c = which == 0 ? n.getText() : which == 1 ? n.getContentDescription()
                    : which == 2 ? n.getViewIdResourceName() : n.getClassName();
            return c == null ? "" : c.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** What a gesture actually did, in the only four answers there are. */
    public interface Done {
        void done(int result);
    }

    /**
     * Dispatch a tap at a point and answer honestly: {@link Touch#RAN} only when the system said it completed,
     * {@link Touch#CANCELLED} when it said it cancelled, {@link Touch#REFUSED} when it would not take the
     * gesture at all, and {@link Touch#TIMEOUT} when the callback never came.
     */
    public static void tap(final AccessibilityService svc, final String expectedPkg, final int x, final int y,
                           final Done done) {
        if (svc == null || Build.VERSION.SDK_INT < 24) { done.done(Touch.NO_SERVICE); return; }
        // a gesture goes to whatever is in front, so the app in front has to be the one the caller named before a
        // single point is dispatched: a tap that lands in another app is not a slow tap, it is a wrong one
        if (expectedPkg != null && !expectedPkg.equals(foreground(svc))) { done.done(Touch.REFUSED); return; }
        final Handler h = new Handler(Looper.getMainLooper());
        final boolean[] settled = new boolean[]{false};
        final Runnable timeout = new Runnable() {
            public void run() {
                synchronized (settled) {
                    if (settled[0]) return;
                    settled[0] = true;
                }
                done.done(Touch.TIMEOUT);
            }
        };
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(new GestureDescription.StrokeDescription(p, 0, Touch.TAP_MS));
        boolean sent;
        try {
            sent = svc.dispatchGesture(b.build(), new AccessibilityService.GestureResultCallback() {
                @Override public void onCompleted(GestureDescription g) { settle(settled, done, Touch.RAN); }
                @Override public void onCancelled(GestureDescription g) { settle(settled, done, Touch.CANCELLED); }
            }, h);
        } catch (Throwable t) {
            sent = false;
        }
        if (!sent) { settle(settled, done, Touch.REFUSED); return; }
        h.postDelayed(timeout, GESTURE_TIMEOUT_MS);
    }

    private static void settle(boolean[] settled, Done done, int result) {
        synchronized (settled) {
            if (settled[0]) return;
            settled[0] = true;
        }
        done.done(result);
    }

    /** The cheap first attempt on a real button: one binder call, and its own boolean is the answer. */
    /**
     * Put text into a field, through the accessibility action, so no keyboard is involved and nothing is pasted
     * from anywhere else.
     */
    public static int type(AccessibilityService svc, Screen.Node target, String text) {
        if (svc == null || target == null || text == null) return Touch.NO_TARGET;
        AccessibilityNodeInfo root;
        try { root = svc.getRootInActiveWindow(); } catch (Throwable t) { return Touch.NO_SCREEN; }
        if (root == null) return Touch.NO_SCREEN;
        try {
            java.util.List<AccessibilityNodeInfo> found = target.id.length() == 0 ? null
                    : root.findAccessibilityNodeInfosByViewId(target.id);
            if (found == null || found.isEmpty()) return Touch.NO_TARGET;
            for (int i = 0; i < found.size(); i++) {
                AccessibilityNodeInfo n = found.get(i);
                android.os.Bundle args = new android.os.Bundle();
                args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
                if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return Touch.OK;
            }
            return Touch.NO_TARGET;
        } catch (Throwable t) {
            return Touch.NO_TARGET;
        } finally {
            try { root.recycle(); } catch (Throwable ignored) { }
        }
    }

    public static int click(AccessibilityService svc, Screen.Node target) {
        if (svc == null) return Touch.NO_SERVICE;
        if (target == null) return Touch.NO_TARGET;
        AccessibilityNodeInfo root;
        try { root = svc.getRootInActiveWindow(); } catch (Throwable t) { return Touch.NO_SCREEN; }
        if (root == null) return Touch.NO_SCREEN;
        try {
            List<AccessibilityNodeInfo> found = target.id.length() == 0 ? null
                    : root.findAccessibilityNodeInfosByViewId(target.id);
            if (found != null) {
                for (int i = 0; i < found.size(); i++) {
                    if (found.get(i).performAction(AccessibilityNodeInfo.ACTION_CLICK)) return Touch.OK;
                }
            }
            return Touch.NO_TARGET;
        } catch (Throwable t) {
            return Touch.NO_TARGET;
        } finally {
            try { root.recycle(); } catch (Throwable ignored) { }
        }
    }
}
