package ai.ingobia.voice;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The device-side numbers that cannot be measured off the phone: what it costs to read the screen, and what it
 * costs to make the phone act.
 *
 * <p>Run by an intent extra from the home screen, because that is the only way to reach a running
 * accessibility service from adb without a second app: {@code am start -n ai.ingobia.voice/.Home --es measure all}.
 * Every line it prints starts with {@link #TAG} so a workflow can grep it and fail if it is missing.
 */
public final class Measure {

    public static final String TAG = "INGOBIA-MEASURE";

    private Measure() { }

    /** Read the screen the way the app does, count what came back, and time it. */
    public static void tree(AccessibilityService svc, int runs) {
        if (svc == null) { Log.i(TAG, "tree: no accessibility service"); return; }
        List<Long> ms = new ArrayList<Long>();
        int nodes = 0;
        for (int i = 0; i < runs; i++) {
            long t0 = SystemClock.uptimeMillis();
            try {
                AccessibilityNodeInfo root = svc.getRootInActiveWindow();
                nodes = walk(root);
                if (root != null) root.recycle();
            } catch (Throwable t) {
                Log.i(TAG, "tree: threw " + t.getClass().getSimpleName());
            }
            ms.add(Long.valueOf(SystemClock.uptimeMillis() - t0));
        }
        Log.i(TAG, "tree runs=" + runs + " nodes=" + nodes + " p50=" + pct(ms, 50) + "ms p95=" + pct(ms, 95)
                + "ms max=" + pct(ms, 100) + "ms");
    }

    /** One breadth-first pass, reading the properties the app actually reads, with no filtering. */
    static int walk(AccessibilityNodeInfo root) {
        if (root == null) return 0;
        int count = 0;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        while (!q.isEmpty() && count < Screen.MAX_NODES) {
            AccessibilityNodeInfo n = q.poll();
            count++;
            // these are the reads a decision needs: what it says, what it is called, where it is, can it be hit
            n.getText();
            n.getContentDescription();
            n.getViewIdResourceName();
            n.isClickable();
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            int kids = n.getChildCount();
            for (int i = 0; i < kids; i++) {
                AccessibilityNodeInfo c = n.getChild(i);
                if (c != null) q.add(c);
            }
        }
        return count;
    }

    /** What it costs the phone to act: dispatch a tap and wait for the callback that says it happened. */
    public static void gesture(AccessibilityService svc, final int runs) {
        if (svc == null) { Log.i(TAG, "gesture: no accessibility service"); return; }
        if (Build.VERSION.SDK_INT < 24) { Log.i(TAG, "gesture: not available below API 24"); return; }
        boolean allowed = false;
        try {
            allowed = (svc.getServiceInfo().getCapabilities()
                    & android.accessibilityservice.AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES) != 0;
        } catch (Throwable ignored) { }
        final boolean canGesture = allowed;
        final Handler h = new Handler(Looper.getMainLooper());
        final List<Long> ms = Collections.synchronizedList(new ArrayList<Long>());
        final int[] done = new int[]{0};
        final int[] failed = new int[]{0};
        for (int i = 0; i < runs; i++) {
            final long t0 = SystemClock.uptimeMillis();
            Path p = new Path();
            // the middle of the screen, not a corner: a corner is the status bar, and a gesture there is refused
            // or cancelled by the system rather than delivered, which is what the first run measured
            android.util.DisplayMetrics dm = svc.getResources().getDisplayMetrics();
            p.moveTo(dm.widthPixels / 2f, dm.heightPixels / 2f);
            GestureDescription.Builder b = new GestureDescription.Builder();
            b.addStroke(new GestureDescription.StrokeDescription(p, 0, 40));
            boolean sent;
            try {
                sent = svc.dispatchGesture(b.build(), new AccessibilityService.GestureResultCallback() {
                    @Override public void onCompleted(GestureDescription g) {
                        ms.add(Long.valueOf(SystemClock.uptimeMillis() - t0));
                        done[0]++;
                    }
                    @Override public void onCancelled(GestureDescription g) {
                        failed[0]++;
                        done[0]++;
                    }
                }, h);
            } catch (Throwable t) {
                sent = false;
            }
            if (!sent) { failed[0]++; done[0]++; }
            try { Thread.sleep(300); } catch (InterruptedException ignored) { }
        }
        int unanswered = runs - ms.size() - failed[0];
        if (unanswered < 0) unanswered = 0;
        Log.i(TAG, "gesture runs=" + runs + " cancelled=" + failed[0] + " answered=" + ms.size()
                + " unanswered=" + unanswered + " canPerformGestures=" + canGesture + " p50=" + pct(ms, 50)
                + "ms p95=" + pct(ms, 95) + "ms max=" + pct(ms, 100) + "ms");
    }

    /** The app-index slice: how long the package manager takes to answer before any decision can use it. */
    public static void apps(android.content.Context c) {
        if (c == null) return;
        long t0 = SystemClock.uptimeMillis();
        int n = 0;
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_MAIN);
            i.addCategory(android.content.Intent.CATEGORY_LAUNCHER);
            List<android.content.pm.ResolveInfo> all = pm.queryIntentActivities(i, 0);
            n = all == null ? 0 : all.size();
            if (all != null) for (int k = 0; k < all.size(); k++) all.get(k).loadLabel(pm);
        } catch (Throwable t) {
            Log.i(TAG, "apps: threw " + t.getClass().getSimpleName());
        }
        Log.i(TAG, "apps count=" + n + " took=" + (SystemClock.uptimeMillis() - t0) + "ms");
    }

    /** Which numbers a requested mode asks for; the decision itself lives in MeasureMode so it can be tested. */
    public static MeasureMode forMode(String mode) {
        return MeasureMode.forMode(mode);
    }

    static long pct(List<Long> xs, double p) {
        if (xs == null || xs.isEmpty()) return -1;
        List<Long> c = new ArrayList<Long>(xs);
        Collections.sort(c);
        int i = (int) Math.round((p / 100.0) * (c.size() - 1));
        return c.get(Math.max(0, Math.min(c.size() - 1, i))).longValue();
    }
}
