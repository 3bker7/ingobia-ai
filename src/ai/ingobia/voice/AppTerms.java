package ai.ingobia.voice;

/**
 * Row 17: the words that mean an action inside an app, where the same word means different things in different
 * apps. His example: «اشنر» is share or upload, and which one depends on where he is standing.
 *
 * <p>Measured on 14 December, before this class: «اشنر» was nothing to the parser at all, and the intent model
 * guessed NOTE, VOLUME and CALL on «اشنر الصورة» / «ارفع الصورة» / «شير الصورة» - three different answers for one
 * meaning, none of them right. A word like this cannot be left to a classifier that has never been told what it
 * means.
 *
 * <p>The table is data, and it is deliberately small: a term, the app it belongs to ("" for any app), and the
 * action it names. Two rules come with it:
 * <ul>
 *   <li><b>an unknown term means nothing</b> - it does not fall through to a guess;</li>
 *   <li><b>a term that means two different things in two apps is ambiguous</b>, and the answer is to ask which
 *       app he means rather than to pick one.</li>
 * </ul>
 *
 * <p>What this class is not, yet: it does not act. The app has five step verbs (CALL, OPEN, STATUS, SEND, SEARCH)
 * and none of them is "share a picture in this app", so turning a term into a step needs a new verb and a route
 * step that can carry it. That is the next half of the row, and it is a design decision rather than a table.
 */
public final class AppTerms {

    private AppTerms() { }

    public static final String SHARE = "SHARE";
    public static final String UPLOAD = "UPLOAD";
    public static final String POST = "POST";
    public static final String SEARCH = "SEARCH";
    public static final String SEND_FILE = "SEND_FILE";

    /** term | package ("" = any app) | what it means there. */
    public static final String[][] TERMS = {
            {"اشنر", "", SHARE},
            {"شير", "", SHARE},
            {"شير", "com.facebook.katana", POST},
            {"ارفع", "", UPLOAD},
            {"ارفع", "com.whatsapp", SEND_FILE},
            {"نزل", "", UPLOAD},
            {"بوست", "", POST},
            {"دور", "", SEARCH}
    };

    /**
     * What this term means in this app, or "" when it means nothing there. A term listed for the app wins over the
     * general one; a term that means two different things across apps and names none of them returns "".
     */
    public static String meaning(String term, String pkg) {
        String t = key(term);
        if (t.length() == 0) return "";
        String p = pkg == null ? "" : pkg.trim();
        String specific = "";
        String general = "";
        String other = "";
        for (int i = 0; i < TERMS.length; i++) {
            if (!t.equals(key(TERMS[i][0]))) continue;
            String rowPkg = TERMS[i][1];
            if (rowPkg.length() > 0 && rowPkg.equals(p)) specific = TERMS[i][2];
            else if (rowPkg.length() == 0) general = TERMS[i][2];
            else other = TERMS[i][2];
        }
        if (specific.length() > 0) return specific;
        if (general.length() > 0) return general;
        return other;
    }

    /** Whether the term means two different things depending on the app, so the app has to ask which one. */
    public static boolean ambiguous(String term) {
        String t = key(term);
        if (t.length() == 0) return false;
        String first = "";
        for (int i = 0; i < TERMS.length; i++) {
            if (!t.equals(key(TERMS[i][0]))) continue;
            if (first.length() == 0) { first = TERMS[i][2]; continue; }
            if (!first.equals(TERMS[i][2])) return true;
        }
        return false;
    }

    /** Every term in the table, for the log line that says what this layer knows. */
    public static int size() { return TERMS.length; }

    private static String key(String w) {
        if (w == null) return "";
        return NameSlot.norm(Normalize.of(w)).trim();
    }
}
