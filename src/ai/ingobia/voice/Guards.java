package ai.ingobia.voice;

/**
 * Whether a confirmation screen may still act.
 *
 * The one-shot token already stops a recreated screen from acting a second time: it takes the payload once in
 * onCreate, so a rotation or a process death finds nothing left to run. This covers the other half of the same
 * worry, which the token does not: a screen that is on its way out must not act either.
 *
 * The case that made it visible is the call. The screen closes itself after fifteen seconds, and the answer to
 * the dial permission dialog can arrive after that, so the call was dialled from a screen that had already
 * closed. Nothing about that is a double action; it is an action from a screen he is no longer looking at, and
 * it is the same class of defect as the second press.
 */
public final class Guards {

    private Guards() { }

    /** @param finishing the screen is closing
     *  @param destroyed the screen is gone
     *  @param alreadyRan this screen's one action has already happened */
    public static boolean mayAct(boolean finishing, boolean destroyed, boolean alreadyRan) {
        return !finishing && !destroyed && !alreadyRan;
    }

    /** A token for the log, so a refused action says why without a sentence. */
    public static String whyNot(boolean finishing, boolean destroyed, boolean alreadyRan) {
        if (alreadyRan) return "done";
        if (destroyed) return "gone";
        if (finishing) return "closing";
        return "";
    }
}
