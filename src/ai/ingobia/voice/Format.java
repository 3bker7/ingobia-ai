package ai.ingobia.voice;

/**
 * What the app is allowed to add to the words it sends.
 *
 * Two rules from him, and they are deliberately unequal:
 *   - an ordinary message goes out exactly as he said it: nothing added, nothing styled, not one character;
 *   - the status is bold, and bold is the one thing added there.
 *
 * Bold in WhatsApp is the text wrapped in single asterisks. That is markup, not a lookalike: the letters stay the
 * letters, so the words can still be searched and read by a screen reader. Faking bold with the Unicode
 * mathematical alphabet is the thing this class refuses to do.
 *
 * Both switches live here and nowhere else, so turning either off is one edit in one place.
 */
public final class Format {

    /** The status is bold. */
    public static final boolean STATUS_BOLD = true;

    /** An ordinary message is styled. It never is: this stays false, and it is here so the rule is visible. */
    public static final boolean MESSAGE_STYLED = false;

    private Format() { }

    /** The status exactly as it will be typed into WhatsApp's box. */
    public static String forStatus(String text) {
        String t = text == null ? "" : text;
        if (!STATUS_BOLD || t.trim().length() == 0) return t;
        if (alreadyBold(t)) return t;
        return "*" + t + "*";
    }

    /** The message exactly as it will be typed into the chat box: unchanged, by rule. */
    public static String forMessage(String text) {
        String t = text == null ? "" : text;
        if (!MESSAGE_STYLED) return t;
        return t;
    }

    /** The words without the markers, for the confirmation screen: he approves words, not asterisks. */
    public static String shown(String typed) {
        String t = typed == null ? "" : typed;
        return alreadyBold(t) ? t.substring(1, t.length() - 1) : t;
    }

    private static boolean alreadyBold(String t) {
        return t.length() > 2 && t.charAt(0) == '*' && t.charAt(t.length() - 1) == '*'
                && t.charAt(1) != '*' && t.charAt(t.length() - 2) != '*';
    }
}
