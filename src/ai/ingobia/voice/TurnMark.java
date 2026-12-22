package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What the turn in flight committed to, and what it wrote down.
 *
 * <p>The service marks two things while it works: the moment it commits to running something (a command, a screen that
 * completes a request, a note that was written) and, at the end of the turn, the codes it recorded and whether it asked
 * him something. A measurement reads them; in normal use nobody does, and nothing here changes a decision the app makes.
 *
 * <p>It lives in the shipped sources, not in the measurement door, because the service marks as it goes: a class that
 * only exists in a measurement build would have to be referenced from the sentence path, and then the published build
 * would carry a hook that does nothing for a reason nobody can see. This is a few fields and no door.
 */
public final class TurnMark {

    private TurnMark() { }

    private static volatile String ran = "";
    private static volatile String ranTarget = "";
    private static volatile boolean asked = false;
    private static volatile List<String> codes = new ArrayList<String>();

    /**
     * When the turn last MOVED. A stage marker moves it; a wait does not. The watchdog reads it, so a turn that is
     * working (a search, a screen walk, opening an app) is never cut off, and a turn that is stuck with nothing
     * happening is (main, 22 December: silence is the worst answer, but a 37-second hang is worse).
     */
    private static volatile long progressAt = 0L;

    /** A turn that is moving still has an end; a turn that has not moved in STUCK_MS is stuck. */
    public static final int STUCK_MS = 12000;
    public static final int TURN_CAP_MS = 60000;

    /** The turn is over. The watchdog stops watching. */
    private static volatile boolean done = false;

    /**
     * Which turn this is. A watchdog belongs to the turn that started it: without a number, a thread from the turn
     * before wakes up two seconds later, sees done=false (the new turn reset it) and judges the NEW turn with the OLD
     * start time - two watchdogs on one turn, and two «معلش مسمعتش» lines (gate review, 22 December).
     */
    private static volatile int seq = 0;
    public static int turn() { return seq; }
    public static void finish() { done = true; }
    public static boolean isDone() { return done; }

    /**
     * The same two, for the turn that owns them.
     *
     * <p>Gate review, 22 December: the fields are static, so the turn that was cut finished the turn in flight - its
     * watchdog thread exited and the new turn had no watchdog at all, and its «ran» mark landed on the new turn. A
     * turn now says its own number and nothing it does reaches another turn: finishing a turn that is no longer the
     * turn in flight does nothing, and a turn that is no longer the turn in flight is done by definition.
     */
    public static void finish(int t) { if (t == seq) done = true; }
    public static boolean isDone(int t) { return done || t != seq; }

    /**
     * The turn the watchdog ended because it stopped moving.
     *
     * <p>Gate review, 22 December: a turn that was cut, then repeated by him, went on and executed anyway - the message
     * was sent twice for one sentence, and the door was told twice for one turn. Ending a turn is not advice: a turn
     * the watchdog ended runs nothing and writes nothing, so every commit point asks this first.
     */
    private static volatile int expiredTurn = -1;
    public static void expire() { expiredTurn = seq; }
    public static boolean expired() { return expiredTurn == seq; }

    /**
     * Whether the turn with this number was ended by the watchdog.
     *
     * <p>The number is the turn's own, captured when it started: asking with the number in flight would let a cut
     * turn through the moment he repeated himself, because the new turn's number is not the cut one's (gate review,
     * 22 December). A turn is ended for good, not until the next one begins.
     */
    public static boolean expired(int t) { return expiredTurn == t; }

    /**
     * When the turn in flight began.
     *
     * <p>The memory takes its line's time from here, not from the moment the line is written: a turn that was cut,
     * repeated and finished after the repeat would otherwise write a newer time than the answer he is hearing, and
     * the older sentence would win the newest-by-time read (gate review, 22 December, case (c)).
     */
    private static volatile long beganAt = 0L;
    public static void start(long at) { beganAt = at; }
    public static long startedAt() { return beganAt; }

    public static void progress() { progressAt = System.currentTimeMillis(); }

    /**
     * How many long steps are running right now.
     *
     * <p>MANDATORY for anything that can wait longer than STUCK_MS: a network call, a page load, a download. The step
     * says so with beginLong and takes it back with endLong, and the watchdog stays out of it - the long cap still
     * ends a turn that never comes back. The suite fails a class that opens a connection without declaring itself.
     */
    private static volatile long longUntil = 0L;

    /**
     * How long a declaration lasts. A step that forgets to take it back must not switch the watchdog off for the rest
     * of the process, so the declaration expires on its own.
     */
    public static final int LONG_STEP_MS = 45000;

