package ai.ingobia.voice;

/**
 * Throws away transcripts that are the app's own words, or too thin to act on.
 *
 * Every entry here is a whole sentence the app says out loud, never a single common word: «خلصت»
 * or «بتكلم» turn up in normal Egyptian speech, and dropping them would throw away a real command
 * said next to them. A phrase with no space in it is ignored on purpose.
 */
public final class Echo {

    private static final String[] OWN_SENTENCES = {
            "هتتكلم مع", "اتأكد من المكالمه", "اكتر من واحد",
            "محتاج جهات الاتصال", "محتاج سجل المكالمات", "محتاج المايك", "محتاج اسمعك",
            "محتاج نت", "محتاج الحزمه", "محتاج اذن",
            "مش لاقي حد اسمه", "مش فاهم الامر", "مش فاهم", "مش سامعك",
            "مش قادر افتح", "مش قادر اقرا", "مش قادر اعمل",
            "مفيش مكالمات فايته", "مفيش اسم", "سجل المكالمات فاضي",
            "من غير الاذن مش هينفع", "الحزمه تلاتين ميجا", "الملف بايظ", "الملف ناقص",
            "بنشر الحاله", "خلصت التنزيل", "وقفت التنزيل", "قول امرك", "استنى شويه",
            "واتساب مش متسطب", "في الميه"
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
        for (int i = 0; i < OWN_SENTENCES.length; i++) {
            String cand = ArabicText.normText(OWN_SENTENCES[i]).trim();
            if (cand.length() == 0) continue;
            if (cand.indexOf(' ') < 0) continue;   // a single word is never proof of our own voice
            if (n.contains(cand)) return true;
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
