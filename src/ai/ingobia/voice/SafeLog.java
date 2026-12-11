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

    private SafeLog() { }

    /** One entry: a code, then any number of short ASCII tokens. Anything else is replaced by «?». */
    public static void add(String code, String... facts) {
        StringBuilder sb = new StringBuilder(token(code));
        if (facts != null) {
            for (int i = 0; i < facts.length; i++) {
                if (facts[i] == null) continue;
                sb.append(" · ").append(token(facts[i]));
            }
        }
        synchronized (LINES) {
            if (LINES.size() >= MAX) LINES.remove(0);
            LINES.add(sb.toString());
        }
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
