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

    // ---- the corpus, on the phone ----

    /** The corpus file and the result file, in the app's own external files directory and never from an intent. */
    public static final String CORPUS_IN = "corpus.tsv";
    public static final String CORPUS_OUT = "corpus-out.tsv";

    /** The name every row is said with: how he actually speaks to it, and what the wake strip removes again. */
    public static final String WAKE = "إنجوبيا ";
    /** One row may not hold the run forever: a turn that never answers is a finding, not a hang. */
    public static final int ROW_TIMEOUT_S = 40;

    /**
     * Every thread's stack, for a row that never answered.
     *
     * <p>The stack is names, methods and line numbers only: no sentence, no target, nothing he said. Twelve frames
     * deep is enough to see the blocking call, and the thread name says which one it is.
     */
    static void dumpThreads(int row) {
        try {
            java.util.Map<Thread, StackTraceElement[]> all = Thread.getAllStackTraces();
            for (java.util.Map.Entry<Thread, StackTraceElement[]> e : all.entrySet()) {
                Thread t = e.getKey();
                StackTraceElement[] st = e.getValue();
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < st.length && i < 12; i++) {
                    sb.append(" <- ").append(st[i].getClassName()).append('.').append(st[i].getMethodName())
                            .append(':').append(st[i].getLineNumber());
                }
                Log.i("INGOBIA_HANG", "row " + row + " " + t.getName() + " " + t.getState() + sb);
            }
        } catch (Throwable ignored) { }
    }

    /**
     * The whole corpus, one row at a time, through the same door his own confirmed sentence uses.
     *
     * <p>Main's order, 22 December: the corpus number he has came from the mirror, and the mirror is not the phone.
     * So the rows run here, on the real service, and each one's verdict is written to a file as it happens. A file
     * rather than a log, because a log is shared with every other turn and counting lines in it is not counting
     * rows (his rule, 21 December).
     *
     * <p>The run is resumable: the file is the record of what has been done, so a second run starts after the last
     * line instead of at the beginning, and a run that dies has still measured what it reached.
     */
    public static void corpus(final android.content.Context ctx, final String inPath, final String outPath,
                              final int from, final int max, final int budgetSeconds) {
        // one run at a time: a second ask arrives from the workflow's next chunk while the first is still walking,
        // and two threads appending to the same file interleave rows into evidence that cannot be read back
        if (corpusRunning) { Log.i(TAG, "corpus: a run is already going, this ask is ignored"); return; }
        corpusRunning = true;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try { corpusRun(ctx, inPath, outPath, from, max, budgetSeconds); }
                finally { corpusRunning = false; }
            }
        }, "ingobia-corpus");
        t.setDaemon(true);
        t.start();
    }

    /** True while a corpus run is walking the rows; false otherwise. */
    public static volatile boolean corpusRunning = false;

    static void corpusRun(android.content.Context ctx, String inPath, String outPath, int from, int max,
                          int budgetSeconds) {
        // read with java.io, not java.nio.file: the app runs down to API 24 and the file API arrived in 26, which
        // ApiLevelTest caught on the first build of this door
        java.util.List<String> lines = new java.util.ArrayList<String>();
        java.io.BufferedReader reader = null;
        try {
            reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(inPath), "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) lines.add(line);
        } catch (Throwable e) {
            Log.i(TAG, "corpus: cannot read " + inPath + " (" + e.getClass().getSimpleName() + ")");
            return;
        } finally {
            try { if (reader != null) reader.close(); } catch (Throwable ignored) { }
        }
        java.io.File out = new java.io.File(outPath);
        // resume from the row the file ends on, not from a count of lines: the file skips comment lines, so a count
        // would re-measure rows that were already done (a duplicate is worse than a gap - it looks like evidence)
        int already = lastRow(out);
        int start = already >= 0 ? Math.max(from, already + 1) : from;
        Log.i(TAG, "corpus start rows=" + lines.size() + " at=" + start + " already=" + already
                + " max=" + max + " budget=" + budgetSeconds + "s");
        long t0 = SystemClock.uptimeMillis();
        int done = 0;
        int missed = 0;
        for (int i = start; i < lines.size(); i++) {
            CorpusRun.Row row = CorpusRun.parse(i, lines.get(i));
            if (row == null) continue;
            if (done >= max) break;
            if ((SystemClock.uptimeMillis() - t0) / 1000L > budgetSeconds) { Log.i(TAG, "corpus budget spent"); break; }
            CorpusRun.reset();
            final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            ListeningService.turnSink = new ListeningService.TurnSink() {
                public void ended(java.util.List<String> codes, boolean asked) { latch.countDown(); }
            };
            long t1 = SystemClock.uptimeMillis();
            boolean answered = false;
            try {
                Listen.say(ctx, WAKE + row.sentence, true);
                answered = latch.await(ROW_TIMEOUT_S, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Throwable e) {
                Log.i(TAG, "corpus row " + row.index + " threw " + e.getClass().getSimpleName());
            }
            long ms = SystemClock.uptimeMillis() - t1;
            // a row that never answered is a hang, and a hang is only worth something with the frame that was stuck:
            // row 575 on 8.93 sat 37 seconds after «before_ambiguity» and the log named no frame at all (22 December).
            // Every thread's stack goes to the log, class.method:line only - never a word he said.
            if (!answered) dumpThreads(row.index);
            String decided = CorpusRun.decided(CorpusRun.ranType(), CorpusRun.ranTarget(), CorpusRun.codes());
            // the verdict comes from the decision, not from a second reading of the same turn: the two disagreed and
            // every question the app asked with PATH · ASK was written as silence (22 December)
            String verdict = answered ? CorpusRun.verdictOf(decided) : CorpusRun.TIMEOUT;
            append(out, CorpusRun.line(row, decided, verdict, CorpusRun.ASKED.equals(verdict), ms));
            Log.i(TAG, "corpus row " + row.index + " " + decided + " " + verdict + " " + ms + "ms");
            done++;
            // a run where the service has stopped answering must stop, not sit through 1178 timeouts: five rows in a
            // row with no turn means the thing being measured is not there, and that is the finding to report
            missed = answered ? 0 : missed + 1;
            if (missed >= 5) {
                Log.i(TAG, "corpus: stopping after " + missed + " rows with no turn - the service is not answering");
                break;
            }
            // the next row starts when this one has settled: the service is single-turn, and a sentence sent into a
            // turn that has not finished would be measured as the turn before it
            try { Thread.sleep(400); } catch (InterruptedException ignored) { }
        }
        ListeningService.turnSink = null;
        Log.i(TAG, "corpus done " + done + " rows this run, " + countLines(out) + " in the file");
    }

    static void append(java.io.File f, String line) {
        if (f == null || line == null || line.length() == 0) return;
        java.io.FileOutputStream os = null;
        try {
            os = new java.io.FileOutputStream(f, true);
            os.write((line + "\n").getBytes("UTF-8"));
            os.flush();
            try { os.getFD().sync(); } catch (Throwable ignored) { }
        } catch (Throwable t) {
            Log.i(TAG, "corpus: cannot write " + t.getClass().getSimpleName());
        } finally {
            try { if (os != null) os.close(); } catch (Throwable ignored) { }
        }
    }

    /** The index of the last row in the result file, or -1 when it has none. */
    static int lastRow(java.io.File f) {
        if (f == null || !f.exists()) return -1;
        java.io.BufferedReader r = null;
        try {
            r = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(f), "UTF-8"));
            int last = -1;
            String line;
            while ((line = r.readLine()) != null) {
                int at = line.indexOf('\t');
                if (at <= 0) continue;
                try { last = Integer.parseInt(line.substring(0, at).trim()); } catch (Throwable ignored) { }
            }
            return last;
        } catch (Throwable t) {
            return -1;
        } finally {
            try { if (r != null) r.close(); } catch (Throwable ignored) { }
        }
    }

    static int countLines(java.io.File f) {
        if (f == null || !f.exists()) return 0;
        java.io.BufferedReader r = null;
        try {
            r = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(f), "UTF-8"));
            int n = 0;
            while (r.readLine() != null) n++;
            return n;
        } catch (Throwable t) {
            return 0;
        } finally {
            try { if (r != null) r.close(); } catch (Throwable ignored) { }
        }
    }

    static long pct(List<Long> xs, double p) {
        if (xs == null || xs.isEmpty()) return -1;
        List<Long> c = new ArrayList<Long>(xs);
        Collections.sort(c);
        int i = (int) Math.round((p / 100.0) * (c.size() - 1));
        return c.get(Math.max(0, Math.min(c.size() - 1, i))).longValue();
    }
}
