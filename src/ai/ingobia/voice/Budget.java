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

    /**
     * The budget the running command is using. One command, one budget: the flow declares it when the command
     * arrives, and every action asks this one before it acts. A static because the app has one command in flight
     * at a time, and because the tap site is several classes away from the flow that started it.
     */
    private static final Budget LIVE = new Budget();

    public static Budget live() { return LIVE; }

    /** Declare the budget for a command that just arrived: the defaults are a ceiling, not a target. */
    public static void beginCommand(long now, int reads, int gestures, long totalMs) {
        synchronized (LIVE) {
            LIVE.reset(now);
            LIVE.declare(new Declared(reads, gestures, totalMs, SAID_TOO_LONG));
        }
    }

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

    /**
     * A budget declared before the first step, rather than counters discovered as the loop goes. The planner fills
     * this in once: how many screen reads, how many gestures, how long in total, and what it will say when the
     * budget runs out. Running out is a refusal with a sentence, never a silent extra attempt.
     */
    public static final class Declared {
        public final int reads, gestures;
        public final long totalMs;
        public final String onExhausted;

        public Declared(int reads, int gestures, long totalMs, String onExhausted) {
            this.reads = reads < 0 ? 0 : reads;
            this.gestures = gestures < 0 ? 0 : gestures;
            this.totalMs = totalMs <= 0 ? TOTAL_MS : totalMs;
            this.onExhausted = onExhausted == null || onExhausted.length() == 0 ? SAID_TOO_LONG : onExhausted;
        }
    }

    private Declared declared;

    /** Declare the budget for one request. Nothing may act before this is set. */
    public synchronized void declare(Declared d) { declared = d; }

    public synchronized Declared declared() { return declared; }

    /**
     * The counter an action kind draws on, or "" when the kind has no declaration. An action kind with no
     * declaration does not run: the same rule as the Touch gate, so a new kind cannot be added and simply act.
     */
    public static boolean declaredKind(int kind) {
        return kind == Touch.TAP || kind == Touch.TAP_POINT || kind == Touch.LONG_PRESS || kind == Touch.TYPE
                || kind == Touch.SWIPE || kind == Touch.SCROLL || kind == Touch.BACK || kind == Touch.OPEN;
    }

    /**
     * May this action kind run now. False with a sentence when the budget is exhausted, and false when the kind
     * was never declared at all, which is the case that keeps a new action from slipping past the ceiling.
     */
    public synchronized boolean allows(int kind, boolean irreversible, long now) {
        if (declared == null) return false;
        if (!declaredKind(kind)) return false;
        if (now - startedAt > declared.totalMs) return false;
        int used = count(TAP);
        int ceiling = irreversible ? 0 : declared.gestures;
        return used < ceiling;
    }

    /** What to say when {@link #allows} said no. Never an empty string: a refusal he cannot read is a hang. */
    public synchronized String refusal(int kind) {
        if (declared == null) return SAID_TOO_LONG;
        if (!declaredKind(kind)) return SAID_STUCK_BUTTON;
        return declared.onExhausted;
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
