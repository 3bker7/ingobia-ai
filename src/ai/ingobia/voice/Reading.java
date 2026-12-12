package ai.ingobia.voice;

/**
 * How much of the screen to read before the next press.
 *
 * He described what he does himself: he scrolls and moves on autopilot, and he only stops and looks properly when
 * something is off. Reading the whole tree before every tap is the opposite of that, and it is what the loops did.
 *
 * So there are two readings, and the cheap one comes first:
 *
 *   CHEAP  the app in front is the one the plan named, and the control the step wants was found by its id alone,
 *          which the system indexes. One lookup instead of walking every node on the screen.
 *   FULL   everything else: the app changed, the screen could not be read, the id was not there or was there
 *          twice, or the step before this one failed. This is the recovery path, and it re-plans from what is
 *          actually on the screen rather than from what was expected.
 *
 * The gate is a named decision rather than an if-statement inside a loop, so a test can hold the two readings
 * apart and so the full read cannot quietly become the default again.
 */
public final class Reading {

    public static final int CHEAP = 0, FULL = 1;

    private Reading() { }

    /**
     * @param expectedPkg    the app the plan was approved for
     * @param foregroundPkg  the app really in front, read from the screen
     * @param idHits         how many nodes the indexed lookup returned for the control's id
     * @param lastStepFailed whether the step before this one failed its check
     */
    public static int decide(String expectedPkg, String foregroundPkg, int idHits, boolean lastStepFailed) {
        String want = expectedPkg == null ? "" : expectedPkg.trim();
        String have = foregroundPkg == null ? "" : foregroundPkg.trim();
        if (want.length() == 0 || have.length() == 0) return FULL;
        if (!want.equalsIgnoreCase(have)) return FULL;
        if (lastStepFailed) return FULL;
        return idHits == 1 ? CHEAP : FULL;
    }

    /** A token for the log, so a run says how much it read without a sentence. */
    public static String code(int how) {
        return how == CHEAP ? "cheap" : "full";
    }

    /** What the log says beside the token: the reason the full read was needed, or nothing for the cheap one. */
    public static String why(String expectedPkg, String foregroundPkg, int idHits, boolean lastStepFailed) {
        String want = expectedPkg == null ? "" : expectedPkg.trim();
        String have = foregroundPkg == null ? "" : foregroundPkg.trim();
        if (want.length() == 0) return "no_expected_app";
        if (have.length() == 0) return "no_screen";
        if (!want.equalsIgnoreCase(have)) return "wrong_app";
        if (lastStepFailed) return "last_step_failed";
        if (idHits == 0) return "id_absent";
        if (idHits > 1) return "id_twice";
        return "";
    }
}
