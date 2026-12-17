package ai.ingobia.voice;

/**
 * When the first verb of the sentence settles a tie.
 *
 * <p>«اكتب في الملاحظات أكلم صاحب الشغل» carries two requests' worth of words - «اكتب» and «أكلم» - so the model
 * scored them equally and refused, which is right in general and wrong here: the sentence starts with the verb that
 * decides what it is, and the rest is what he wants written. Measured 17 December on the third family: the same
 * shape refused for notes, reminders and calls.
 *
 * <p>Only a sentence the model already recognised something in (`score` at least one owned word) is read this way:
 * a sentence it understood nothing of stays a refusal, because a first word is not a meaning.
 */
public final class LeadVerb {

    private LeadVerb() { }

    /** The verb, in the words he uses, and what the sentence is when it leads with it. */
    static final String[][] TABLE = {
            {"اكتب", "NOTE"}, {"سجل", "NOTE"}, {"دون", "NOTE"}, {"دوّن", "NOTE"}, {"خلي", "NOTE"},
            // «نبهني» is deliberately not here: «نبهني الساعة ٤ الفجر» is an alarm in his words, not a reminder
            {"ذكرني", "REMIND"},
            {"كلم", "CALL"}, {"رن", "CALL"}, {"اتصل", "CALL"},
            {"افتح", "OPEN"}, {"شغل", "OPEN"}
    };

    /**
     * The lead verbs that can only be one thing: «ذكرني» is a reminder whoever else is mentioned after it, and
     * «عداد» with a time is a timer. A sentence that leads with one of these is that, whatever the rest says
     * (measured 17 December: «ذكرني اني أكلم صاحب الشغل» was answered as a call).
     */
    static final String[][] ONLY = {
            // «نبهني» is deliberately not here: «نبهني الساعة ٤ الفجر» is an alarm in his words, not a reminder
            {"ذكرني", "REMIND"}
    };

    /** The intent an unambiguous lead word names, or "" when the first word is not one of them. */
    public static String only(String said) {
        if (said == null) return "";
        String t = said.trim();
        if (t.length() == 0) return "";
        String first = NameSlot.norm(Normalize.of(t.split("\\s+")[0])).trim();
        for (int i = 0; i < ONLY.length; i++) {
            if (NameSlot.norm(Normalize.of(ONLY[i][0])).trim().equals(first)) return ONLY[i][1];
        }
        return "";
    }

    /** The intent the first verb names, or "" when it names none. */
    public static String of(String said) {
        if (said == null) return "";
        String t = said.trim();
        if (t.length() == 0) return "";
        String first = t.split("\\s+")[0];
        String n = NameSlot.norm(Normalize.of(first)).trim();
        for (int i = 0; i < TABLE.length; i++) {
            if (NameSlot.norm(Normalize.of(TABLE[i][0])).trim().equals(n)) return TABLE[i][1];
        }
        return "";
    }
}
