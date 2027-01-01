package ai.ingobia.voice;

/** Arabic text folding: strips diacritics, unifies letters, keeps a map back to the raw text. */
public final class ArabicText {

    /**
     * The Arabic script, written out as ranges instead of a Unicode class.
     *
     * <p>A Unicode script class written with the Is- prefix is accepted by the desktop JVM and rejected by Android's
     * libcore:
     * {@code java.util.regex.PatternSyntaxException: U_ILLEGAL_ARGUMENT_ERROR}. Found on the emulator, 22 December:
     * «شغل المؤقت ساعتين» reached {@link Clock#duration}, the pattern threw, and the exception took the whole process
     * down - every timer sentence killed the app. This is the same shape of defect as the Pattern flag in EthicsRules
     * (21 December): a regex that works on a computer and dies on the phone. The ranges below are the Arabic script's
     * BMP blocks; the two supplementary ones (U+10E60, U+1EE00) are left out because nothing he says is written there.
     */
    public static final String ARABIC =
            "[\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF\uFB50-\uFDFF\uFE70-\uFEFF]";

    private ArabicText() {}

    public static final class Norm {
        public final String text;
        public final int[] map;
        Norm(String t, int[] m) { text = t; map = m; }
        /** Raw substring covering normalized chars [start,end). */
        public String rawSlice(String raw, int start, int end) {
            if (start < 0) start = 0;
            if (end > map.length) end = map.length;
            if (start >= end || map.length == 0) return "";
            int a = map[start];
            int b = map[end - 1] + 1;
            if (a < 0) a = 0;
            if (b > raw.length()) b = raw.length();
            if (a >= b) return "";
            return raw.substring(a, b).trim();
        }
    }

    /**
     * The sentence with its harakat and tatweel gone and nothing else touched - the fold's first half without the
     * word aliasing that {@link Normalize} also does.
     *
     * <p>Needed where a rule has to read the sentence as it came (because the normaliser takes the «ني» off «نبهني»)
     * and the harakat still must not count: «نَبِّهني ٧ الصبح» was a reminder while «نبهني ٧ الصبح» was an alarm, and
     * the difference is one fatha (found 1 January, measuring mutation M20).
     */
    public static String withoutDiacritics(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (isDiacritic(c)) continue;
            b.append(c);
        }
        return b.toString();
    }

    private static boolean isDiacritic(char c) {
        return (c >= 0x064B && c <= 0x0655) || c == 0x0670 || c == 0x0640;
    }

    private static char fold(char c) {
        switch (c) {
            case 'أ': case 'إ': case 'آ': case 'ٱ': case 'ٲ': case 'ٳ': return 'ا';
            case 'ى': return 'ي';
            case 'ة': return 'ه';
            case 'ؤ': return 'و';
            case 'ئ': return 'ي';
            case 'گ': return 'ك';
            case 'چ': return 'ج';
            case 'ڤ': case 'ڨ': return 'ف';
            case 'پ': return 'ب';
            case '٠': return '0'; case '١': return '1'; case '٢': return '2';
            case '٣': return '3'; case '٤': return '4'; case '٥': return '5';
            case '٦': return '6'; case '٧': return '7'; case '٨': return '8'; case '٩': return '9';
            default: return c;
        }
    }

    private static boolean isPunct(char c) {
        switch (c) {
            case '?': case '؟': case '.': case ',': case '،': case '!': case '؛': case ';':
            case ':': case '"': case '\'': case '«': case '»': case '(': case ')': case '-':
            case '\u2014': case '\u2013': case '\n': case '\t': case '\r':
                return true;
            default: return false;
        }
    }

    public static Norm norm(String src) {
        if (src == null) src = "";
        StringBuilder sb = new StringBuilder();
        int[] tmp = new int[src.length() + 1];
        int n = 0;
        boolean lastSpace = true;
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (isDiacritic(c)) continue;
            char o = fold(c);
            if (o >= 'A' && o <= 'Z') o = (char) (o + 32);
            if (isPunct(o)) o = ' ';
            if (o == ' ') {
                if (lastSpace) continue;
                lastSpace = true;
            } else {
                lastSpace = false;
            }
            sb.append(o);
            tmp[n++] = i;
        }
        int len = sb.length();
        while (len > 0 && sb.charAt(len - 1) == ' ') len--;
        sb.setLength(len);
        int[] map = new int[len];
        System.arraycopy(tmp, 0, map, 0, len);
        return new Norm(sb.toString(), map);
    }

    public static String normText(String s) { return norm(s).text; }

    /**
     * The letter fold on its own: every letter and digit written the way the reader writes it, and nothing else
     * touched - no diacritics, no punctuation, no spaces.
     *
     * <p>main, 25 December: «أي مِرور بيقلّد نص المسار هو مِرور بيكذب». {@link Cover#norm} kept a second copy of this
     * fold, and the copy was weaker: 17 characters of the Arabic block were folded by the reader and left alone by
     * that copy (the Arabic-Indic digits, ٲ ٳ, and پ چ ڤ ڨ گ). A fold written twice is a fold that drifts, so the
     * fold now lives here only and every rule that needs it asks for it. Measured before the change: 11 sentence
     * pairs through the shipped path, 0 answers different - the copy was fragile, not yet biting. The number is in
     * the report, because a fix that changes nothing is only worth shipping if it is also the last copy.
     */
    public static String foldLetters(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) b.append(fold(s.charAt(i)));
        return b.toString();
    }


    public static int lev(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int v = Math.min(cur[j - 1] + 1, prev[j] + 1);
                v = Math.min(v, prev[j - 1] + cost);
                cur[j] = v;
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    /** Tolerant word comparison, used to survive speech-to-text slips. */
    public static boolean near(String a, String b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        if (a.length() < 3 || b.length() < 3) return false;
        int d = lev(a, b);
        int max = Math.max(a.length(), b.length());
        if (max <= 5) return d <= 1;
        if (max <= 9) return d <= 2;
        return d <= 3;
    }
}
