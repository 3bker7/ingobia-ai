package ai.ingobia.voice;

/**
 * SEC-2: which windows the accessibility service is allowed to see.
 *
 * Reading every window of every app is, by configuration, a keylogger waiting for a bug. Nothing in this app
 * needs to read a bank screen: the only routes that read a screen at all are WhatsApp's status composer and
 * its chat, so the service asks the system for those two packages and nothing else.
 *
 * The explorer is the one exception, because its whole job is to walk an app it has not seen. It widens the
 * list while it runs and narrows it again when it stops, so "all windows" is a state the app is in for the
 * length of an exploration, not the state it lives in.
 */
public final class WatchList {

    /** The apps whose screens a route may read. Both are WhatsApp; nothing else has a route that reads. */
    public static final String[] ROUTE_APPS = {"com.whatsapp", "com.whatsapp.w4b"};

    private WatchList() { }

    /** The package names to give the system: the two route apps, or null for every window while exploring. */
    public static String[] names(boolean exploring) {
        return exploring ? null : ROUTE_APPS.clone();
    }

    /** Whether an event from this package may be looked at at all. */
    public static boolean allows(String pkg, boolean exploring) {
        if (exploring) return true;
        if (pkg == null) return false;
        String p = pkg.trim();
        for (int i = 0; i < ROUTE_APPS.length; i++) if (ROUTE_APPS[i].equals(p)) return true;
        return false;
    }

    /** The same list as the service config writes it, so a test can hold the two together. */
    public static String xml() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ROUTE_APPS.length; i++) {
            if (i > 0) b.append(',');
            b.append(ROUTE_APPS[i]);
        }
        return b.toString();
    }

    /** One line for the log page and the export header: what the service is allowed to read right now. */
    public static String line(boolean exploring) {
        return exploring ? "قراءة الشاشة: كل البرامج (استكشاف شغال)" : "قراءة الشاشة: " + xml() + " بس";
    }
}
