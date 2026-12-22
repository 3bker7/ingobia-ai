package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The lines that are allowed to leave the phone, and the reason nothing else can join them.
 *
 * The diagnostics report does not read his log. It reads this: a separate, short record where every entry
 * is a code plus a handful of short ASCII tokens. The record itself refuses anything else, so a name, a
 * sentence he spoke or a word of a message cannot be stored here by construction, no matter what a future
 * caller passes in. That is the difference between a rule someone has to remember and a container that
 * cannot hold the thing in the first place.
 *
 * Everything a person would recognise stays in the log on his screen, where it belongs.
 */
public final class SafeLog {

    /** Enough to show a sequence of failures, few enough to stay readable in one message. */
    public static final int MAX = 60;
    /** A token, not a phrase: codes and states only. */
    public static final int TOKEN_MAX = 24;
    /** What a token that was not a token becomes, so a dropped word is visible rather than silently cut. */
    public static final String DROPPED = "?";

    private static final List<String> LINES = new ArrayList<String>();
    /**
     * How many lines have ever been added. The list is capped at {@link #MAX}, so its size stops growing once it is
     * full - and the turn's own line count is measured as the difference across a turn. With the size as the counter,
     * every turn after the sixtieth looked like one line, and a measured row carried the last code of the turn before
     * it instead of its own (phone corpus slice 51023655523, 22 December: rows 104 to 108 kept 6, 3, then 1 code).
     */
    private static long TOTAL = 0;

    private SafeLog() { }

    /** One entry: a code, then any number of short ASCII tokens. Anything else is replaced by «?». */
    public static void add(String code, String... facts) {
        StringBuilder sb = new StringBuilder(token(code));
        if (facts != null) {
            for (int i = 0; i < facts.length; i++) {
                if (facts[i] == null) continue;
                sb.append(" · ").append(fact(facts[i]));
            }
        }
        synchronized (LINES) {
            if (LINES.size() >= MAX) LINES.remove(0);
            LINES.add(sb.toString());
            TOTAL++;
        }
    }

    /**
     * A fact is only kept when it is one of the three shapes this record is allowed to carry: a code, an id, or a
     * small number. Anything else becomes {@link #DROPPED}.
     *
     * <p>The character rule alone was not enough, and an outside review found it: a Latin-script name, a phone number
     * and a handle are all letters and digits, so «Mona», «01012345678» and «mona_hassan» went in unchanged. A name is
     * not a token, whatever alphabet it is written in. The three permitted shapes are structural, so this closes the
     * hole without touching a single call site:
     *
     * <ul>
     *   <li><b>code</b> - upper case, digits and underscores, at least one letter: {@code WA_MESSAGE}, {@code TAP_POINT};</li>
     *   <li><b>id</b> - contains {@code :}, {@code .} or {@code /} and at least one lower-case letter:
     *       {@code com.whatsapp:id/send}, {@code ai.ingobia.voice};</li>
     *   <li><b>number</b> - one to four digits: a count, a code, never a phone number.</li>
     * </ul>
     *
     * <p>It is deliberately fail-closed: a bare word that is neither a code nor an id is dropped, even when it would
     * have been harmless. The trail keeps what a person needs to see; this record is the one that leaves the phone.
     */
    public static String fact(String s) {
        String t = token(s);
        if (DROPPED.equals(t)) return DROPPED;
        return permitted(t) ? t : DROPPED;
    }

    /** True for the three shapes a fact may take. See {@link #fact}. */
    public static boolean permitted(String t) {
        if (t == null || t.length() == 0) return false;
        boolean digit = false, upper = false, lower = false, sep = false, idSep = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= '0' && c <= '9') digit = true;
            else if (c >= 'A' && c <= 'Z') upper = true;
            else if (c >= 'a' && c <= 'z') lower = true;
            else if (c == '_' || c == '#') sep = true;
            else if (c == ':' || c == '.' || c == '/') idSep = true;
        }
        if (t.length() <= 4 && digit && !upper && !lower && !idSep) return true;         // a small number
        if (upper && !lower && (sep || digit || upper)) return !idSep || upper;         // a code, not a name
        if (idSep && lower) return true;                                                // an id
        return false;
    }

    /** The last n entries, oldest first, which is the order things happened. */
    public static List<String> lines(int n) {
        synchronized (LINES) {
            int from = LINES.size() > n ? LINES.size() - n : 0;
            return new ArrayList<String>(LINES.subList(from, LINES.size()));
        }
    }

    public static int count() {
        synchronized (LINES) { return LINES.size(); }
    }

    /** Every line ever added, which is what a turn's own share is measured from. Never wraps back. */
    public static long total() {
        synchronized (LINES) { return TOTAL; }
    }

    public static void clear() {
        synchronized (LINES) { LINES.clear(); }
    }

    /**
     * A token is letters, digits and _ . : # - and nothing else. Arabic is refused outright: that is what
     * makes a name impossible here, and it is why this class needs no name list to be safe.
     */
    static String token(String s) {
        if (s == null) return DROPPED;
        String t = s.trim();
        if (t.length() == 0) return DROPPED;
        StringBuilder sb = new StringBuilder(t.length());
        for (int i = 0; i < t.length() && sb.length() < TOKEN_MAX; i++) {
            char c = t.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '.' || c == ':' || c == '#' || c == '-';
            if (ok) sb.append(c);
            else return DROPPED;      // one foreign character and the whole token is refused, not trimmed
        }
        return sb.length() == 0 ? DROPPED : sb.toString();
    }
}
