package ai.ingobia.voice;

/**
 * One rule for names: a call or a message needs exactly one person, confirmed. A weak match, a tie
 * or a close runner-up is never "good enough" on its own; the owner gets the names in front of him.
 * Pure logic, so the same decision can be tested off the device.
 */
public final class Pick {

    /** Below this a name is not a match at all. */
    public static final int MIN = 52;
    /** An exact name, or the spoken word is one whole word of the name. Anything weaker is a guess. */
    public static final int CERTAIN = 85;
    /** A runner-up this close to the best one is a real tie, not noise. */
    public static final int GAP = 10;
    /** How many names the choice screen shows. */
    public static final int MAX_OPTIONS = 4;

    private Pick() { }

    /** True when the owner must pick the person himself before anything is dialled or sent. */
    public static boolean needsChoice(int best, int second) {
        if (best < MIN) return true;          // nothing usable
        if (best < CERTAIN) return true;      // a fuzzy match is never one confirmed person
        return second >= MIN && best - second < GAP;   // a tie, or a second name too close to call
    }
}
