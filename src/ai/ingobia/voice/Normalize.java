package ai.ingobia.voice;

/**
 * The Arabic the way people actually type and say it, reduced to one form before anything is matched:
 * the alif forms are one alif, the diacritics and the tatweel are gone, and the handful of Egyptian
 * imperative variants he actually uses collapse onto the verb they mean («افتحلي» and «افتح» are the
 * same request).
 *
 * What it deliberately does NOT do is stem. Removing prefixes and suffixes would merge different
 * commands («شغل» and «شغّال», «فكرني» and «فكر»), and a merged word is a wrong command executed with
 * confidence. Only whole words are rewritten, and only from an explicit table.
 */
public final class Normalize {

    private Normalize() { }

    /** Whole-word rewrites. Left side as it is said, right side the form everything else uses. */
    private static final String[][] ALIASES = {
            {"افتحلي", "افتح"}, {"افتحلى", "افتح"}, {"فتحلي", "افتح"}, {"فتحلى", "افتح"},
            {"شغلي", "شغل"}, {"شغلى", "شغل"}, {"شغللي", "شغل"}, {"شغّلي", "شغل"},
            {"نبهني", "نبه"}, {"نبّهني", "نبه"}, {"نبهلى", "نبه"}, {"نبهلي", "نبه"},
            {"فكرني", "فكر"}, {"فكّرني", "فكر"}, {"ذكرني", "فكر"}, {"ذكّرني", "فكر"},
            {"كلملي", "كلم"}, {"كلملى", "كلم"}, {"رنلي", "رن"}, {"رنلى", "رن"},
            {"ابعتلي", "ابعت"}, {"ابعتلى", "ابعت"}, {"ارسل", "ابعت"}, {"أرسل", "ابعت"},
            {"قوللي", "قول"}, {"قوللى", "قول"},
            {"الفيسبوك", "فيسبوك"}, {"الواتساب", "واتساب"}, {"الواتس", "واتساب"},
            {"الانستجرام", "انستجرام"}, {"الانستا", "انستجرام"}, {"فيس", "فيسبوك"}, {"الفيس", "فيسبوك"},
            {"انستا", "انستجرام"}, {"واتس", "واتساب"}
    };

    /** One form for matching: no diacritics, one alif, one yaa, and the aliases applied word by word. */
    public static String of(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == 0x0640) continue;                                   // tatweel
            if (c >= 0x064B && c <= 0x065F) continue;                    // harakat
            if (c == 0x0670) continue;                                   // dagger alif
            if (c >= 0x06D6 && c <= 0x06ED) continue;                    // quranic marks
            if (c == 0x0623 || c == 0x0625 || c == 0x0622 || c == 0x0671) { sb.append('ا'); continue; }
            if (c == 0x0649) { sb.append('ي'); continue; }               // alef maqsura
            // punctuation is not part of a word. «ممكن تكلم محمود؟» and «ممكن تكلم محمود» are one
            // sentence, and a glued question mark used to hide the last word from matching entirely.
            // a decimal point between two digits is part of the number, not punctuation: «25.50» used to
            // become «2550», which is the same sentence read as a hundred times the money
            if (isPunct(c) && !(c == '.' && decimalPoint(s, i))) continue;
            sb.append(c);
        }
        String[] words = sb.toString().trim().split("\\s+");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            if (words[i].length() == 0) continue;
            if (out.length() > 0) out.append(' ');
            out.append(alias(words[i]));
        }
        return out.toString();
    }

    /**
     * Whether the dot at {@code i} sits between two digits, which makes it part of the amount.
     *
     * The first version of this asked for a Latin digit on each side. That fixed «25.50» and left the
     * sentence a phone in Egypt actually produces: «٢٠.٥٠» was read as twenty fifty - two thousand and
     * fifty pounds - because between Arabic-Indic digits the dot was punctuation and was dropped. The
     * digits are the ones on his keyboard and in the recogniser's output, so they are digits here too.
     */
    static boolean decimalPoint(String s, int i) {
        if (i <= 0 || i + 1 >= s.length()) return false;
        return digit(s.charAt(i - 1)) && digit(s.charAt(i + 1));
    }

    /** A digit in any of the three sets a phone in Egypt can produce: Latin, Arabic-Indic, Extended. */
    public static boolean digit(char c) {
        return (c >= '0' && c <= '9') || (c >= '\u0660' && c <= '\u0669') || (c >= '\u06F0' && c <= '\u06F9');
    }

    static boolean isPunct(char c) {
        if (c == '?' || c == '!' || c == '.' || c == ',' || c == ';' || c == ':') return true;
        if (c == '"' || c == '\'' || c == '\u00AB' || c == '\u00BB' || c == '(' || c == ')') return true;
        if (c == '[' || c == ']' || c == '-' || c == '\u2013' || c == '\u2014' || c == '\u2026') return true;
        if (c == 0x061F || c == 0x060C || c == 0x061B || c == 0x06D4 || c == 0x060D) return true; // ؟ ، ؛ ۔ ٍ
        return false;
    }

    static String alias(String w) {
        for (int i = 0; i < ALIASES.length; i++) {
            if (ALIASES[i][0].equals(w)) return ALIASES[i][1];
        }
        return w;
    }

    /** How many whole-word rewrites the table holds, for the log line that says what this layer does. */
    public static int aliasCount() { return ALIASES.length; }
}
