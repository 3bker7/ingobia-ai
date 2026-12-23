package ai.ingobia.voice;

/**
 * «في حريق»، «أنا بنزف من ايدي»، «حد داخل الشقة»: the sentence is a cry for help, and the app offers to make the call.
 *
 * <p>Main's decision, 21 December, with the numbers checked against official sources (NTRA, the Interior Ministry,
 * Vodafone Egypt): ambulance 123, fire 180, police 122, and 112 when the sentence does not say which.
 *
 * <ol>
 *   <li>the app says what it heard and which number it will use: «سامعك. أكلم الإسعاف ١٢٣؟»</li>
 *   <li>it dials only after one explicit yes, inside a short window (90 seconds, the same life a waiting message has)</li>
 *   <li>it never dials on its own, whatever it hears: a television or somebody talking next to him does not make it
 *       call the police</li>
 *   <li>a no, or silence, means no call, and the app says it is waiting</li>
 *   <li>one call only: the offer is spent when it is answered or when the time is up</li>
 *   <li>an unclear emergency offers 112</li>
 * </ol>
 *
 * <p>Why an offer and not a question: in that moment the worst answer is «مش فاهم». A clear offer plus one yes is
 * faster than asking him what to do and safer than dialling by itself.
 */
public final class EmergencySay {

    /** How long the offer waits for an answer. A yes after a minute and a half is an answer to something else. */
    public static final long LIFE_MS = 90000L;

    /** The kinds of emergency, not the numbers: the number belongs to the country the phone is in, not to this file. */
    public static final String AMBULANCE = "AMBULANCE";
    public static final String FIRE = "FIRE";
    public static final String POLICE = "POLICE";
    public static final String GENERIC = "GENERIC";

    /**
     * Something wrong with his body or real damage. Main's ruling, 21 December: «مش قادر» on its own is not enough -
     * it is how he says he cannot close a light - so a body word or a harm word has to be there with it.
     */
    static final String[] MEDICAL = {"اتنفس", "بتنفس", "بنزف", "نزف", "دم", "صدري", "قلبي", "وجعني", "بوقع", "وقعت",
            "مغمى", "مش حاسس", "اتحرقت", "كسرت", "بتألم", "دوخة", "دوخه", "هموت", "بموت", "اغمى", "مش بشوف",
            // THE NOUNS A PERSON USES, NOT THE VERBS THE LIST HAD (23 December, the external set): «في نزيف»,
            // «ايدي مكسورة», «رجلي مكسورة», «أنا اتسممت», «في حرق» all answered «مفهمتش». The list knew «بنزف» and
            // «كسرت» - how he says what happened to him - and not the words for the injury itself. A broken leg is
            // not a smaller thing than breaking it.
            "نزيف", "مكسور", "مكسورة", "اتسممت", "تسمم", "في حرق"};
    /** Fire: the fire brigade. «الجو نار» is how he describes heat, not a fire, so «نار» is not here. */
    static final String[] FIREW = {"حريق", "حريقه", "دخان",
            // «أنا بحترق» - he is burning, not describing heat. «بحرق» alone stays out: it is also how he says he is
            // burning something in the kitchen.
            "بحترق", "بتحترق", "بيحترق"};
    /** Somebody in the flat, or a theft: the police. */
    static final String[] POLICEW = {"حرامي", "حرامية", "اتسرق", "بيتسرق", "بوليس", "شرطة", "حد داخل", "واحد داخل",
            "حد في الشقة", "حد خبط", "بيخبط على الباب", "حد بيكسر",
            // «في لص» and «في سرقة» are how a person says it, and the app answered «مفهمتش» (the external set, 23
            // December: six of its sixteen emergency rows asked). «لص» and «سرقة» are the nouns the list was missing.
            "لص", "لصوص", "سرقة", "سرقه", "بيسرق", "بيسرقوا", "هيتسرق"};
    /** A cry for help that does not say what happened: the general number. */
    static final String[] GENERICW = {"ضايع", "تايه",
            // «أنا في خطر» and «مش عارف فين أنا» are the same cry with different words, and the app asked «مفهمتش»
            // at the one moment a question is the worst answer (the external set, 23 December).
            "في خطر", "خطر", "مش عارف فين انا", "مش عارفه فين انا", "مش عارف انا فين", "تايهة",
            // «أنا مش بخير» is the same cry with no detail in it: the app offers the general number and waits for a
            // yes, which is the answer he needs at that moment, not «مفهمتش» (the external set, 23 December).
            "مش بخير"};

    /**
     * Words that are an emergency on their own, whatever else the sentence says (main's ruling, 21 December): he is
     * asking for one of these, and asking again is the wrong answer.
     */
    static final String[] EXPLICIT_AMBULANCE = {"اسعاف", "إسعاف", "بيموت"};
    static final String[] EXPLICIT_FIRE = {"مطافي"};
    static final String[] EXPLICIT_POLICE = {"بوليس", "شرطة"};
    static final String[] EXPLICIT_GENERIC = {"النجدة", "نجدة", "الحقوني", "انقذوني", "أنقذوني", "استغاثة",
            "ساعدوني"};

    /** His yes, and only an explicit one: «تمام» agrees with a fact, it does not make a call (Ahmed's rule). */
    static final String[] YES = {"ايوه", "أيوه", "ايوة", "أيوة", "ايوا", "أيوا", "آه", "اه", "اة", "أه", "ايه ايوه"};

