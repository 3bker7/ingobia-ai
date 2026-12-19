package ai.ingobia.voice;

/**
 * When a sentence is certainly a request with the thing left out.
 *
 * <p>The shapes are the ones that cannot be anything else: a placeholder word where the thing should be («حاجة»،
 * «حد»، «البرنامج»), a sentence that stops at its preposition («ابحث عن»، «احسب لي»), a reminder with a vague time
 * («فكرني في معاد»), a message with nobody to send it to, and a timer with no time. It is measured on the held-out
 * «ask» rows (21 of 21) and it is only ever asked <em>after</em> the classifier has had its say: a command with a
 * wrong letter must stay a command (17 December).
 */
public final class AskWhen {

    private AskWhen() { }

    static final String[] PLACEHOLDER = {"حاجه", "حد", "البرنامج", "برنامج", "التطبيق", "تطبيق", "البرامج", "حدا"};
    static final String[] STOP_AT = {"عن", "على", "علي", "في", "لي", "ب"};
    static final String[] VERBS = {"افتح", "شغل", "كلم", "رن", "ابعت", "بعت", "احسب", "اكتب", "سجل", "حط",
            "دور", "ابحث", "فكرني", "نبهني", "اضرب", "وريني", "قفل", "اطفي", "علي", "وطي", "ضيف"};
    static final String[] MESSAGE = {"رساله", "مسج"};
    static final String[] TIMER = {"مؤقت", "عداد"};

    /** True when the sentence certainly names no thing to act on. */
    public static boolean sure(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length == 0 || t[0].length() == 0) return false;
        // «وريني» on its own is a verb that shows something with nothing to show: it is a question too
        if (t.length == 1 && contains(SHOW, t[0])) return true;
        // «اضرب» و«حط» on their own: the verb is there and the thing is not
        if (t.length == 1 && contains(VERBS, bare(t[0]))) return true;
        boolean hasVerb = false;
        for (int i = 0; i < t.length; i++) if (contains(VERBS, bare(t[i]))) { hasVerb = true; break; }
        if (!hasVerb) return false;
        for (int i = 0; i < t.length; i++) if (contains(PLACEHOLDER, bare(t[i]))) return true;
        if (t.length >= 2 && contains(STOP_AT, bare(t[t.length - 1]))) return true;
        if ((contains(t, "فكرني") || contains(t, "نبهني")) && (contains(t, "معاد") || contains(t, "ميعاد"))) return true;
        if (contains(MESSAGE, bare(t[t.length - 1]))) return true;
        if (contains(TIMER, bare(t[t.length - 1]))) {
            for (int i = 0; i < t.length; i++) {
                for (int c = 0; c < t[i].length(); c++) {
                    if (t[i].charAt(c) >= '0' && t[i].charAt(c) <= '9') return false;
                }
            }
            return true;
        }
        return false;
    }

    /**
     * The placeholders that stand for a person or a thing and nothing else. «البرنامج» and «التطبيق» are not here:
     * «افتح برنامج واتساب» names an app and only looks like a placeholder (measured: PartsTest caught it).
     */
    static final String[] STRONG = {"حاجه", "حد", "حدا"};

    /** «وريني» on its own: a verb that shows something, with nothing said to show. */
    static final String[] SHOW = {"وريني", "وريهم", "وريه"};

    /** The sentence is the show verb and nothing else: «وريني»، «وريهم»، «وريه». */
    public static boolean onlyShow(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        return t.length == 1 && contains(SHOW, t[0]);
    }

    /**
     * True when the sentence names a placeholder instead of the thing, whoever scored it.
     *
     * <p>Measured 17 December: «رن على حد» was answered as a call, «كلم حد» as a call, «فكرني في معاد» as a
     * reminder and «وريني» opened an app, because the model was sure of the verb and the gate above asks only
     * when the score is low. A whole word that is a placeholder is not something a wrong letter produces, so it
     * settles the question on its own - and a command with a damaged letter still carries no placeholder.
     */
    public static boolean namesNoThing(String said) {
        if (said == null) return false;
        String[] t = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
        if (t.length == 0 || t[0].length() == 0) return false;
        if (t.length == 1 && contains(SHOW, t[0])) return true;
        for (int i = 0; i < t.length; i++) if (contains(STRONG, bare(t[i]))) return true;
        if ((contains(t, "فكرني") || contains(t, "نبهني")) && (contains(t, "معاد") || contains(t, "ميعاد"))) return true;
        return false;
    }

    static boolean contains(String[] list, String w) {
        String n = NameSlot.norm(Normalize.of(w == null ? "" : w)).trim();
        for (int i = 0; i < list.length; i++) {
            if (NameSlot.norm(Normalize.of(list[i])).trim().equals(n)) return true;
        }
        return false;
    }

    static String bare(String w) {
        if (w == null) return "";
        return w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
    }
}
