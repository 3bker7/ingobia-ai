package ai.ingobia.voice;

/**
 * The stages of one request, recorded where they happen - not drawn by a timer.
 *
 * <p>Owner order, 17 December: the status bar says which stage the request is in (thinking / acting / checking /
 * failed / done), and the record of those stages is the measurement on his phone - the same record the computer
 * measures, not a decoration. So this class has one rule: a stage is opened by the code that enters it and closed
 * by the code that leaves it, and nothing here counts time on its own. The milliseconds are what the real path
 * took, measured from the clock at the two ends.
 *
 * <p>What it deliberately is not:
 * <ul>
 *   <li><b>not an animation</b> - no repeating progress, no percentage, nothing that moves while nothing happens;</li>
 *   <li><b>not a timer</b> - a stage that never closed is a defect the test looks for, not something the display
 *       hides by moving to the next one;</li>
 *   <li><b>not a promise</b> - «بتتأكد» is only said when the app is really checking a result, and «خلص» only
 *       after the check said it landed.</li>
 * </ul>
 */
public final class Stages {

    private Stages() { }

    public static final String THINKING = "بتفكر";
    public static final String ACTING = "بتنفذ";
    public static final String CHECKING = "بتتأكد";
    public static final String FAILED = "مقدرتش";
    public static final String DONE = "خلصت";

    /** What he reads in the status bar, in his own words, for each stage. */
    public static String line(String stage) {
        if (THINKING.equals(stage)) return "بتفكر في طلبك";
        if (ACTING.equals(stage)) return "بتنفذ اللي طلبته";
        if (CHECKING.equals(stage)) return "بتتأكد إنه حصل";
        if (FAILED.equals(stage)) return "مقدرتش أخلصه";
        if (DONE.equals(stage)) return "خلصت";
        return "";
    }

    /** The stages that end a turn: nothing is open after one of these. */
    public static boolean ends(String stage) {
        return FAILED.equals(stage) || DONE.equals(stage);
    }

    private static String open = "";
    private static long openedAt = 0;
    private static final StringBuilder log = new StringBuilder();
    private static Saver saver;

    /** Where the record is kept, when the app has somewhere to keep it (the phone does, the suite does not). */
    public interface Saver {
        void save(String line);
    }

    public static synchronized void attach(Saver s) {
        saver = s;
    }

    /**
     * Enter a stage. Whatever was open is closed first, so a stage can never hang open behind the next one - and
     * an ending stage leaves nothing open at all.
     */
    public static synchronized void open(String stage, long now) {
        if (stage == null || stage.length() == 0) return;
        close(now);
        if (ends(stage)) {
            add(stage, now, now);
            save();
            return;
        }
        open = stage;
        openedAt = now;
        save();
    }

    /** Leave the open stage, recording how long the real path took in it. */
    public static synchronized void close(long now) {
        if (open.length() == 0) return;
        add(open, openedAt, now);
        open = "";
        openedAt = 0;
        save();
    }

    /** The line the status bar shows now: the open stage, or nothing when the turn is over. */
    public static synchronized String showing() {
        return open.length() == 0 ? "" : line(open);
    }

    /** The stage that is open, for the test and the log: empty when nothing is. */
    public static synchronized String open_() {
        return open;
    }

    /** The record of the last turn: every stage with the milliseconds it really took. */
    public static synchronized String record() {
        return log.toString();
    }

    /** Everything recorded since the app started, one line, for the phone's own page. */
    public static synchronized String dump() {
        return log.toString();
    }

    public static synchronized void reset() {
        open = "";
        openedAt = 0;
        log.setLength(0);
    }

    private static void add(String stage, long from, long to) {
        long ms = to >= from ? to - from : 0;
        if (log.length() > 0) log.append(" · ");
        log.append(stage).append(' ').append(ms).append("ms");
        // the record is the measurement, so it keeps the last turn only: a file that grows forever is not read
        int cut = log.lastIndexOf(" · ");
        if (log.length() > 400) log.delete(0, cut > 0 ? cut + 3 : 0);
    }

    private static void save() {
        if (saver != null) {
            try { saver.save(log.toString()); } catch (Throwable ignored) { }
        }
    }
}
