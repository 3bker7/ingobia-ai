package ai.ingobia.voice;

/**
 * What happened to every sentence he said, counted on the phone, in numbers only.
 *
 * <p>Main, 24 December: the app uploads nothing, and that is right. So the only honest count of "how much does it
 * understand him on his own" is one taken on the phone, from his own sentences. Four kinds, and the class takes no
 * sentence at all: there is no method here that could store a word he said, even by mistake.
 *
 * <p>Asking is not the same as not understanding. A question the app asks because a message must not go out without
 * his yes, and a question it asks because the hour was missing, are both the app having read the sentence. Counting
 * either of them as "did not understand" would make the number lie downwards, which is the same lie as counting a
 * guess as a right answer.
 */
public final class Tally {

    /** Understood, and did it with no question. */
    public static final int DONE = 1;
    /** Understood, and asked before running it: a confirmation, or a rule that nothing goes out alone. */
    public static final int ASKED_BEFORE = 2;
    /** Understood, and asked for one missing thing: the hour, the person, the amount. */
    public static final int ASKED_DETAIL = 3;
    /** Did not read the sentence at all. */
    public static final int NOT_UNDERSTOOD = 4;

    public static final int KINDS = 4;

    private static final int[] counts = new int[KINDS + 1];
    private static boolean didNotGetThisTurn;

    private Tally() { }

    /**
     * Which of the four a turn was.
     *
     * @param asked            the turn asked him something
     * @param askedPermission  the question was a confirmation, not a missing detail
     * @param didNotGet        the app could not read the sentence at all
     */
    public static int kind(boolean asked, boolean askedPermission, boolean didNotGet) {
        if (didNotGet) return NOT_UNDERSTOOD;
        if (!asked) return DONE;
        return askedPermission ? ASKED_BEFORE : ASKED_DETAIL;
    }

    public static synchronized void add(int kind) {
        if (kind >= 1 && kind <= KINDS) counts[kind]++;
    }

    public static synchronized int count(int kind) {
        return kind >= 1 && kind <= KINDS ? counts[kind] : 0;
    }

    /** Sentences the app read and acted on with no question. */
    public static synchronized int done() { return counts[DONE]; }

    /** Sentences it read and asked about first: the confirmation and the missing detail, together. */
    public static synchronized int askedBefore() { return counts[ASKED_BEFORE] + counts[ASKED_DETAIL]; }

    public static synchronized int askedPermission() { return counts[ASKED_BEFORE]; }

    public static synchronized int askedDetail() { return counts[ASKED_DETAIL]; }

    public static synchronized int notUnderstood() { return counts[NOT_UNDERSTOOD]; }

    /** Every sentence counted, of all four kinds: the Y in «فهمت X من Y لوحدي». */
    public static synchronized int total() {
        int t = 0;
        for (int k = 1; k <= KINDS; k++) t += counts[k];
        return t;
    }


    /**
     * Whether THIS turn is the one that asked a confirmation.
     *
     * <p>A confirmation left waiting from the turn before belongs to that turn: counting it again would turn the next
     * question - a missing hour, say - into "asked before running it", and the two numbers he hears would stop meaning
     * what they say. The app has three places a confirmation waits (a permission request, an assist offer, a message
     * offer), and this is the one rule all three go through.
     */
    public static boolean askedPermissionThisTurn(boolean waitingAtStart, boolean waitingNow) {
        return waitingNow && !waitingAtStart;
    }

    /** The turn in flight could not read the sentence. Cleared by {@link #begin()}. */
    public static synchronized void didNotGet() { didNotGetThisTurn = true; }

    public static synchronized boolean didNotGetNow() { return didNotGetThisTurn; }

    /** A new turn starts here: the flag belongs to the turn that set it, not to the next one. */
    public static synchronized void begin() { didNotGetThisTurn = false; }

    /**
     * The stored numbers, never lowered.
     *
     * <p>A stored number smaller than the one in memory is an older file, not a reset: the counts are cumulative and
     * nothing in the app clears them.
     */
    public static synchronized void load(int[] saved) {
        if (saved == null) return;
        for (int k = 1; k <= KINDS && k < saved.length; k++) if (saved[k] > counts[k]) counts[k] = saved[k];
    }

    public static synchronized int[] save() {
        int[] out = new int[KINDS + 1];
        System.arraycopy(counts, 0, out, 0, KINDS + 1);
        return out;
    }

    /**
     * The one line «عالم إنجوبيا» shows, or "" while there is nothing of his own to show.
     *
     * <p>Main, 24 December: a ratio about his own speech is not said to him before there is X and Y from his speech.
     * Until then the line does not exist, and no other number stands in for it.
     */
    public static synchronized String line() {
        int y = total(), x = done();
        if (x <= 0 || y <= 0) return "";
        return "فهمت " + num(x) + " من " + num(y) + " لوحدي · و" + num(askedBefore()) + " سألتك قبل ما أنفذ";
    }

    /** The digits as he reads them, so the line matches the rest of the screen. */
    public static String num(int n) {
        String s = Integer.toString(n);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            sb.append(ch >= '0' && ch <= '9' ? (char) ('\u0660' + (ch - '0')) : ch);
        }
        return sb.toString();
    }

    /** For a test that must start from zero: nothing in the app calls this, and the name says so. */
    public static synchronized void clearForTest() {
        for (int k = 0; k <= KINDS; k++) counts[k] = 0;
        didNotGetThisTurn = false;
    }
}
