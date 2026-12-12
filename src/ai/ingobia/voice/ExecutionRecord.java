package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * One action, frozen at the moment he confirmed it, and checked again at the moment it runs.
 *
 * The screen he pressed and the action that executes are two different moments, and everything that matters
 * can change between them: the chat on screen, the recipient, the text, the app in front. A confirmation that
 * outlives its screen is how a message goes to the wrong person, so the record carries what he approved and
 * refuses to run when any of it moved.
 *
 * The second thing it carries is the honest answer to "did it happen?". Sending has three outcomes, not two:
 * it landed, it did not, and nobody knows. A message that was typed and pressed while the connection dropped
 * is the third, and it must never be retried blind, because a blind retry is exactly how he gets two of the
 * same message. UNKNOWN is therefore its own state and it is never retryable, while FAILED (nothing left the
 * phone) is.
 */
public final class ExecutionRecord {

    // states
    public static final int PENDING = 0;
    public static final int EXECUTING = 1;
    public static final int DONE = 2;
    public static final int FAILED = 3;
    public static final int UNKNOWN = 4;

    // why a revalidation refused
    public static final int OK = 0;
    public static final int EXPIRED = 1;
    public static final int CHANGED_PACKAGE = 2;
    public static final int CHANGED_TARGET = 3;
    public static final int CHANGED_TEXT = 4;
    public static final int CHANGED_SCREEN = 5;
    public static final int ALREADY_RAN = 6;

    /** How long a confirmation stays usable. Past this it is a screen he may not even be looking at. */
    public static final long LIFE_MS = 120000L;

    public static final String SAID_DONE = "اتبعتت";
    public static final String SAID_FAILED = "ماتبعتتش";
    public static final String SAID_UNKNOWN = "مش متأكد إنها اتبعتت — بص في الشات، ومش هبعت تاني لوحدي";
    public static final String SAID_STALE = "الخطة قديمة أو اتغيّر حاجة — مش هعملها، قولها تاني";
    public static final String SAID_DUPLICATE_GUARD = "الرسالة اللي قبل كده مش متأكد إنها اتبعتت — بص في الشات الأول";

    public final String id, kind, pkg, target, text, screen;
    public final long createdAt, expiresAt;
    private int state = PENDING;

    /** The last record per target, so a second send can be stopped before it happens. */
    private static final java.util.Map<String, ExecutionRecord> recent = new java.util.HashMap<String, ExecutionRecord>();
    private static int counter = 0;

    private ExecutionRecord(String id, String kind, String pkg, String target, String text, String screen,
                            long now, long life) {
        this.id = id;
        this.kind = kind == null ? "" : kind;
        this.pkg = pkg == null ? "" : pkg;
        this.target = target == null ? "" : target;
        this.text = text == null ? "" : text;
        this.screen = screen == null ? "" : screen;
        this.createdAt = now;
        this.expiresAt = now + (life <= 0 ? LIFE_MS : life);
    }

    /** Created with the plan, before the screen is shown. It is what the screen is allowed to execute. */
    public static synchronized ExecutionRecord create(String kind, String pkg, String target, String text,
                                                      String screen, long now) {
        counter++;
        ExecutionRecord r = new ExecutionRecord("x" + now + "-" + counter, kind, pkg, target, text, screen, now, LIFE_MS);
        recent.put(key(target), r);
        return r;
    }

    /** For tests and for a deliberately short life. */
    public static synchronized ExecutionRecord create(String kind, String pkg, String target, String text,
                                                      String screen, long now, long life) {
        counter++;
        ExecutionRecord r = new ExecutionRecord("x" + now + "-" + counter, kind, pkg, target, text, screen, now, life);
        recent.put(key(target), r);
        return r;
    }

    public synchronized int state() { return state; }

    public synchronized boolean finished() {
        return state == DONE || state == FAILED || state == UNKNOWN;
    }

    /**
     * Checked immediately before the action runs. Anything material that moved stops it, and the reason is
     * returned so the sentence he hears names what changed rather than "something went wrong".
     */
    public synchronized int revalidate(long now, String pkgNow, String targetNow, String textNow, String screenNow) {
        if (finished() || state == EXECUTING) return ALREADY_RAN;
        if (now > expiresAt) return EXPIRED;
        if (!same(pkg, pkgNow)) return CHANGED_PACKAGE;
        if (!same(target, targetNow)) return CHANGED_TARGET;
        if (!same(text, textNow)) return CHANGED_TEXT;
        if (!same(screen, screenNow)) return CHANGED_SCREEN;
        return OK;
    }

    /** The action is starting. Only from a revalidated PENDING record. */
    public synchronized boolean markExecuting(long now) {
        if (state != PENDING) return false;
        if (now > expiresAt) return false;
        state = EXECUTING;
        return true;
    }

    public synchronized void markDone() { state = DONE; }

    /** Nothing left the phone: this one may be tried again, with a fresh record. */
    public synchronized void markFailed() { state = FAILED; }

    /** Something may have left the phone: never retried automatically, and never learned as a success. */
    public synchronized void markUnknown() { state = UNKNOWN; }

    /** Only a clean failure may be retried. A done action and an unknown one may not. */
    public static boolean mayRetry(int state) {
        return state == FAILED;
    }

    /** True when this target's previous action may have landed and is still fresh: refuse a second send. */
    public static synchronized boolean duplicateRisk(String target, long now) {
        ExecutionRecord r = recent.get(key(target));
        if (r == null) return false;
        if (now > r.expiresAt) return false;
        return r.state == UNKNOWN || r.state == EXECUTING;
    }

    /** The record this target last produced, for the log line. Null when there is none. */
    public static synchronized ExecutionRecord lastFor(String target) {
        return recent.get(key(target));
    }

    public static synchronized void forget(String target) {
        recent.remove(key(target));
    }

    /** What he hears for each end state. */
    public static String said(int state) {
        if (state == DONE) return SAID_DONE;
        if (state == FAILED) return SAID_FAILED;
        if (state == UNKNOWN) return SAID_UNKNOWN;
        return SAID_STALE;
    }

    /** What he hears when a revalidation refused, naming the thing that moved. */
    public static String saidWhy(int why) {
        if (why == EXPIRED) return "الوقت عدّى على الشاشة دي — قولها تاني";
        if (why == CHANGED_PACKAGE) return "البرنامج اللي قدامي اتغيّر — مش هعمل حاجة";
        if (why == CHANGED_TARGET) return "اللي هروحله اتغيّر — مش هعمل حاجة";
        if (why == CHANGED_TEXT) return "الكلام اللي هيتكتب اتغيّر — مش هعمل حاجة";
        if (why == CHANGED_SCREEN) return "الشاشة اتغيّرت — مش هعمل حاجة";
        if (why == ALREADY_RAN) return "الحاجة دي اتعملت خلاص — مش هعملها تاني";
        return "";
    }

    /** One token for the machine log: no text, no name, just which end this record reached. */
    public String code() {
        if (state == DONE) return "done";
        if (state == FAILED) return "failed";
        if (state == UNKNOWN) return "unknown";
        if (state == EXECUTING) return "executing";
        return "pending";
    }

    /** One line for the log page: what kind, which end, how long it lived. Never the text or the name. */
    public String line() {
        return kind + " · " + code() + " · " + (expiresAt - createdAt) + " مللي";
    }

    private static String key(String target) {
        return target == null ? "" : target.trim();
    }

    private static boolean same(String a, String b) {
        String x = a == null ? "" : a.trim();
        String y = b == null ? "" : b.trim();
        return x.equals(y);
    }
}
