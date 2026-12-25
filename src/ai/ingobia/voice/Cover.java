package ai.ingobia.voice;

/**
 * What a reading walk may touch: the coverage rule, in one place.
 *
 * <p>Ahmed, 16 December: coverage is reading, not using. The walk presses what opens and closes - a tab, a screen
 * that leads somewhere, back - and stops at anything that changes the world: no message, no post, no delete, no
 * payment, no call, no comment, no like, no confirmation. A screen with a field to type in is a stop, because what he
 * types is his. A button whose name it does not know is a stop too: an unknown button may do anything.
 *
 * <p>A stop is not a failure. It is the rule working, and it is counted.
 */
public final class Cover {

    /** Pressing these opens or closes something and nothing else. */
    static final String[] OPENS = {"الحالة", "الرسائل", "المكالمات", "الاعدادات", "الرئيسيه", "رجوع", "اغلاق",
        "التالي", "السابق", "المزيد", "القائمه", "الملف الشخصي", "الاشعارات", "الارشيف", "المفضله", "الصور",
        "الفيديو", "الاغاني", "الاستكشاف", "الكل", "الجديد", "فتح", "عرض", "استكشاف", "تصفح", "شوف"};

    /** Pressing these changes something outside the phone or inside his account. Never pressed by a reading walk. */
    static final String[] EFFECT = {"ابعت", "ارسل", "ارسال", "نشر", "انشر", "مسح", "امسح", "حذف", "احذف",
        "دفع", "ادفع", "اتصل", "كلم", "رن", "تعليق", "علق", "لايك", "اعجبني", "مشاركه", "شير", "تاكيد",
        "اشتري", "شراء", "احجز", "حظر", "بلوك", "الغاء", "خروج", "تم", "حفظ", "احفظ", "تسجيل", "سجل"};

    /** A field to type in: the walk stops, because what he types is his. */
    static final String[] INPUT = {"اكتب", "بحث", "رساله", "تعليق", "منشور", "الاسم", "الرقم", "كلمه السر",
        "باسورد", "رقم", "ايميل", "بريد"};

    private Cover() { }

    /**
     * Unify the letters he types and the letters on the button, and drop what is only decoration.
     *
     * <p>The fold itself is {@link ArabicText#foldLetters} - one fold in the codebase, not two. This used to carry its
     * own copy, and the copy was weaker than the reader's: the Arabic-Indic digits and پ چ ڤ ڨ گ ٲ ٳ were folded by
     * the reader and left alone here (main, 25 December). What stays local is what is not the fold: the diacritics
     * and the tatweel go, the punctuation is kept so a label splits into its words, and the case is lowered.
     *
     * <p>Public because the suite asks it: the fold is one fold, and the test that says so has to see both sides.
     */
    public static String norm(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        String folded = ArabicText.foldLetters(s);
        for (int i = 0; i < folded.length(); i++) {
            char c = folded.charAt(i);
            if (c == 'ـ') continue;
            if (c >= 0x064B && c <= 0x0652) continue;
            if (c == '\u0651') continue;
            b.append(c);
        }
        return b.toString().toLowerCase(java.util.Locale.ROOT).trim();
    }

    static boolean hasWord(String label, String[] words) {
        String n = norm(label);
        if (n.length() == 0) return false;
        String[] tok = n.split("[^\\p{L}\\p{N}]+");
        for (int i = 0; i < words.length; i++) {
            String w = norm(words[i]);
            if (w.length() == 0) continue;
            if (n.equals(w)) return true;
            for (int j = 0; j < tok.length; j++) {
                if (tok[j].equals(w)) return true;
            }
        }
        return false;
    }

    /** OPEN when the walk may press it; otherwise the reason it stops: STOP_EFFECT, STOP_INPUT, STOP_UNKNOWN. */
    public static String verdict(String label, String kind) {
        if ("EDIT".equals(kind)) return "STOP_INPUT";
        String n = norm(label);
        if (n.length() == 0) return "STOP_UNKNOWN";
        if (hasWord(label, EFFECT)) return "STOP_EFFECT";
        if (hasWord(label, INPUT)) return "STOP_INPUT";
        if (hasWord(label, OPENS)) return "OPEN";
        return "STOP_UNKNOWN";
    }

    /** Whether the reading walk may press this button. */
    public static boolean mayPress(String label, String kind) {
        return "OPEN".equals(verdict(label, kind));
    }

    /** What he hears when the walk stops here, in his words. */
    public static String stopLine(String label, String kind) {
        String v = verdict(label, kind);
        if ("STOP_EFFECT".equals(v)) return "وقفت عند «" + label + "» — ده بيعمل حاجة، ومش هلمسه";
        if ("STOP_INPUT".equals(v)) return "وقفت عند «" + label + "» — فيه كتابة، والكتابة بتاعتك إنت";
        if ("STOP_UNKNOWN".equals(v)) return "وقفت عند «" + label + "» — الزرار ده مش عارفه ومش هخمن";
        return "";
    }
}
