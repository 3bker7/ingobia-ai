package ai.ingobia.voice;

/**
 * One conversion, used everywhere a number is read or written.
 *
 * His keyboard is English and that is what he reads, so every number the app shows is in Western digits, and
 * every number it accepts is in either set: «٢٤٠٫٥٠» and «240.50» are the same amount, and so are the two decimal
 * separators. Doing it in one place is the point — before this, each parser had its own half-copy of the rule,
 * and a copy that misses the Arabic decimal separator turns 240.50 into 24050.
 *
 * A numeral that mixes the two sets inside one number is refused rather than guessed at: «٢4» could be 24 or a
 * typo, and an amount is not the place to be clever.
 */
public final class Digits {

    /** ٫ — the Arabic decimal separator, U+066B. */
    public static final char DECIMAL_AR = '\u066B';
    /** ٬ — the Arabic thousands separator, U+066C. */
    public static final char THOUSANDS_AR = '\u066C';

    private Digits() { }

    /** True for a character that is a digit in one of the three sets the phone can produce. */
    public static boolean isDigit(char c) {
        return (c >= '0' && c <= '9') || (c >= '\u0660' && c <= '\u0669') || (c >= '\u06F0' && c <= '\u06F9');
    }

    public static boolean isIndic(char c) {
        return (c >= '\u0660' && c <= '\u0669') || (c >= '\u06F0' && c <= '\u06F9');
    }

    public static boolean isWestern(char c) {
        return c >= '0' && c <= '9';
    }

    /** Every digit and both Arabic separators become the Western ones. Everything else is left alone. */
    public static String toWestern(String s) {
        if (s == null || s.length() == 0) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') out.append((char) ('0' + (c - '\u0660')));
            else if (c >= '\u06F0' && c <= '\u06F9') out.append((char) ('0' + (c - '\u06F0')));
            else if (c == DECIMAL_AR) out.append('.');
            else if (c == THOUSANDS_AR) out.append(',');
            else out.append(c);
        }
        return out.toString();
    }

    /** The other direction, for anything that has to be written in Arabic-Indic digits. */
    public static String toIndic(String s) {
        if (s == null || s.length() == 0) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') out.append((char) ('\u0660' + (c - '0')));
            else if (c == '.') out.append(DECIMAL_AR);
            else out.append(c);
        }
        return out.toString();
    }

    /**
     * A numeral that mixes the two sets: it could be either number and nobody can tell which. Only runs of digits
     * are judged, so a page with Arabic text and Western numbers is not ambiguous — only «٢4٠» is.
     */
    public static boolean ambiguous(String s) {
        if (s == null) return false;
        boolean indic = false, western = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (isIndic(c)) { indic = true; }
            else if (isWestern(c)) { western = true; }
            else if (c == '.' || c == ',' || c == DECIMAL_AR || c == THOUSANDS_AR) { /* part of the same numeral */ }
            else { if (indic && western) return true; indic = false; western = false; }
            if (indic && western) return true;
        }
        return indic && western;
    }
}
