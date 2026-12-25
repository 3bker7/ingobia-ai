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
            // «معاد» و«ميعاد» كانوا هنا، والكلمة الواحدة كانت تلات حاجات في الكود: كلمة ناقصة، واسم برنامج، وفعل
            // كتابة. فجملة هدفها «معاد» كانت بتتحسب طلب ناقص وتتسأل (Muse's review, 17 December: H35، H36، H40).
            // الميعاد حاجة، مش كلمة ناقصة.
            "وقت", "مكان", "حاجة تانية", "تانية", "تاني",
            "تطبيقات", "برامج"};

    /** The verbs a request can start with, and the prepositions that carry no object of their own. */
    private static final String[] LEAD = {"ابحث", "دور", "شغل", "افتح", "كلم", "اتصل", "رن", "ابعت", "ابعث",
            "قول", "اعمل", "روح", "وريني", "اكتب", "سجل", "حط", "احسب", "نبهني", "فكرني", "احجز", "على", "علي", "الى", "عن", "في", "ب", "مع", "من", "ل", "لي", "لى", "عشان"};

    private Vague() { }

    /** True when the request has a placeholder or nothing where its object should be. */
    public static boolean of(String said) {
        String[] t = tokens(said);
        // a carrying word is skipped wherever it sits, not only at the front: «شغل حاجة من التطبيقات» is «حاجة» with
        // a preposition in it, and the old front-only skip let the «من» count as the thing he asked for - the model
        // read OPEN, the app opened a program called that, and the row sat in the wrong column (phone corpus row 30,
        // 22 December). This is the same rule word() already applies to a command's target.
        for (int i = 0; i < t.length; i++) {
            if (isLead(t[i])) continue;
            if (!isPlaceholder(t[i])) return false;
        }
        return true;
    }

    /**
     * True when a command the parser read confidently still has no thing in it: «افتح حاجة» is an OPEN of
     * «حاجة», «كلم حد» a CALL of «حد». The parser is complete and the request is not, so the app asks. A
     * capability is not a placeholder: «اطفي النور» carries an id, not a word.
     */
    public static boolean noObject(Command c) {
        if (c == null) return false;
        if (c.type == Command.OPEN_APP && Utilities.isCapabilityId(c.target)) return false;
        boolean needs = c.type == Command.CALL || c.type == Command.DIAL || c.type == Command.OPEN_APP
                || c.type == Command.SEARCH_IN || c.type == Command.WA_MESSAGE;
        if (!needs) return false;
        // a pronoun is not a name (main, 25 December): «اتصل بيه» points at a person the sentence never named, and
        // reading «بيه» as the name rang whoever the phone had by that spelling. The app asks «أكلم مين؟» - the same
        // answer it already gives «كلمني». The rule lives in PronounTarget, so it holds for every pronoun it knows.
        if ((c.type == Command.CALL || c.type == Command.DIAL) && PronounTarget.isThePronoun(c.raw, c.target)) return true;
        return word(c.target);
    }

    /**
     * True when the words name nothing, for the target a resolver is about to look up.
     *
     * <p>The carrying words are skipped the way {@link #of} skips them: «حاجة من التطبيقات» is «حاجة» with a
     * preposition in it, and comparing every word with the placeholder list made «من» look like a real thing, so
     * «شغل حاجة من التطبيقات» opened an app called that (measured 17 December, the last wrong row of the «ask»
     * family). A word that carries no object cannot make a placeholder into a name.
     */
    public static boolean word(String w) {
        String[] t = tokens(w);
        if (t.length == 0) return true;
        boolean any = false;
        for (int i = 0; i < t.length; i++) {
            if (isLead(t[i])) continue;
            if (!isPlaceholder(t[i])) return false;
            any = true;
        }
        // and a word that carries nothing is not an object either: «شغل من» has no thing in it, so a target made of
        // one preposition is a missing object, not a name (main, 22 December: make sure a check stops any carrying
        // word from becoming a target, not just the one sentence)
        return true;
    }

    /**
     * The placeholder words as the comparer needs them: normalised once, with the «ب» and «ل» the parser puts in
     * front of them. It was computed inside the loop at first, and the ethics check - which asks this of every
     * sentence - went from under a millisecond to 1.6 of them (EthicsTest caught it).
     */
    private static final java.util.Set<String> PLACE = build();

    private static java.util.Set<String> build() {
        java.util.Set<String> out = new java.util.HashSet<String>();
        for (int i = 0; i < PLACEHOLDERS.length; i++) {
            String p = norm(PLACEHOLDERS[i]);
            out.add(p);
            out.add("ب" + p);
            out.add("ل" + p);
        }
        return out;
    }

    static boolean isPlaceholder(String w) {
        if (PLACE.contains(w)) return true;
        String bare = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
        // the parser hands back «برنامج» as «رنامج»: the «ب» at the front is read as a preposition, so the
        // word is compared with its «ب» put back as well (measured: «كلم برنامج» was still a call)
        return PLACE.contains(bare) || PLACE.contains("ب" + w) || PLACE.contains("ل" + w)
                || PLACE.contains("ب" + bare) || PLACE.contains("ل" + bare);
    }

    /**
     * The words that carry no object of their own: the verbs a request can open with and the prepositions inside it.
     * Exposed so the check can hold the whole list rather than one sentence - a preposition that becomes a target is
     * how «شغل حاجة من التطبيقات» opened a program called «من» (main's order, 22 December).
     */
    public static String[] carryingWords() {
        return LEAD.clone();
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
