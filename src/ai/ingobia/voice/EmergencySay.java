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

    public static final String AMBULANCE = "123";
    public static final String FIRE = "180";
    public static final String POLICE = "122";
    public static final String GENERIC = "112";

    /** Something is wrong with his body: the ambulance. Word identity, never a substring. */
    static final String[] MEDICAL = {"نجدة", "استغاثة", "ساعدوني", "اسعاف", "إسعاف", "بنزف", "نزف", "اتنفس", "بتألم",
            "بوجعني", "قلبي", "بوقع", "هموت", "بموت", "دوخة", "دوخه", "مش قادر", "مش بشوف", "غرق", "صرع", "مغمى",
            "مش حاسس", "اغمى", "أتألم", "وجعني", "مصدوع", "كسرت"};
    /** Fire: the fire brigade. */
    static final String[] FIREW = {"حريق", "حريقه", "دخان", "بيحرق", "ولعة", "نار"};
    /** Somebody in the flat, or a theft: the police. */
    static final String[] POLICEW = {"حرامي", "حرامية", "اتسرق", "بيتسرق", "بوليس", "شرطة", "حد داخل", "واحد داخل",
            "حد في الشقة", "حد خبط", "بيخبط على الباب", "حد بيكسر"};
    /** A cry for help that does not say what happened: the general number. */
    static final String[] GENERICW = {"ضايع", "تايه", "محتاج مساعدة", "محتاج مساعده", "مساعدة", "مساعده", "خطر"};

    /** His yes, and only an explicit one: «تمام» agrees with a fact, it does not make a call (Ahmed's rule). */
    static final String[] YES = {"ايوه", "أيوه", "ايوة", "أيوة", "ايوا", "أيوا", "آه", "اه", "اة", "أه", "ايه ايوه"};

    private static String waiting;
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
        if (has(n, FIREW)) return FIRE;
        if (has(n, POLICEW)) return POLICE;
        if (has(n, MEDICAL)) return AMBULANCE;
        if (has(n, GENERICW)) return GENERIC;
        return "";
    }

    /** What the number is called, so the offer says it out loud. */
    public static String what(String number) {
        if (FIRE.equals(number)) return "المطافي";
        if (POLICE.equals(number)) return "الشرطة";
        if (AMBULANCE.equals(number)) return "الإسعاف";
        return "الطوارئ";
    }

    /** The sentence he hears: what the app understood, and the number it will use. */
    public static String offer(String number) {
        if (number == null || number.length() == 0) return "";
        return "سامعك. أكلم " + what(number) + " " + Calc.toArabicDigits(number) + "؟";
    }

    /** The line when he says no, or says nothing, and nothing was dialled. */
    public static String waitingLine(String number) {
        if (number == null || number.length() == 0) return "مستني. قوللي لو محتاج حد.";
        return "مستني. لو عايز أكلم " + what(number) + " " + Calc.toArabicDigits(number) + " قول أيوه.";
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

    /** Keeps the number waiting for his answer, and returns the sentence he hears. */
    public static synchronized String arm(String number, long now) {
        waiting = number;
        at = now;
        return offer(number);
    }

    /** The number waiting for an answer, or null when nothing is waiting or the time is up. */
    public static synchronized String pending(long now) {
        if (waiting == null) return null;
        if (now - at > LIFE_MS) { waiting = null; return null; }
        return waiting;
    }

    /** The number, once: the offer is spent whether he said yes or no. */
    public static synchronized String take() {
        String w = waiting;
        waiting = null;
        return w;
    }

    public static synchronized void clear() { waiting = null; }
}
