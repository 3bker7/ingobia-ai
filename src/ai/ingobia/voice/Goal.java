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
    static final String[] SEARCH_ASKS = {"دور", "دورلي", "ابحث", "ابحثلي", "بحث", "فين", "هات", "هاتلي",
        "وريني", "لاقي", "قولي"};

    /** The words that ask for something to be written down. */
    static final String[] NOTE_ASKS = {"اكتب", "اكتبلي", "اكتبليها", "سجل", "سجلها", "سجلي", "دون", "دوّن",
        "خلي بالك", "خد بالك", "نوته", "ملاحظه", "ملاحظة", "افتكر", "فاكر"};

    /** The words that ask for a calculation. Two numbers side by side are not a request for one. */
    static final String[] CALC_ASKS = {"احسب", "احسبها", "احسبلي", "كام", "كم", "كامه", "قد ايه", "قد إيه",
        "يساوي", "اطرح", "اضرب", "اقسم", "حسبة", "حساب",
        // the operation itself, written or said: «تسعه وتلاتين زايد واحد وستين» is a sum with no verb in it
        "زايد", "زائد", "ناقص", "ضرب", "قسمة", "مقسوم", "على", "علي", "في"};

    private Goal() { }

    /**
     * Does this sentence carry what its intent needs? An intent this class does not know is left alone: this is a
     * floor under the three that acted wrongly, not a new reading of the sentence.
     */
    public static boolean enough(String intent, String said) {
        if (intent == null || said == null) return true;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        // three narrow rules, one reason each (owner's decision, 17 December): the verb that justifies the action
        // has to be in the sentence. Not a general "does this have a goal" - that one cost 27 real requests.
        if ("SEARCH".equals(intent)) return hasAny(n, SEARCH_ASKS) || asks(n);
        if ("CALC".equals(intent)) return Calc.isSum(n) || hasAny(n, CALC_ASKS) || asks(n);
        if ("OPEN".equals(intent)) return hasApp(n);
        // a note needs a note verb: «عايز ابعت واتس لـالمدير» came back from the model as a note and was written
        // down, when the sentence is a message to somebody the book does not know and the answer is a question
        // («أبعت لمين؟»), not something saved (found 21 December, the sixth held-out seed). Same shape as the three
        // rules above: the verb that justifies the action has to be in the sentence.
        if ("NOTE".equals(intent)) return hasAny(n, NOTE_ASKS) || asks(n);
        return true;
    }

    /** A question mark, said or written: «الفلاش مفتوح؟» is a question whatever the model calls it. */
    static boolean asks(String n) {
        return n.indexOf('?') >= 0 || n.indexOf('؟') >= 0;
    }

    static boolean hasAny(String n, String[] words) {
        String padded = " " + n + " ";
        for (int i = 0; i < words.length; i++) {
            if (padded.indexOf(" " + NameSlot.norm(Normalize.of(words[i])) + " ") >= 0) return true;
        }
        // the recogniser's mangled word: «دوّر» heard as «دور» is the same ask one letter apart
        String[] tok = n.split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            if (tok[i].length() < 3) continue;
            for (int k = 0; k < words.length; k++) {
                if (Names.dist(tok[i], NameSlot.norm(Normalize.of(words[k]))) <= 1) return true;
            }
        }
        return false;
    }

    /** An app by name: a whole word or a whole two-word name, never a part of one. */
    static boolean hasApp(String n) {
        if (!KnownApps.loaded()) return false;
        String[] tok = n.split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            if (KnownApps.exact(tok[i])) return true;
            if (i + 1 < tok.length && KnownApps.exact(tok[i] + " " + tok[i + 1])) return true;
            // the name the recogniser mangled by a letter or two is still that app, by the app's own reader
            if (KnownApps.close(tok[i]).length() > 0) return true;
        }
        return false;
    }
}
