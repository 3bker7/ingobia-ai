package ai.ingobia.voice;

/**
 * Row 19: every place in the app that learns something, and the one sentence that says why it needs no separate
 * evidence record - or nothing at all, which means it has to go through {@link KnowledgeBase}.
 *
 * <p>The rule from {@link KnowledgeBase} is that a fact without evidence is a guess with a name. It is enforced
 * there, and it was enforced nowhere else: six places learn and only one of them asked for a record. This class is
 * the list of the other five, written down so an exception is visible instead of being the learner nobody wired.
 *
 * <p>An exemption is only for a thing that carries its own evidence, and it has to be justifiable in one
 * sentence. "A name he said himself" is one. If a learner needs a longer explanation than that, the learner is the
 * problem, not the rule.
 */
public final class Learners {

    private Learners() { }

    /** sink | the one sentence that makes it its own evidence. Empty reason means: it must carry a record. */
    public static final String[][] SINKS = {
            {"Lessons.success", "a step that finished is its own evidence: it happened on his phone"},
            {"Lessons.failure", "a step that failed is its own evidence: it happened on his phone"},
            {"Learned.put", "a screen the walker read itself, on this phone"},
            {"Routes.observe", "a route he walked himself, and it needs three separate sessions before it is trusted"},
            {"Maps.save", "the same screen the walker saved, from the same walk"},
            {"NameBook.add", "a name he said himself"}
    };

    /** The sentence that exempts this learner, or "" when it has to carry a record like everything else. */
    public static String exemption(String sink) {
        if (sink == null) return "";
        for (int i = 0; i < SINKS.length; i++) {
            if (SINKS[i][0].equals(sink)) return SINKS[i][1];
        }
        return "";
    }

    /** Whether this learner is on the list at all. A learner that is not on it is a learner nobody checked. */
    public static boolean known(String sink) {
        if (sink == null) return false;
        for (int i = 0; i < SINKS.length; i++) {
            if (SINKS[i][0].equals(sink)) return true;
        }
        return false;
    }

    /** How many learners are accounted for. */
    public static int size() { return SINKS.length; }

    /**
     * Whether this learner may write at all: it has to be on the list and it has to have its sentence. Every learner
     * calls this at its write site, so the list is not documentation - remove a learner from it and that learner
     * stops learning instead of carrying on quietly.
     */
    public static boolean mayLearn(String sink) {
        return known(sink) && exemption(sink).length() > 0;
    }
}
