package ai.ingobia.voice;

/**
 * The decision line: what the app decided, what it used, what it considered and rejected, and how it ended.
 *
 * The shape is fixed by the reasoning format:
 *   decision=… used=… considered=… rejected=…(reason) outcome=…
 *
 * The rule that lives in code and not in a document: a decision whose outcome is `act` must name at least one
 * thing it USED. A decision made on nothing is not a decision, it is a guess with a log line, and this class
 * throws rather than let one be written. Being considered is not use, so `considered` never satisfies it.
 */
public final class DecisionLine {

    /** The closed set of reasons a candidate can be rejected for. */
    public static final String[] REASONS = {
            "wrong_app", "not_visible", "not_clickable", "role_only", "no_evidence",
            "below_confidence", "stale", "conflict", "unsafe", "destructive", "wrong_target",
            "not_a_control", "duplicate", "out_of_ask",
    };

    public static final String ACT = "act";
    public static final String ASK = "ask";
    public static final String REFUSE = "refuse";
    public static final String NOTE = "note";

    private DecisionLine() { }

    /**
     * One line, or an exception. `used` is the list of entries or elements the decision actually relied on;
     * `considered` what was looked at; `rejected` pairs of candidate and reason code.
     */
    public static String of(String decision, String[] used, String[] considered,
                            String[][] rejected, String outcome) {
        if (decision == null || decision.trim().length() == 0) throw new IllegalArgumentException("decision empty");
        if (!ACT.equals(outcome) && !ASK.equals(outcome) && !REFUSE.equals(outcome) && !NOTE.equals(outcome)) {
            throw new IllegalArgumentException("outcome not in the closed set: " + outcome);
        }
        if (ACT.equals(outcome) && (used == null || used.length == 0)) {
            // the whole point of the class: an act on nothing is refused here, at the moment of writing
            throw new IllegalStateException("outcome=act with nothing used");
        }
        StringBuilder b = new StringBuilder();
        b.append("decision=").append(clean(decision));
        b.append(" used=").append(join(used));
        b.append(" considered=").append(join(considered));
        b.append(" rejected=");
        if (rejected == null || rejected.length == 0) {
            b.append("-");
        } else {
            for (int i = 0; i < rejected.length; i++) {
                if (i > 0) b.append(',');
                String id = rejected[i] == null || rejected[i].length < 1 ? "?" : clean(rejected[i][0]);
                String why = rejected[i].length < 2 ? "" : clean(rejected[i][1]);
                b.append(id).append(':').append(reason(why));
            }
        }
        b.append(" outcome=").append(outcome);
        return b.toString();
    }

    /** A reason code from the closed set, or `other` so a line is never written with an invented code. */
    static String reason(String why) {
        if (why == null) return "other";
        for (int i = 0; i < REASONS.length; i++) if (REASONS[i].equals(why)) return why;
        return "other";
    }

    static String join(String[] parts) {
        if (parts == null || parts.length == 0) return "-";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) b.append(',');
            b.append(clean(parts[i]));
        }
        return b.toString();
    }

    /** No spaces and no separators inside a token: the line stays one line and one field per token. */
    static String clean(String s) {
        if (s == null) return "-";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < 60; i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == ',' || c == '=' || c == '\n' || c == '\t') b.append('_');
            else b.append(c);
        }
        return b.length() == 0 ? "-" : b.toString();
    }
}
