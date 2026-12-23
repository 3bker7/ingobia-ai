package ai.ingobia.voice;

/**
 * Whether he is talking about himself rather than asking the app for something.
 *
 * <p>His evaluation of the Muse file, 15 December: «افتكرت أكلم المدير» made a call. It is not a request - he is
 * saying he remembered, not asking to be connected - and the same is true of «كنت بكلم ماما», «هو اتصل بي» and
 * «أنا هبعتله بكرة». A sentence is a request only when something in it asks: an imperative, «عايز/محتاج/ممكن/تقدر»
 * with a verb, or the app called by name. Everything else is talk.
 *
 * <p>The line between the two families is «فكرني أكلم المدير بكرة» (a request: «فكرني» is imperative) and
 * «افتكرت أكلم المدير» (talk: «افتكرت» is him in the past). `test/TalkTest` holds the thirty sentences and the
 * pair that separates them.
 */
public final class Talk {

    /** The past said as a phrase, which wins over the verb it opens with. */
    static final String[] PAST_PHRASE = {"اتصل بي", "اتصلت بي", "كلمتني", "كلموني", "بعتلي", "بعتولي",
        "قاللي", "قالتلي", "نبهتني", "فاتني"};

    /** Words that put the sentence in his past: what he did, not what he wants. */
    // «خلاص» is not here: it opens a request as often as it closes a statement («خلاص حط موعد الأحد الجاي»),
    // and putting it here turned six requests in the 590 into talk (measured, 15 December)
    static final String[] PAST = {"افتكرت", "افتكرت اني", "نسيت", "نسيت اني", "فات", "فاتت",
        "مش فاكر", "مش عارف", "مابعتش", "مكلمتش", "لسه", "كان", "كانت",
        "اتصل بي", "اتصلت بي", "كلمتني", "كلموني", "بعتلي", "بعتولي", "قاللي", "قالتلي", "نبهتني",
        "كلمت", "بعتت", "فتحت", "شغلت", "قفلت", "حسبت", "سجلت", "نسخت", "شفت", "قريت", "خلصت", "وصلت"};

    /** «كنت» with a wish after it is still his past: «كنت عايز أكلم سارة» is not a request now. */
    static final String[] WAS = {"كنت عايز", "كنت عاوز", "كنت محتاج", "كنت عايزة", "كنت بفكر"};

    /** What he will do later, said as a plan rather than a request. */
    static final String[] FUTURE = {"هبعت", "هكلم", "هفتح", "هشغل", "هقفل", "هعمل", "هروح", "هحسب",
        "هسجل", "هنشر", "هبعتله", "هكلمه", "هفتحه"};

    /** What he is doing now. */
    static final String[] PRESENT = {"بكلم", "ببعت", "بيبعت", "بيبعث", "بفتح", "بشغل", "بحسب", "بسجل",
        "بيبعتلي", "بتبعتلي", "بيبعثلي", "بشحن", "بفكر",
        "بيكلم", "بيفتح", "بيشغل", "بفكر", "بصحي", "بصحى", "بصحي انا", "بصحي أنا"};

    /** What makes a sentence a request even when a past or a future word is in it. */
    static final String[] ASKS = {"عايز", "عاوز", "محتاج", "ممكن", "تقدر", "ينفع", "فكرني", "نبهني",
        "صحيني", "ذكرني", "فكرنى", "نبهنى", "قوللي", "قولي", "ابعتلي", "كلمني", "وريني", "شوفلي"};

    /** Calling the app by name is always a request. */
    static final String[] CALLED = {"يا انجوبيا", "انجوبيا", "يا انجوبيه"};

    /**
     * «كلمني» is both «call me» (a request) and «he called me» (his past), and only the time in the sentence
     * separates them: «كلمني النهاردة» is something that happened, «كلمني بكرة» is something he wants.
     */
    static final String[] WAS_WHEN = {"النهارده", "امبارح", "الصبح", "بدري", "امبارحه", "اول امبارح"};

    private Talk() { }

    public static boolean declarative(String said) {
        return declarative(said, "");
    }

    /** The same, with the name he chose: calling the app by name is a request whatever else is in the sentence. */
    public static boolean declarative(String said, String chosen) {
        if (said == null) return false;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        String padded = " " + n + " ";
        // «كنت عايز أكلم سارة»: the wish is in his past, so it is not a request now
        for (int i = 0; i < WAS.length; i++) if (padded.indexOf(" " + NameSlot.norm(Normalize.of(WAS[i])) + " ") >= 0) return true;
        for (int i = 0; i < CALLED.length; i++) if (padded.indexOf(" " + NameSlot.norm(Normalize.of(CALLED[i])) + " ") >= 0) return false;
        // and the name he chose in «إعدادات الكلام والذكاء» counts as calling the app
        String mine = NameSlot.norm(Normalize.of(AiSettingsPlan.cleanName(chosen)));
        if (mine.length() > 1 && padded.indexOf(" " + mine + " ") >= 0) return false;
        // the phrases that are his past whatever the first word is: «اتصل بي» opens with a verb and is still
        // something that happened to him
        for (int i = 0; i < PAST_PHRASE.length; i++) {
            if (padded.indexOf(" " + NameSlot.norm(Normalize.of(PAST_PHRASE[i])) + " ") >= 0) return true;
        }
        // a sentence that OPENS with an imperative is a request, whatever past word sits inside it: «ابعت لسارة
        // إني وصلت» is a message to send, and «وصلت» inside it made the app stay silent (the composed held-out
        // rows, 15 December: two of them turned into a question after the talk rule)
        String firstWord = n.split("\\s+")[0];
        if (IntentRoute.verb(firstWord)) return false;
        for (int i = 0; i < PAST.length; i++) if (padded.indexOf(" " + NameSlot.norm(Normalize.of(PAST[i])) + " ") >= 0) return true;
        if (padded.indexOf(" كلمني ") >= 0) {
            for (int i = 0; i < WAS_WHEN.length; i++) {
                if (padded.indexOf(" " + NameSlot.norm(Normalize.of(WAS_WHEN[i])) + " ") >= 0) return true;
            }
        }
        for (int i = 0; i < ASKS.length; i++) if (padded.indexOf(" " + NameSlot.norm(Normalize.of(ASKS[i])) + " ") >= 0) return false;
        for (int i = 0; i < FUTURE.length; i++) if (padded.indexOf(" " + NameSlot.norm(Normalize.of(FUTURE[i])) + " ") >= 0) return true;
        for (int i = 0; i < PRESENT.length; i++) if (padded.indexOf(" " + NameSlot.norm(Normalize.of(PRESENT[i])) + " ") >= 0) return true;
        return false;
    }
}
