package ai.ingobia.voice;

/**
 * What the decision is allowed to look at, per intent, and how it widens when the narrow slice was not enough.
 *
 * The app used to assemble everything before it decided: the app index, the dictionary, the corrector, the
 * contact ring, the route map. The classifier costs 36 microseconds, so all of that was paying for context the
 * decision mostly did not need. This is the narrowing: the intent picks a slice, and the slice grows one ring at
 * a time only when the confidence came back below the floor.
 *
 * Two rules carry it, both from the merged algorithm: widening never lowers the floor, and an intent it could
 * not read gathers nothing at all.
 */
public final class Retrieve {

    public static final String APPS = "apps", APP_INDEX = "app_index", CONTACTS = "contacts", ROUTES = "routes",
            ACCESSIBILITY = "accessibility", TIME = "time", NOTES = "notes", HABITS = "habits",
            CORRECTOR = "corrector", STATUS_ROUTE = "status_route";

    public static final int RINGS = 3;

    private Retrieve() { }

    public static String[] slice(String intent, int ring) {
        int r = ring < 0 ? 0 : ring > RINGS - 1 ? RINGS - 1 : ring;
        if ("CALL".equals(intent)) {
            if (r == 0) return new String[]{CONTACTS};
            if (r == 1) return new String[]{CONTACTS, HABITS};
            return new String[]{CONTACTS, HABITS, APP_INDEX};
        }
        if ("OPEN".equals(intent)) {
            if (r == 0) return new String[]{APPS};
            if (r == 1) return new String[]{APPS, HABITS};
            return new String[]{APPS, HABITS, APP_INDEX};
        }
        if ("STATUS".equals(intent)) {
            if (r == 0) return new String[]{STATUS_ROUTE, ACCESSIBILITY};
            if (r == 1) return new String[]{STATUS_ROUTE, ACCESSIBILITY, ROUTES};
            return new String[]{STATUS_ROUTE, ACCESSIBILITY, ROUTES, APPS};
        }
        if ("SEND".equals(intent)) {
            if (r == 0) return new String[]{CONTACTS, ROUTES};
            if (r == 1) return new String[]{CONTACTS, ROUTES, HABITS};
            return new String[]{CONTACTS, ROUTES, HABITS, CORRECTOR};
        }
        if ("CLOCK".equals(intent) || "REMINDER".equals(intent)) {
            if (r == 0) return new String[]{TIME};
            if (r == 1) return new String[]{TIME, NOTES};
            return new String[]{TIME, NOTES, HABITS};
        }
        return new String[0];
    }

    public static boolean includes(String intent, int ring, String slice) {
        String[] s = slice(intent, ring);
        for (int i = 0; i < s.length; i++) if (s[i].equals(slice)) return true;
        return false;
    }

    public static int ringsFor(String intent) {
        return slice(intent, 0).length == 0 ? 0 : RINGS;
    }

    public static int widen(String intent, int ring) {
        int last = ringsFor(intent) - 1;
        if (last < 0) return 0;
        return ring >= last ? last : ring + 1;
    }

    /** Widen only on a failed slice, and only while rings remain. The floor is an argument, never a value here. */
    public static boolean shouldWiden(double confidence, double floor, String intent, int ring) {
        if (confidence >= floor) return false;
        return ring < ringsFor(intent) - 1;
    }

    public static String line(String intent, int ring) {
        String[] s = slice(intent, ring);
        if (s.length == 0) return "جمع: ولا حاجة (" + intent + ")";
        StringBuilder b = new StringBuilder("جمع: ");
        for (int i = 0; i < s.length; i++) {
            if (i > 0) b.append('+');
            b.append(s[i]);
        }
        return b.append(" (حلقة ").append(ring).append(')').toString();
    }
}
