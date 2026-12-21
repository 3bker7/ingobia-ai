package ai.ingobia.voice;

/**
 * SEC-4: apps that hold money, and which the floating button must not sit on top of.
 *
 * The bubble is drawn over whatever app he is in. A hostile app can draw its own overlay above it and take the
 * tap meant for «علّم»; the same overlay trick works on any button in any app, but this one holds an
 * accessibility service, so the stakes are higher. Two rules follow, and they are cheap:
 *
 *   1. the bubble is not shown while an app that handles money or codes is in front, and
 *   2. a capture tap that arrives while one of those apps is in front is not treated as his.
 *
 * The list is a package-name heuristic on purpose: it is a refusal, so a false positive costs him a missing
 * button in one app, and a false negative costs him nothing new.
 */
public final class Sensitive {

    /** Fragments that mean money, banking or a wallet in a package name. */
    private static final String[] MARKS = {
            "bank", "pay", "wallet", "cash", "fawry", "instapay", "valu", "telda", "meps", "paymob",
            "easypay", "bee", "bemo", "monese", "westernunion", "moneygram", "stcpay", "paypal",
            "cib", "nbe", "qnb", "hsbc", "adib", "saib", "aaib", "egbank", "bmisr", "alexbank"
    };

    private Sensitive() { }

    /** True when this package is one the bubble keeps away from. */
    public static boolean is(String pkg) {
        return mark(pkg).length() > 0;
    }

    /** The fragment that matched, or "" when none did: the log records which rule kept the bubble away. */
    public static String mark(String pkg) {
        if (pkg == null) return "";
        String p = pkg.trim().toLowerCase(java.util.Locale.ROOT);
        if (p.length() == 0) return "";
        for (int i = 0; i < MARKS.length; i++) if (p.indexOf(MARKS[i]) >= 0) return MARKS[i];
        return "";
    }

    /** What the log says, without any text from the screen. */
    public static String line(String pkg) {
        String m = mark(pkg);
        return m.length() == 0 ? "شاشة عادية" : "شاشة فيها فلوس (" + m + ") — الزرار اتشال";
    }
}
