package ai.ingobia.voice;

/**
 * The words of a countdown, and the rule that decides whether a question may close on a clock at all.
 *
 * <p>Ahmed's decision, 19 December, on the screens that closed themselves: the call confirm and the name choice
 * must not close on a clock at all - those two are the dangerous ones - and the rest may keep a timer only if it is
 * seen and heard. This class is the seen-and-heard part: the seconds left on the screen, one warning said out loud
 * ten seconds before the end, and one sentence that says what happened when it closes.
 */
public final class Countdown {

    /** When the warning is said: ten seconds left, so there is time to press. */
    public static final long WARN_AT_MS = 10000L;

    private static final char[] ARABIC = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};

    private Countdown() { }

    /** How many seconds are left, rounded up: the last second shows «١», never «٠» while the screen is still open. */
    public static int secondsLeft(long msLeft) {
        if (msLeft <= 0) return 0;
        return (int) Math.ceil(msLeft / 1000.0);
    }

    /** The line on the screen: «فاضل ٢٠ ثانية». */
    public static String line(int seconds) {
        return "فاضل " + digits(seconds) + " ثانية";
    }

    /** Said once, out loud, ten seconds before it closes: it says what to press, not only that time is short. */
    public static String warn() {
        return "فاضل عشر ثواني وهقفل السؤال — اضغط لو لسه عايز";
    }

    /** Said when it closes: the same words the plan screen already uses, so nothing in the app says two things. */
    public static String done() {
        return "قفلت السؤال — مفيش حاجة اتعملت";
    }

    /** The number in the digits he reads, so the line and the rest of the app look the same. */
    public static String digits(int n) {
        String s = Integer.toString(Math.max(0, n));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? ARABIC[c - '0'] : c);
        }
        return b.toString();
    }
}
