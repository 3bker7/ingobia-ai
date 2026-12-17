package ai.ingobia.voice;

/**
 * Whether a sentence names something to act on.
 *
 * <p>Owner's rule, 17 December, after three ordinary sentences were acted on: «قهوة الصبح أحسن من المسا» opened a
 * search, «تلاتة وأربعة» was worked out as a sum, and «بابا قال لي حاجة زي دي» opened an app. A sentence from
 * ordinary talk must stop. The rule he gave is not a list of the three sentences: a sentence with no clear goal -
 * an app by name, a person, a time, a number in a sum, a section - stops; a single word that is an app name passes.
 *
 * <p>So this asks, per intent, whether the thing that intent needs is actually there. A search needs a search, not
 * a topic mentioned in passing; a sum needs an operation, not two numbers said one after the other; opening needs
 * an app; a call needs a person; an alarm needs a time. When the answer is no, the app says nothing rather than
 * doing the nearest thing.
 */
public final class Goal {

    /** The words that ask for a search, as opposed to a topic being mentioned. */
    static final String[] SEARCH_ASKS = {"دور", "ابحث", "بحث", "فين", "هات", "وريني", "لاقي", "قولي"};

    private Goal() { }

    /**
     * Does this sentence carry what its intent needs? An intent this class does not know is left alone: this is a
     * floor under the three that acted wrongly, not a new reading of the sentence.
     */
    public static boolean enough(String intent, String said) {
        if (intent == null || said == null) return true;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        String padded = " " + n + " ";
        // a command verb in the sentence is a goal in itself: «شغل الفلاش» names the thing in its verb and object,
        // and the recogniser's mangled shapes still open with one. The talk verbs do not count - «بابا قال لي حاجة
        // زي دي» opens with a person saying something, which is not a request.
        String[] tok = n.split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            if (IntentRoute.verb(tok[i]) && !TALK_VERB(tok[i])) return true;
            // the recogniser's mangled verb: one letter away is still the verb
            if (!TALK_VERB(tok[i]) && nearVerb(tok[i])) return true;
        }
        if ("SEARCH".equals(intent)) {
            for (int i = 0; i < SEARCH_ASKS.length; i++) {
                if (padded.indexOf(" " + NameSlot.norm(Normalize.of(SEARCH_ASKS[i])) + " ") >= 0) return true;
            }
            return false;
        }
        if ("CALC".equals(intent)) return Calc.isSum(n);
        if ("OPEN".equals(intent)) return hasApp(n);
        if ("CALL".equals(intent) || "SEND".equals(intent)) return hasPerson(intent, n);
        if ("ALARM".equals(intent) || "TIMER".equals(intent) || "REMIND".equals(intent)
                || "CALENDAR".equals(intent)) return NextTime.has(n) || hasNumber(n);
        return true;
    }

    /** The verbs that report talk rather than ask for something. */
    static boolean TALK_VERB(String w) {
        String[] talk = {"قال", "قالت", "يقول", "بتقول", "قلت", "حكى", "بيحكي"};
        for (int i = 0; i < talk.length; i++) if (talk[i].equals(w)) return true;
        return false;
    }

    /** A verb the recogniser mangled by a letter or two: «شغل» heard as «سغل» is still the verb. */
    static boolean nearVerb(String w) {
        if (w.length() < 3) return false;
        String[] verbs = {"افتح", "شغل", "كلم", "اتصل", "ابعت", "احسب", "نبهني", "صحيني", "فكرني", "اكتب",
            "سجل", "انشر", "دور", "ابحث", "اقفل", "طفي", "علي", "وطي", "ضيف", "وريني"};
        for (int i = 0; i < verbs.length; i++) {
            if (Names.dist(w, verbs[i]) <= 1) return true;
        }
        return false;
    }

    /** An app by name, anywhere in the sentence: «افتح واتساب» is opening one. */
    static boolean hasApp(String n) {
        if (!KnownApps.loaded()) return false;
        String[] tok = n.split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            if (KnownApps.exact(tok[i])) return true;
            if (i + 1 < tok.length && KnownApps.exact(tok[i] + " " + tok[i + 1])) return true;
            // the mangled name: «واتساب بزنس» and «الواتسب» are the same app to the app's own reader
            if (KnownApps.close(tok[i]).length() > 0) return true;
        }
        return false;
    }

    /** A number said as digits or as a word: «٧ الصبح» is a time. */
    static boolean hasNumber(String n) {
        String d = Numbers.digits(n);
        for (int i = 0; i < d.length(); i++) if (d.charAt(i) >= '0' && d.charAt(i) <= '9') return true;
        String[] tok = n.split("\\s+");
        for (int i = 0; i < tok.length; i++) if (Calc.isSpoken(tok[i])) return true;
        return false;
    }

    /** A person in the sentence: the app's own reader of a call or a message fills the target, or it does not. */
    static boolean hasPerson(String intent, String n) {
        Command c = IntentRoute.from(intent, n);
        if (c == null || c.target == null) return false;
        String t = c.target.trim();
        if (t.length() == 0) return false;
        for (int i = 0; i < Vague.PLACEHOLDERS.length; i++) if (Vague.PLACEHOLDERS[i].equals(t)) return false;
        return true;
    }
}
