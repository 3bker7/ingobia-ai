package ai.ingobia.voice;

/**
 * What a spoken name is worth, from how many people answer to it.
 *
 * His rule: a name that fits nobody is said out loud and nothing opens; a name that fits exactly one person
 * goes ahead without asking which one; a name that fits more than one is a question, with the people listed,
 * and nothing is dialled or sent until he picks. Three outcomes in one place, because the paths that resolve a
 * name used to each decide for themselves, and a rule that lives in four if-statements drifts.
 *
 * Nothing here is a guess: the resolver says whether it is sure, and this turns that into the one of three
 * things that happens next.
 */
public final class Targets {

    public static final int NONE = 0, ONE = 1, ASK = 2;

    private Targets() { }

    /** @param found     the resolver found at least one person
     *  @param ambiguous more than one person fits, or the name is too close to call */
    public static int decide(boolean found, boolean ambiguous) {
        if (!found) return NONE;
        return ambiguous ? ASK : ONE;
    }

    /** The one outcome that acts. */
    public static boolean acts(int outcome) { return outcome == ONE; }

    /** The one outcome that asks, with the people on screen. */
    public static boolean asks(int outcome) { return outcome == ASK; }

    /**
     * The sentence for the outcome. The case that just goes ahead has nothing to say, because a name he said
     * that fits one person is not a question.
     */
    public static String said(int outcome, String asked) {
        String name = asked == null ? "" : asked.trim();
        if (outcome == NONE) {
            return name.length() == 0 ? "مفيش اسم" : "مش لاقي «" + name + "» في جهات اتصالك";
        }
        if (outcome == ASK) {
            return name.length() == 0 ? "فيه أكتر من واحد — مين فيهم؟"
                    : "فيه أكتر من واحد اسمه «" + name + "» — مين فيهم؟";
        }
        return "";
    }

    /** A token for the log, so a report says which of the three happened without the sentence. */
    public static String code(int outcome) {
        if (outcome == NONE) return "none";
        if (outcome == ASK) return "ask";
        return "one";
    }
}
