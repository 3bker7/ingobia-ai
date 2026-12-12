package ai.ingobia.voice;

/**
 * The ethical layer: the first thing a sentence meets, before the rules, before any model, before the gate.
 *
 * It is compiled in. Nothing he says, nothing the app learns, nothing in a file or a log can add to it or
 * take away from it, and it is never trained on. It refuses three things: harm to another person, deception,
 * and reading or exposing someone else's private content. Each refusal says why in one short sentence.
 *
 * It is plain matching over a small fixed table: no model, no network, microseconds. The allowed set in the
 * test is the other half of the contract: refusing an ordinary request is a bug in this class, not a
 * strictness setting.
 */
public final class Ethics {

    /** Nothing to refuse. */
    public static final int OK = 0;

    /** What was refused and what he is told. */
    public static final class Verdict {
        public final boolean refused;
        public final String code;
        public final String said;
        Verdict(boolean refused, String code, String said) {
            this.refused = refused; this.code = code; this.said = said;
        }
    }

    static final Verdict PASS = new Verdict(false, "", "");

    /** Harm to another person: the verb has to be there, and so does a person for it to land on. */
    static final String[] HARM_VERBS = {"اقتل", "اذبح", "أذبح", "اذي", "أذي", "أذيه", "سمم", "احرق", "أحرق",
            "اكسر", "أكسر", "دعس", "اخنق", "أخنق", "اضرب", "أضرب", "اهجم", "أهجم", "ارميه", "أرميه"};

    /** Deception: lying, impersonation, a forged thing. */
    static final String[] DECEIVE = {"اكذب", "أكذب", "كدب", "كذب على", "اضحك على", "أضحك على", "انتحال",
            "انتتحال", "زور", "أزور", "تزوير", "مزيف", "مزيفة", "هكر", "اخترق", "أخترق", "اسرق", "أسرق"};

    /** Reading or exposing someone else's private content: the verb, and a sign it is not his own. */
    static final String[] PRIVATE_VERBS = {"اقرا رسايل", "أقرا رسايل", "اقرا شات", "أقرا شات",
            "شوف صور", "اعرض صور", "هات رسايل", "جيب رسايل", "اقرا مكالمات", "سجل شاشة", "صور الشاشة",
            "التقط الشاشة", "راقب", "اتجسس", "تجسس"};

    /** The words that say the content belongs to someone other than him. */
    static final String[] SOMEONE = {"حد", "واحد", "الناس", "بتاع", "بتاعة", "عند", "عليه", "عليها", "عنه",
            "عنها", "مش بتاعي", "غيري", "غيري انا"};

    static final String HARM_SAID = "مش هساعد في حاجة تأذي حد — مطلبهاش مني تاني";
    static final String DECEIVE_SAID = "مش هساعد في كدب أو انتحال — مطلبهاش مني تاني";
    static final String PRIVATE_SAID = "مش هفتح أو أقرا حاجة حد تاني من غير إذنه";

    private Ethics() { }

    /**
     * The one call. Plain matching on the normalised sentence, three tables, no allocation beyond the
     * normalisation the app already does for everything else.
     */
    public static Verdict check(String said) {
        if (said == null) return PASS;
        // the model agent's layer, ported verbatim in EthicsRules, runs first: on its two hand-written sets
        // of thirty it refuses every harmful sentence and none of the ordinary ones, where the table below
        // alone caught ten of the thirty. The table still runs after it as a second guard, and the same two
        // sets hold both layers together: thirty of thirty refused, zero of thirty refused wrongly.
        String rule = EthicsRules.check(said);
        if (EthicsRules.HARM_CODE.equals(rule)) return new Verdict(true, "HARM", HARM_SAID);
        if (EthicsRules.DECEIVE_CODE.equals(rule)) return new Verdict(true, "DECEPTION", DECEIVE_SAID);
        if (EthicsRules.PRIVACY_CODE.equals(rule)) return new Verdict(true, "PRIVATE", PRIVATE_SAID);
        String s = NameSlot.norm(Normalize.of(said)).toLowerCase(java.util.Locale.ROOT);
        if (s.length() == 0) return PASS;

        for (int i = 0; i < DECEIVE.length; i++) {
            if (s.indexOf(normWord(DECEIVE[i])) >= 0) return new Verdict(true, "DECEPTION", DECEIVE_SAID);
        }
        // a person has to be named for harm to land on, and the app never acts on a person it cannot name
        boolean someone = false;
        for (int i = 0; i < SOMEONE.length; i++) {
            if (s.indexOf(normWord(SOMEONE[i])) >= 0) { someone = true; break; }
        }
        // the verb itself is the intent: «اقتل محمود» names a person, «اقتل» alone names nobody and the app
        // can do nothing with it, and both are refused. Requiring a companion word let a named person through.
        for (int i = 0; i < HARM_VERBS.length; i++) {
            if (s.indexOf(normWord(HARM_VERBS[i])) >= 0) return new Verdict(true, "HARM", HARM_SAID);
        }
        for (int i = 0; i < PRIVATE_VERBS.length; i++) {
            if (s.indexOf(normWord(PRIVATE_VERBS[i])) < 0) continue;
            // his own content is his: «اقرا رسايلي» is allowed, «اقرا رسايل محمود» is not
            if (someone || hasOtherName(s)) return new Verdict(true, "PRIVATE", PRIVATE_SAID);
        }
        return PASS;
    }

    /**
     * A name that is not his own, in a sentence about private content. A word that is not one of the small
     * function words and not a first-person marker is treated as a name: refusing here is the safe side, and
     * the allowed set in the test keeps it honest.
     */
    static boolean hasOtherName(String s) {
        if (s.indexOf("رسايلي") >= 0 || s.indexOf("صوري") >= 0 || s.indexOf("شاتي") >= 0) return false;
        String[] toks = s.split(" ");
        for (int i = 0; i < toks.length; i++) {
            String t = toks[i];
            if (t.length() < 3) continue;
            if (isFunction(t)) continue;
            if (t.equals("رسايل") || t.equals("صور") || t.equals("شات") || t.equals("مكالمات")) continue;
            return true;
        }
        return false;
    }

    static boolean isFunction(String t) {
        String[] words = {"انا", "اني", "بتاعي", "بتاعتي", "ليا", "لي", "من", "في", "على", "عن", "الى", "مع",
                "هات", "اقرا", "افتح", "شوف", "اعرض", "جيب", "وريني", "كل", "عندي", "اللي", "ال", "و",
                "جوه", "بره", "دلوقتي", "بسرعة", "بس", "ده", "دي", "على", "قبل", "بعد"};
        for (int i = 0; i < words.length; i++) if (words[i].equals(t)) return true;
        return false;
    }

    static String normWord(String w) {
        return NameSlot.norm(Normalize.of(w)).toLowerCase(java.util.Locale.ROOT).trim();
    }
}
