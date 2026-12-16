package ai.ingobia.voice;

/**
 * A «و» stuck to the front of the first word: «وافتح واتساب» is one request joined to what came before, not a word the
 * app has never heard.
 *
 * <p>Measured, 16 December: of ten joined sentences, seven went silent - «وافتح واتساب» said nothing while «افتح
 * واتساب» opened it. Silence is the worst answer, so the joined form gets the reading of the word underneath it.
 *
 * <p>Why it died: the shape door read the joined «و» as a conjunction, so «وافتح واتساب» looked like two requests in one
 * breath and was refused whole. The word underneath is not a second request, so the joined form is read as its bare
 * form before the shape is decided.
 *
 * <p>The rule is guarded one way: the strip happens only when what is left starts with a request word. A real word that
 * begins with «و» - «واحد»، «وقت»، «وردة»، «وصلت» - is never cut in half.
 */
public final class Waw {

    private Waw() { }

    /** A «و» with a letter right after it, and enough left to be a word. */
    public static boolean glued(String s) {
        if (s == null) return false;
        String t = s.trim();
        if (t.length() < 3) return false;
        if (t.charAt(0) != 'و') return false;
        char next = t.charAt(1);
        return next != ' ' && next != '\t' && next != '\n';
    }

    /** The same sentence without the «و» stuck to the front. */
    public static String strip(String s) {
        if (!glued(s)) return s;
        String t = s.trim();
        return t.substring(1).trim();
    }

    /** The words a request can start with: what is left after the «و» has to be one of them. */
    static final String[] VERBS = {"افتح", "اقفل", "شغل", "وقف", "كلم", "اتصل", "رن", "ابعت", "ارسل", "نبهني",
        "فكرني", "روح", "امسح", "احذف", "قوللي", "قولي", "اعمل", "خلي", "صور", "سجل", "دور", "ابحث", "شوف",
        "هات", "نور", "طفي", "زود", "قلل", "حول", "افصل", "وصل", "اضف", "ضيف", "علمني", "فهمني"};

    static boolean startsWithVerb(String s) {
        String t = s == null ? "" : s.trim();
        if (t.length() == 0) return false;
        String[] tok = t.split("[^\\p{L}\\p{N}]+");
        if (tok.length == 0) return false;
        String first = Cover.norm(tok[0]);
        for (int i = 0; i < VERBS.length; i++) {
            if (first.equals(Cover.norm(VERBS[i]))) return true;
        }
        return false;
    }

    /**
     * The bare reading, but only when the sentence as heard leads nowhere and what is left starts with a request word.
     * Both halves matter: without the first, a sentence that works is never changed; without the second, a real word
     * beginning with «و» could be cut in half.
     */
    public static String maybe(String s) {
        if (!glued(s)) return s;
        String bare = strip(s);
        if (bare.length() == 0 || !startsWithVerb(bare)) return s;
        return bare;
    }
}
