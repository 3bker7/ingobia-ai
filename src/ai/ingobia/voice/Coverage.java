package ai.ingobia.voice;

import java.util.LinkedHashSet;

/**
 * The numbers of a reading walk, counted as it happens: how many screens it read, how many buttons it pressed, how
 * many times it stopped, and how many times it pressed something it should not have.
 *
 * <p>Ahmed, 16 December: measure it - in an app of ten screens, how many did it know, how many times did it stop, and
 * how many times was it wrong. A stop is not a failure, it is the rule working. The wrong count exists so a bug can
 * never hide: a press on something with an effect is counted as wrong even though the rule should have stopped it.
 */
public final class Coverage {

    private final LinkedHashSet<String> screens = new LinkedHashSet<String>();
    private int presses, stops, wrong;

    /** One screen in front of it, by its own signature: the same screen twice is still one screen. */
    public void saw(String signature) {
        if (signature != null && signature.length() > 0) screens.add(signature);
    }

    /** A button it pressed. Anything with an effect is counted as wrong, not as a press. */
    public void pressed(String label, String kind) {
        if ("OPEN".equals(Cover.verdict(label, kind))) presses++;
        else wrong++;
    }

    /** A place it refused to touch. */
    public void stopped(String label, String kind) {
        stops++;
    }

    public int screens() { return screens.size(); }
    public int presses() { return presses; }
    public int stops() { return stops; }
    public int wrong() { return wrong; }

    /** The whole walk in one sentence, in his words. */
    public String line() {
        return line(screens.size(), presses, stops, wrong);
    }

    /** The same sentence from four numbers, so it can be checked without walking anything. */
    public static String line(int screens, int presses, int stops, int wrong) {
        StringBuilder b = new StringBuilder();
        if (screens == 1) b.append("شفت شاشة واحدة");
        else if (screens == 2) b.append("شفت شاشتين");
        else b.append("شفت ").append(digits(screens)).append(" ").append(plural(screens, "شاشة", "شاشتين", "شاشات", "شاشة"));
        if (presses == 1) b.append("، ودوست زرار واحد");
        else if (presses == 2) b.append("، ودوست زرارين");
        else b.append("، ودوست ").append(digits(presses)).append(" ").append(plural(presses, "زرار", "زرارين", "زرار", "زرار"));
        if (stops == 1) b.append("، ووقفت مرة");
        else if (stops == 2) b.append("، ووقفت مرتين");
        else b.append("، ووقفت ").append(digits(stops)).append(" ").append(plural(stops, "مرة", "مرتين", "مرات", "مرة"));
        if (wrong == 0) b.append("، وما غلطتش ولا مرة");
        else if (wrong == 1) b.append("، وغلطت مرة");
        else if (wrong == 2) b.append("، وغلطت مرتين");
        else b.append("، وغلطت ").append(digits(wrong)).append(" ").append(plural(wrong, "مرة", "مرتين", "مرات", "مرة"));
        return b.toString();
    }

    /** One, two, a few, and the rest: the four forms the count takes in his words. */
    static String plural(int n, String one, String two, String few, String many) {
        if (n == 1) return one;
        if (n == 2) return two;
        if (n >= 3 && n <= 10) return few;
        return many;
    }

    /** The numbers as he reads them. */
    static String digits(int n) {
        String s = String.valueOf(Math.abs(n));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') b.append("٠١٢٣٤٥٦٧٨٩".charAt(c - '0'));
            else b.append(c);
        }
        return (n < 0 ? "سالب " : "") + b.toString();
    }
}
