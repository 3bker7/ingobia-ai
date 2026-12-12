package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What the app is doing right now, and how long each part of it took.
 *
 * <p>One record per real stage, opened when the stage starts and closed when it ends. Nothing is a timer and
 * nothing is invented: a stage that never started has no line, and the label the screen shows is read from the
 * open record, so the words on screen cannot drift away from what the code is actually doing.
 *
 * <p>This is also the measurement. The same records that drive the label are the numbers a device run reads back,
 * which is why the label and the timing were built together rather than one after the other.
 */
public final class Stage {

    public static final String CAPTURING = "capturing", UNDERSTANDING = "understanding", DECIDING = "deciding",
            READING = "reading", ACTING = "acting", VERIFYING = "verifying", ASKING = "asking",
            DONE = "done", FAILED = "failed", WAITING = "waiting";

    public static final int KEEP = 40;

    public static final class Record {
        public final String stage;
        public final long startMs;
        public long endMs = -1;

        Record(String stage, long startMs) { this.stage = stage; this.startMs = startMs; }

        public boolean open() { return endMs < 0; }
        public long tookMs() { return endMs < 0 ? -1 : endMs - startMs; }
    }

    private static final List<Record> records = new ArrayList<Record>();

    private Stage() { }

    /** Open a stage. Opening one closes any stage still open, so a forgotten close cannot swallow the next one. */
    public static synchronized Record begin(String stage, long nowMs) {
        closeAll(nowMs);
        Record r = new Record(stage, nowMs);
        records.add(r);
        while (records.size() > KEEP) records.remove(0);
        return r;
    }

    public static synchronized void end(String stage, long nowMs) {
        for (int i = records.size() - 1; i >= 0; i--) {
            Record r = records.get(i);
            if (r.stage.equals(stage) && r.open()) { r.endMs = nowMs; return; }
        }
    }

    public static synchronized void closeAll(long nowMs) {
        for (int i = 0; i < records.size(); i++) {
            Record r = records.get(i);
            if (r.open()) r.endMs = nowMs;
        }
    }

    /** The stage that is open now, or null when the app is doing nothing. */
    public static synchronized String current() {
        for (int i = records.size() - 1; i >= 0; i--) {
            Record r = records.get(i);
            if (r.open()) return r.stage;
        }
        return null;
    }

    /**
     * The words on screen for a stage. Never a guess: a stage with no words says it is working, in his dialect,
     * rather than claiming to think when it might be waiting on a screen.
     */
    public static String label(String stage) {
        if (stage == null) return "";
        if (CAPTURING.equals(stage)) return "إنجوبيا بتسمع";
        if (UNDERSTANDING.equals(stage)) return "إنجوبيا بتفهم";
        if (DECIDING.equals(stage)) return "إنجوبيا بتفكر";
        if (READING.equals(stage)) return "إنجوبيا بتقرا الشاشة";
        if (WAITING.equals(stage)) return "إنجوبيا مستنية الشاشة";
        if (ACTING.equals(stage)) return "إنجوبيا بتاخد إجراء";
        if (VERIFYING.equals(stage)) return "إنجوبيا بتتأكد";
        if (ASKING.equals(stage)) return "إنجوبيا بتسألك";
        if (DONE.equals(stage)) return "خلص";
        if (FAILED.equals(stage)) return "مقدرتش";
        return "إنجوبيا شغالة";
    }

    /** One line for the log: every stage that closed, with what it cost. */
    public static synchronized String line() {
        StringBuilder b = new StringBuilder("STAGES");
        for (int i = 0; i < records.size(); i++) {
            Record r = records.get(i);
            b.append(' ').append(r.stage).append('=').append(r.tookMs());
        }
        return b.toString();
    }

    /** The slowest closed stage and what it cost: the answer to "where does it drag". */
    public static synchronized String slowest() {
        Record worst = null;
        for (int i = 0; i < records.size(); i++) {
            Record r = records.get(i);
            if (r.open() || r.tookMs() < 0) continue;
            if (worst == null || r.tookMs() > worst.tookMs()) worst = r;
        }
        return worst == null ? "" : worst.stage + " " + worst.tookMs() + "ms";
    }

    public static synchronized void clear() { records.clear(); }

    public static synchronized int size() { return records.size(); }
}
