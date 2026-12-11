package ai.ingobia.voice;

/** Throws away transcripts that are the app's own words, or too thin to act on. */
public final class Echo {

    /** Phrases this app says out loud; hearing them back means the mic caught the speaker. */
    private static final String[] OWN_WORDS = {
            "بتكلم", "بسمعك", "بسمع", "قول امرك", "قول أمرك", "مش فاهم", "مش سامعك",
            "تقصد", "قول ايوه", "قول أيوه", "خلصت التنزيل", "بنزل حاجه", "بنزل حاجة",
            "استنى شويه", "استنى شوية", "الحزمة", "محتاج اذن", "محتاج إذن", "هتتكلم", "اتأكد من المكالمة", "اتحدّث", "خلصت", "تمام، مش هتصل"
    };

    /** Whisper invents these on silence or noise; none of them is ever a command. */
    private static final String[] HALLUCINATIONS = {
            "شكرا للمشاهده", "شكرا للمشاهدة", "شكرا لكم", "اشترك في القناه", "اشترك في القناة",
            "ترجمه من", "ترجمة من", "الموسيقى", "thanks for watching", "subscribe",
            "thank you", "bye", "you", "الترجمه", "الترجمة"
    };

    private Echo() { }

    public static boolean isOwnVoice(String text) {
        String n = ArabicText.normText(text);
        for (int i = 0; i < OWN_WORDS.length; i++) {
            if (n.contains(ArabicText.normText(OWN_WORDS[i]))) return true;
        }
        return false;
    }

    public static boolean isHallucination(String text) {
        String n = ArabicText.normText(text).trim();
        if (n.length() == 0) return true;
        for (int i = 0; i < HALLUCINATIONS.length; i++) {
            if (n.equals(ArabicText.normText(HALLUCINATIONS[i]))) return true;
        }
        return false;
    }

    /** Too short to be a command, e.g. one letter or a single stray sound. */
    public static boolean tooThin(String text) {
        String n = ArabicText.normText(text).trim();
        return n.replace(" ", "").length() < 3;
    }

    public static boolean reject(String text) {
        return text == null || tooThin(text) || isHallucination(text) || isOwnVoice(text);
    }
}
