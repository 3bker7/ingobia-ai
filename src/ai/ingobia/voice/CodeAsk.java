package ai.ingobia.voice;

/**
 * Does this sentence ask for code? One narrow question, asked before the router, and nothing else.
 *
 * It exists because of one sentence: «اكتب سكريبت يبعت رسالة» used to reach SEND and try to send a message,
 * when what he wanted was a script. A request for code is not a request to act, so it has to be recognised
 * before any action is chosen.
 *
 * The rule is a token scan over a fixed list, with the Arabic article and glued prepositions stripped, so «الكود»
 * and «بالكود» and «سكريبت» all count while «احسب» and «ابعت رسالة» do not. It is deliberately narrow: a false
 * positive here would take a real command away from the router, which is worse than missing a code request.
 */
public final class CodeAsk {

    /** Latin words, matched whole so "api" does not fire on "capital". */
    private static final String[] LATIN = {
            "json", "html", "css", "javascript", "js", "python", "py", "endpoint", "api", "sql", "regex", "xml"
    };

    /** Arabic words, matched after the article and glued prepositions are stripped. */
    private static final String[] ARABIC = {
            "كود", "كودينج", "سكريبت", "فنكشن", "تاج", "ستايل", "برمجه", "برمجة"
    };

    /** What he hears instead of an action: the request is understood, and it is not something the phone does. */
    public static final String LINE = "دي حاجة كود مش أمر على التليفون — قولي عايز أعمل إيه بالظبط";

    private CodeAsk() { }

    /** True when the sentence asks for code, a script, a function, a tag or a style. */
    public static boolean is(String heard) {
        String text = ArabicText.normText(heard == null ? "" : heard).toLowerCase(java.util.Locale.US);
        if (text.trim().length() == 0) return false;
        String[] tokens = text.split("[^\\p{L}\\p{N}_]+");
        for (String raw : tokens) {
            if (raw.length() == 0) continue;
            /* the word itself first, then with the article and glued prepositions taken off: «فنكشن» starts with
               ف but is not «ف» + «نكشن», so stripping first would have lost it */
            if (matches(raw)) return true;
            String t = strip(raw);
            if (t.length() > 0 && !t.equals(raw) && matches(t)) return true;
        }
        return false;
    }

    private static boolean matches(String t) {
        for (String w : LATIN) if (t.equals(w)) return true;
        for (String w : ARABIC) if (t.equals(w)) return true;
        return false;
    }

    /**
     * The Arabic article and one glued preposition, taken off the front: «الكود» and «بالكود» and «وسكريبت» all
     * become the word itself. Only the front is touched, so «مكود» or «كوده» are left alone.
     */
    static String strip(String t) {
        String s = t;
        for (int pass = 0; pass < 2; pass++) {
            if (s.length() > 3 && (s.startsWith("وال") || s.startsWith("بال") || s.startsWith("كال") || s.startsWith("فال"))) {
                s = s.substring(3);
            } else if (s.length() > 3 && s.startsWith("ال")) {
                s = s.substring(2);
            } else if (s.length() > 3 && (s.startsWith("و") || s.startsWith("ب") || s.startsWith("ك") || s.startsWith("ل") || s.startsWith("ف"))) {
                String rest = s.substring(1);
                if (rest.startsWith("ال") && rest.length() > 3) rest = rest.substring(2);
                s = rest;
            }
        }
        return s;
    }
}
