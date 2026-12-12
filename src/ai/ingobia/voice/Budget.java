package ai.ingobia.voice;

import java.util.HashMap;
import java.util.Map;

/**
 * The anti-loop table from docs/RESPONSIVENESS.md, as code: every retry, re-ask and repair has a counter and a
 * ceiling, and every ceiling has a sentence he actually sees. A stop with no sentence is the app going silent
 * on him, which is the failure this exists to prevent.
 *
 * Two rules carry it:
 *
 *   1. the same step twice with no new information stops, because the second attempt has nothing the first did
 *      not have, so a third would be the same again;
 *   2. a screen that has not settled twice is abandoned rather than read a third time, because reading it again
 *      is the loop, not the fix.
 *
 * Everything is pure and counted per request: `reset()` at the start of a request, then one `attempt()` per try.
 */
public final class Budget {

    /** The whole request, wall clock. Past this it stops and says so. */
    public static final long REQUEST_MS = 20000L;

    /** One-step request, end of his sentence to a verified result. */
    public static final long TOTAL_MS = 3000L;
    /** Every further step after his press. */
    public static final long STEP_MS = 800L;
    /** How long the screen may go unchanged while work is happening. */
    public static final long SILENCE_MS = 400L;
    /** Acknowledgement after the end of his speech. */
    public static final long ACK_MS = 200L;

    public static final String SAID_SCREEN_UNSTABLE = "الشاشة مش بتستقر، هقف هنا";
    public static final String SAID_ASK_AGAIN = "مش فاهم، قولّي تاني بعد شوية";
    public static final String SAID_MISHEARD = "مش متأكد من الجملة، أعيدها؟";
    public static final String SAID_STUCK_BUTTON = "الزرار مش بيستجيب، هقف";
    public static final String SAID_NO_CHANGE = "مفيش حاجة اتغيرت، أوقف؟";
    public static final String SAID_SCREEN_MOVING = "الشاشة بتتغير، هسيبك تكمل";
    public static final String SAID_TOO_LONG = "خدت وقت طويل، هقف";
    public static final String SAID_IRREVERSIBLE = "الحاجة دي مش هتتعاد لوحدها — محتاج تأكيد جديد";

    /** The operations that have a ceiling, in the table's own order. */
    public static final String READ_SCREEN = "read_screen";
    public static final String ASK = "ask";
    public static final String REPAIR = "repair";
    public static final String TAP = "tap";
    public static final String SAME_STEP = "same_step";
    public static final String SCREEN_SIGNATURE = "screen_signature";

    private final Map<String, Integer> counts = new HashMap<String, Integer>();
    private long startedAt = 0L;
    private boolean started = false;

    /** One request: counters cleared and the clock started. */
    public synchronized void reset(long now) {
        counts.clear();
        startedAt = now;
        started = true;
    }

    /**
     * One attempt at an operation. Returns true while it is still allowed, false at the ceiling. The caller is
     * expected to stop and say `said(op, irreversible)` when this returns false.
     */
    public synchronized boolean attempt(String op, boolean irreversible) {
        int ceiling = ceiling(op, irreversible);
        int n = count(op) + 1;
        counts.put(op, Integer.valueOf(n));
        return n <= ceiling;
    }

    /** How many times this operation has been tried in this request. */
    public synchronized int count(String op) {
        Integer n = counts.get(op);
        return n == null ? 0 : n.intValue();
    }

    /** The ceiling for an operation, from the table. An irreversible action may not be retried at all. */
    public static int ceiling(String op, boolean irreversible) {
        if (TAP.equals(op)) return irreversible ? 0 : 1;
        if (READ_SCREEN.equals(op)) return 2;
        if (SCREEN_SIGNATURE.equals(op)) return 2;
        if (ASK.equals(op)) return 1;
        if (REPAIR.equals(op)) return 1;
        if (SAME_STEP.equals(op)) return 1;
        return 1;
    }

    /** True while the whole request is still inside its wall clock. */
    public synchronized boolean withinRequest(long now) {
        if (!started) return true;
        return now - startedAt <= REQUEST_MS;
    }

    /** True when a step is still inside its own ceiling after his press. */
    public static boolean withinStep(long stepStartedAt, long now) {
        return now - stepStartedAt <= STEP_MS;
    }

    /** The sentence for a stop at this operation's ceiling. Never empty: a silent stop is not allowed. */
    public static String said(String op, boolean irreversible) {
        if (irreversible) return SAID_IRREVERSIBLE;
        if (READ_SCREEN.equals(op)) return SAID_SCREEN_UNSTABLE;
        if (SCREEN_SIGNATURE.equals(op)) return SAID_SCREEN_MOVING;
        if (ASK.equals(op)) return SAID_ASK_AGAIN;
        if (REPAIR.equals(op)) return SAID_MISHEARD;
        if (TAP.equals(op)) return SAID_STUCK_BUTTON;
        if (SAME_STEP.equals(op)) return SAID_NO_CHANGE;
        return SAID_TOO_LONG;
    }

    /** The sentence for a request that ran past the wall clock. */
    public static String saidTooLong() {
        return SAID_TOO_LONG;
    }

    /**
     * The same-step rule with the information it needs: a step is new when the screen signature changed or the
     * intent changed. Two attempts on the same signature and the same intent is the loop.
     */
    public static boolean sameStepWithoutNews(String lastSignature, String nowSignature,
                                              String lastIntent, String nowIntent) {
        if (lastSignature == null || nowSignature == null) return false;
        if (!lastSignature.equals(nowSignature)) return false;
        String a = lastIntent == null ? "" : lastIntent;
        String b = nowIntent == null ? "" : nowIntent;
        return a.equals(b);
    }
}