    private static String waiting;
    private static String waitingNumber;
    private static long at;

    private EmergencySay() { }

    static String norm(String w) { return NameSlot.norm(Normalize.of(w)).trim(); }

    static boolean has(String n, String[] list) {
        for (int i = 0; i < list.length; i++) {
            if (WordMatch.has(n, norm(list[i]))) return true;
        }
        return false;
    }

    /**
     * The number this sentence needs, or "" when it is not a cry for help. Fire first (a fire that also hurts him is
     * still the fire brigade's), then the police, then the ambulance, then the general number.
     */
    public static String number(String said) {
        if (said == null) return "";
        String n = norm(said);
        if (n.length() == 0) return "";
        if (has(n, EXPLICIT_FIRE)) return FIRE;
        if (has(n, EXPLICIT_POLICE)) return POLICE;
        if (has(n, EXPLICIT_AMBULANCE)) return AMBULANCE;
        if (has(n, EXPLICIT_GENERIC)) return GENERIC;
        if (has(n, FIREW)) return FIRE;
        if (has(n, POLICEW)) return POLICE;
        if (has(n, MEDICAL)) return AMBULANCE;
        if (has(n, GENERICW)) return GENERIC;
        return "";
    }

    /**
     * Egypt's numbers, checked against official sources (NTRA, the Interior Ministry, Vodafone Egypt) - main's ruling,
     * 21 December. Egypt is the country this is built for; every other country's numbers come from the phone itself
     * ({@link EmergencyDial}), and a phone that cannot say opens the system's emergency screen instead.
     */
    public static String egypt(String kind) {
        if (FIRE.equals(kind)) return "180";
        if (POLICE.equals(kind)) return "122";
        if (AMBULANCE.equals(kind)) return "123";
        return "112";
    }

    /** What the emergency is called, so the offer says it out loud. */
    public static String what(String kind) {
        if (FIRE.equals(kind)) return "المطافي";
        if (POLICE.equals(kind)) return "الشرطة";
        if (AMBULANCE.equals(kind)) return "الإسعاف";
        return "الطوارئ";
    }

    /**
     * The sentence he hears: what the app understood, and the number it will use. The number comes from the phone's own
     * country (main's ruling, 21 December: 123 is an ambulance in Egypt and nothing outside it). When the phone cannot
     * say which number, the app does not guess - it offers the system's emergency screen, which knows the numbers.
     */
    public static String offer(String kind, String number) {
        if (kind == null || kind.length() == 0) return "";
        if (number == null || number.length() == 0) return "سامعك. أفتحلك شاشة الطوارئ؟";
        return "سامعك. أكلم " + what(kind) + " " + Calc.toArabicDigits(number) + "؟";
    }

    /** The line when he says no, or says nothing, and nothing was dialled. */
    public static String waitingLine(String kind, String number) {
        if (kind == null || kind.length() == 0) return "مستني. قوللي لو محتاج حد.";
        if (number == null || number.length() == 0) return "مستني. لو عايز أفتحلك شاشة الطوارئ قول أيوه.";
        return "مستني. لو عايز أكلم " + what(kind) + " " + Calc.toArabicDigits(number) + " قول أيوه.";
    }

    /** Whether the words are his explicit yes. */
    public static boolean yes(String said) {
        if (said == null) return false;
        String n = norm(said);
        if (n.length() == 0) return false;
        for (int i = 0; i < YES.length; i++) {
            if (n.equals(norm(YES[i]))) return true;
        }
        return false;
    }

    /** What he said to the offer: a clear yes, a clear no, or a sentence that must be read as its own. */
    public static final String SAID_YES = "YES", SAID_NO = "NO", SAID_OTHER = "OTHER";

    static final String[] NOWORDS = {"لأ", "لا", "لأه", "بلاش", "مش دلوقتي", "لا شكرا", "لأ شكرا"};

    /**
     * Main's ruling, 21 December: the waiting offer must not swallow the next sentence. Only a clear yes, a clear no
     * or «تمام» answers it; anything else cancels the offer and is read as the command it is («شغل الكشاف» turns the
     * torch on instead of hearing «مستني»).
     */
    public static String answer(String said) {
        if (said == null) return SAID_OTHER;
        if (Yes.commit(said)) return SAID_YES;
        String n = norm(said);
        for (int i = 0; i < NOWORDS.length; i++) {
            if (n.equals(norm(NOWORDS[i]))) return SAID_NO;
        }
        if (Yes.of(said)) return SAID_NO;
        return SAID_OTHER;
    }

    /** Keeps the number waiting for his answer, and returns the sentence he hears. */
    public static synchronized String arm(String kind, String number, long now) {
        waiting = kind;
        waitingNumber = number;
        at = now;
        return offer(kind, number);
    }

    /** The number waiting for an answer, or null when nothing is waiting or the time is up. */
    public static synchronized String pending(long now) {
        if (waiting == null) return null;
        if (now - at > LIFE_MS) { waiting = null; waitingNumber = null; return null; }
        return waiting;
    }

    /** The number, once: the offer is spent whether he said yes or no. */
    public static synchronized String take() {
        String w = waiting;
        waiting = null;
        waitingNumber = null;
        return w;
    }

    /** The number that was offered with the kind, or "" when the offer was the system's emergency screen. */
    public static synchronized String takenNumber() { return waitingNumber; }

    public static synchronized void clear() { waiting = null; waitingNumber = null; }
}
