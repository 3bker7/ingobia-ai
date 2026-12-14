package ai.ingobia.voice;

/**
 * A request with a placeholder where the thing should be: «دور على حاجة», «كلم حد», «افتح برنامج».
 *
 * <p>These are not commands yet, they are the shape of a command. The model reads «دور على حاجة» as a search
 * with full confidence because the grammar is complete; what is missing is the thing to search for. Acting on
 * it opens a search box with the words «حاجة» in it, and he sees the app do something wrong with a sentence he
 * never finished saying. The right answer is the question, not the action.
 *
 * <p>The rule: strip the verb and the preposition from the front, and if nothing is left, or what is left is a
 * placeholder word, the request has no object. Anything with a real word in it is left alone: «دور على قهوة»
 * is a search for coffee, and «افتح النور» is a capability, not a program.
 */
public final class Vague {

    /** The words that stand in for the thing he did not say. */
    static final String[] PLACEHOLDERS = {"حاجة", "حاجه", "حاجا", "حاجات", "شي", "شى", "شئ", "حاجة كده",
            "حد", "واحد", "حد ما", "برنامج", "التطبيق", "تطبيق", "برنامج كده",
            "معاد", "ميعاد", "وقت", "مكان", "حاجة تانية"};

    /** The verbs a request can start with, and the prepositions that carry no object of their own. */
    private static final String[] LEAD = {"ابحث", "دور", "شغل", "افتح", "كلم", "اتصل", "رن", "ابعت", "ابعث",
            "قول", "اعمل", "روح", "وريني", "اكتب", "سجل", "حط", "احسب", "نبهني", "فكرني", "احجز", "على", "علي", "الى", "عن", "في", "ب", "مع", "من", "ل", "عشان"};

    private Vague() { }

    /** True when the request has a placeholder or nothing where its object should be. */
    public static boolean of(String said) {
        String[] t = tokens(said);
        int i = 0;
        while (i < t.length && isLead(t[i])) i++;
        if (i >= t.length) return true;
        for (; i < t.length; i++) if (!isPlaceholder(t[i])) return false;
        return true;
    }

    /** True when one word is a placeholder, for the target a resolver is about to look up. */
    public static boolean word(String w) {
        String[] t = tokens(w);
        if (t.length == 0) return true;
        for (int i = 0; i < t.length; i++) if (!isPlaceholder(t[i])) return false;
        return true;
    }

    static boolean isPlaceholder(String w) {
        String bare = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
        for (int i = 0; i < PLACEHOLDERS.length; i++) {
            String p = norm(PLACEHOLDERS[i]);
            if (w.equals(p) || bare.equals(p)) return true;
        }
        return false;
    }

    static boolean isLead(String w) {
        for (int i = 0; i < LEAD.length; i++) if (w.equals(norm(LEAD[i]))) return true;
        return false;
    }

    static String[] tokens(String s) {
        String n = norm(s);
        return n.length() == 0 ? new String[0] : n.split("\\s+");
    }

    static String norm(String s) {
        String n = NameSlot.norm(Normalize.of(s == null ? "" : s)).trim();
        // the «ب» that sticks to the next word: «بحاجة» is «ب» + «حاجة»
        return n;
    }
}
