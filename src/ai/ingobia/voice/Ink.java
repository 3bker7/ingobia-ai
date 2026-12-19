package ai.ingobia.voice;

/**
 * The two colours «إلغاء» is drawn in, and the measure that decides whether a colour may be read.
 *
 * <p>Ahmed's screen review, 19 December, item 4: «إلغاء» reads weak. Measured, the grey it was drawn in on the dark
 * confirm screens was never a contrast failure - #B8BEC6 on #101418 is 9.88:1, well past the 4.5:1 the rules ask
 * for. What was wrong is that a thin grey word on a dark screen with no shape around it reads as a disabled label,
 * not as a button, and a cancel that looks disabled is a cancel he will not press. So it is drawn as a button now,
 * in the same colour as the rest of the screen's text, with an outline he can see.
 *
 * <p>The number is computed here rather than guessed, so the test can check the colours that ship.
 */
public final class Ink {

    /** The smallest ratio a normal-sized text may have against its background (WCAG AA). */
    public static final double MIN = 4.5;

    /** The screens' grounds, one per screen, because a colour is only readable against the ground it is drawn on. */
    public static final int DARK = 0xFF101418;        // ConfirmPlan, ConfirmRecords
    public static final int CREAM = 0xFFF7F5F0;       // ConfirmStatus
    public static final int CREAM_ROUTE = 0xFFF6F1E7; // ConfirmRoute

    /** «إلغاء»: the same ink as the words around it, so it does not read as something that cannot be pressed. */
    public static final int CANCEL_DARK = 0xFFD8E4EE;
    public static final int CANCEL_CREAM = 0xFF141414;

    /**
     * The quiet grey: small print and hints on the cream screens.
     *
     * <p>Ahmed, 19 December (item 8, added 16:14): #7A7364 on the cream is 4.15:1 and the hint grey was 2.63:1, both
     * under the rule. This one is 6.12:1 on #F6F0E4 and 6.37:1 on #F7F5F0.
     */
    public static final int QUIET_ON_CREAM = 0xFF5F594E;

    /** The grey it used to be drawn in, kept so the test can say what the measure of it was. */
    public static final int OLD_GREY = 0xFFB8BEC6;

    private Ink() { }

    /** The contrast ratio between two colours, as WCAG defines it: 1.0 for the same colour, 21.0 for black on white. */
    public static double ratio(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        double hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    /** Whether this pair may be read: the rule, in one place, so no screen decides it for itself. */
    public static boolean readable(int fg, int bg) {
        return ratio(fg, bg) >= MIN;
    }

    static double luminance(int c) {
        double r = channel((c >> 16) & 0xFF), g = channel((c >> 8) & 0xFF), b = channel(c & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
}
