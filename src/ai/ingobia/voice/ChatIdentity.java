package ai.ingobia.voice;

import java.util.List;

/**
 * Whose conversation is actually open.
 *
 * The message path used to look for a box whose hint says "message" and type into it. If opening the chat
 * failed, that box belongs to whoever is on screen, and the text goes to the wrong person: the worst thing
 * this app can do, and the one thing his confirmation cannot prevent on its own, because the confirmation
 * named a recipient and the phone then typed somewhere else.
 *
 * So before a single character is typed, the screen has to say the same thing the confirmation said: the
 * number, or the name it was resolved to. Anything else is a stop with a sentence, never a guess:
 *   OK       the screen shows the number, or the name, the confirmation named
 *   WRONG    the screen shows a different number: this is somebody else's chat
 *   UNKNOWN  the screen shows neither, so nothing may be typed
 *
 * Plain Java: strings in, a verdict out, so a test can drive it off the device.
 */
public final class ChatIdentity {

    public static final int OK = 0;
    public static final int WRONG = 1;
    public static final int UNKNOWN = 2;

    /** What he hears when the chat is somebody else's. */
    public static final String WRONG_SAID = "الشات اللي مفتوح مش بتاع اللي طلبته — مفيش حاجة اتبعتت";
    /** And when the screen will not say whose it is. */
    public static final String UNKNOWN_SAID = "مش متأكد إن الشات اللي مفتوح هو بتاع اللي طلبته — مفيش حاجة اتبعتت";

    private ChatIdentity() { }

    /**
     * The verdict for one screen: the short strings visible on it, in tree order, the number the confirmation
     * named, and the name it was shown as.
     */
    public static int check(List<String> screen, String number, String name) {
        String want = digits(number);
        String wantTail = tail(want);
        String wantName = NameSlot.norm(Normalize.of(name == null ? "" : name)).trim();
        int seen = 0;
        boolean otherNumber = false;
        for (int i = 0; i < screen.size(); i++) {
            String raw = screen.get(i);
            if (raw == null) continue;
            String norm = NameSlot.norm(Normalize.of(raw)).trim();
            if (wantName.length() >= 2 && norm.length() > 0 && norm.equals(wantName)) return OK;
            String d = digits(raw);
            if (d.length() >= 7) {
                if (want.length() > 0 && (d.equals(want) || (wantTail.length() >= 8 && d.endsWith(wantTail)))) return OK;
                // only the top of the screen counts as a claim about whose chat this is: the header shows the
                // contact, while a message further down can mention any number at all
                if (seen < 6) otherNumber = true;
            }
            seen++;
            if (seen > 14) break;
        }
        return otherNumber ? WRONG : UNKNOWN;
    }

    /** The sentence for a verdict, or "" when it is OK. */
    public static String said(int verdict) {
        if (verdict == WRONG) return WRONG_SAID;
        if (verdict == UNKNOWN) return UNKNOWN_SAID;
        return "";
    }

    static String digits(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            // Arabic-Indic digits are what a phone in this country actually shows
            if (c >= '\u0660' && c <= '\u0669') c = (char) ('0' + (c - '\u0660'));
            if (c >= '0' && c <= '9') b.append(c);
        }
        return b.toString();
    }

    /** The last nine digits: enough to recognise a number written with or without its country code. */
    static String tail(String d) {
        return d.length() <= 9 ? d : d.substring(d.length() - 9);
    }
}
