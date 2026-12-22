package ai.ingobia.voice;

/**
 * A turn that read a decision and then neither did it nor said anything.
 *
 * <p>Main's order, 22 December, after «حطلي موعد الأحد الجاي» decided CALENDAR twice and ended with nothing: the hole
 * between the decision and the answer is where any sentence can disappear and look like silence.
 *
 * <p>And the same order's correction the same hour, from the gate: the first version of this rule asked «did it speak»
 * and fired on turns that had already succeeded - an app that opens and says nothing through the speaker (the app-open
 * path writes to the screen and the notice, not to the voice) was answered with «مفهمتش» after it had done the thing.
 * So the question is not whether it spoke. It is whether it <b>did</b> anything: a command that ran is an answer even
 * in silence, and only a turn that ran nothing and said nothing is a question.
 */
public final class Silent {

    private Silent() { }

    /**
     * True when the turn has to be answered with a question instead of ending: it read a decision out of the sentence,
     * nothing ran, and nothing was said.
     */
    public static boolean drop(boolean decision, boolean ran, boolean said) {
        if (said) return false;      // he heard something, so the turn is not a hole
        if (ran) return false;       // something was done: doing it is the answer, spoken or not
        return decision;             // a decision that never became an act and never became a word
    }
}
