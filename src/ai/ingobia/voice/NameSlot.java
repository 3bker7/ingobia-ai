package ai.ingobia.voice;

/**
 * Whether a phrase may be read as a person's name. A name is only ever taken after a verb that really
 * takes a recipient, and a word that belongs to his command language is never a person, however good the
 * acoustic score looked. Pure, so the rule can be tested without a phone.
 */
public final class NameSlot {

    private NameSlot() { }

    /** Words and short phrases that mean something in a command and can therefore never be a person. */
    private static final String[] VOCABULARY = {
            "صفحتي", "صفحتك", "صفحه", "الصفحه", "الصفحه الشخصيه", "بروفايل", "البروفايل", "حسابي",
            "حاله", "الحاله", "حالتي", "ستوري", "الستوري",
            "رساله", "الرساله", "رسايل", "الرسايل", "مسج", "مسدج",
            "واتساب", "الواتساب", "واتس", "الواتس", "شات", "الشات", "محادثه", "المحادثه",
            "فيسبوك", "الفيسبوك", "فيس", "انستجرام", "الانستجرام", "ماسنجر", "الماسنجر",
            "كاميرا", "الكاميرا", "اعدادات", "الاعدادات", "تليفون", "التليفون", "حاسبه", "الحاسبه",
            "قران", "القران", "اغنيه", "اغاني", "فيديو", "صور", "الصور"
    };

    /**
     * The letters as the parser compares them: no diacritics, ة as ه, ى as ي, no tatweel.
     *
     * <p>main, 25 December: «أي مِرور بيقلّد نص المسار هو مِرور بيكذب». This was the third hand-written copy of the
     * letter fold, and the widest-reaching one - every name comparison asks it. The copy was weaker than the reader:
     * the Arabic-Indic digits and ٲ ٳ پ چ ڤ ڨ گ were folded there and left alone here (the same 17 characters found in
     * {@code Cover.norm}). The fold is {@link ArabicText#foldLetters}; what stays local is what is not the fold: the
     * harakat and the tatweel go, and a run of whitespace becomes one space.
     */
    static String norm(String s) {
        if (s == null) return "";
        String folded = ArabicText.foldLetters(s);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < folded.length(); i++) {
            char ch = folded.charAt(i);
            if (ch >= 0x064B && ch <= 0x0652) continue;      // harakat
            if (ch == 0x0640) continue;                       // tatweel
            if (Character.isWhitespace(ch)) {
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') sb.append(' ');
                continue;
            }
            sb.append(ch);
        }
        return sb.toString().trim();
    }

    /** The same fold, public: a test that grades a name must compare it the way the app compares it. */
    public static String fold(String s) { return norm(s); }

    /** True when the phrase is part of the command language, so it can never be a person's name. */
    public static boolean isVocabulary(String phrase) {
        String n = norm(phrase);
        if (n.length() == 0) return true;
        for (int i = 0; i < VOCABULARY.length; i++) {
            if (n.equals(norm(VOCABULARY[i]))) return true;
        }
        // «صفحتي الشخصيه» and the like: a vocabulary word at the head of the phrase
        String first = n.indexOf(' ') > 0 ? n.substring(0, n.indexOf(' ')) : n;
        for (int i = 0; i < VOCABULARY.length; i++) {
            if (first.equals(norm(VOCABULARY[i]))) return true;
        }
        return false;
    }

    /** The name that may be used, or "" when nothing here can be a person, which makes the app ask. */
    public static String clean(String candidate) {
        String n = norm(candidate);
        if (n.length() == 0) return "";
        if (isVocabulary(candidate)) return "";
        return candidate.trim();
    }
}