    public static void beginLong(String what) { longUntil = System.currentTimeMillis() + LONG_STEP_MS; progress(); }
    public static void endLong() { longUntil = 0L; progress(); }
    public static int longNow() { return System.currentTimeMillis() < longUntil ? 1 : 0; }

    /**
     * What the watchdog should do about a turn, given when it started, when it last moved, and now.
     *
     * @return "" while the turn is working, "STUCK" when nothing has moved for STUCK_MS, "TOO_LONG" when it kept
     *     moving past TURN_CAP_MS. Working first: a turn that is moving is never cut off for being slow.
     */
    public static String watch(long startedAt, long lastMovedAt, long now) {
        // a step that declared itself long is not judged by the short cap: a link that answers in 25 seconds is work,
        // not a hang, and cutting it off would tell him «مسمعتش» while the app was busy (main, 22 December)
        if (longNow() > 0) return now - startedAt > TURN_CAP_MS ? "TOO_LONG" : "";
        if (now - lastMovedAt > STUCK_MS) return "STUCK";
        if (now - startedAt > TURN_CAP_MS) return "TOO_LONG";
        return "";
    }
    public static long lastProgress() { return progressAt; }

    /** The line the app says when it gave up waiting: not an error, not technical - the words he would hear. */
    public static final String STUCK_SAY = "معلش، مسمعتش. قولها تاني";

    /** Called before each measured turn, so one turn's mark can never be read as the next one's. */
    public static void reset() {
        seq++;
        done = false;
        // a new turn starts with the watchdog able to see: a declaration left over from the turn before (a download
        // that forgot to take it back) would blind the watchdog for 45 seconds of the turn that needs it (gate
        // review, 22 December)
        longUntil = 0L;
        ran = "";
        ranTarget = "";
        asked = false;
        codes = new ArrayList<String>();
    }

    /** Called where the app commits to doing something: the command it runs, or the screen that completes it. */
    public static void ran(String what) {
        ran(what, "");
    }

    /**
     * The same mark, with the thing the command names.
     *
     * <p>«طفي الفلاش» is an OPEN_APP whose target is the phone's own «TORCH_OFF»: the type name alone says OPEN and
     * the capability is what runs. A measurement that kept only the type read the app's right answer as a program
     * launch (phone corpus rows 173 and 174, 22 December), so the target travels with the mark.
     */
    public static void ran(String what, String target) {
        ran(seq, what, target);
    }

    /** The same mark, for the turn that owns it: a cut turn's mark does not land on the turn after it. */
    public static void ran(int t, String what, String target) {
        if (t != seq) return;
        if (what == null || what.trim().length() == 0) return;
        ran = what.trim();
        ranTarget = target == null ? "" : target.trim();
    }

    /** Called once per turn by the service, after the turn has ended. */
    public static void keep(List<String> turnCodes, boolean turnAsked) {
        codes = turnCodes == null ? new ArrayList<String>() : turnCodes;
        asked = turnAsked;
    }

    public static String ranType() { return ran; }

    /** The name the command carried - an app, a capability id, a person. Empty when the mark named nothing. */
    public static String ranTarget() { return ranTarget; }

    public static boolean asked() { return asked; }

    public static List<String> codes() { return codes; }

    /** The corpus's own name for what the assistant decided to do. */
    public static String kind(int kind) {
        if (kind == Assist.CALC) return "CALC";
        if (kind == Assist.NOTE) return "NOTE";
        if (kind == Assist.NOTE_READ) return "NOTE_READ";
        if (kind == Assist.ALARM) return "ALARM";
        if (kind == Assist.TIMER) return "TIMER";
        if (kind == Assist.REMIND) return "REMIND";
        if (kind == Assist.CALENDAR) return "CALENDAR";
        return "";
    }

    /**
     * Whether the assistant's own answer was an action rather than a question. The mirror draws this line the same way
     * (see ShippedPath.acted): a note that says «كتبت», a sum with a result, and a read-back with words in it are
     * actions; «احسب إيه؟» and «قوللي الملاحظة نفسها» are questions.
     */
    public static boolean assistActs(int kind, String told) {
        if (told == null) return false;
        String t = told.trim();
        if (t.length() == 0) return false;
        boolean question = t.endsWith("؟") || t.endsWith("?");
        if (kind == Assist.NOTE) return t.startsWith("كتبت");
        if (kind == Assist.NOTE_READ) return !question;
        if (kind == Assist.CALC) return !question && !t.equals(Calc.UNSURE);
        return false;
    }
}
