package ai.ingobia.voice;

import android.content.Context;

/**
 * How much each learned route is trusted, kept on the phone: one line per route, package, goal, state and
 * how many separate sessions have seen it work. It is read at the execution boundary and nowhere else, so
 * the rule "observed needs his press, confirmed does not" is enforced rather than described.
 */
public final class Routes {

    private static final String PREFS = "ingobia";
    private static final String KEY = "route_states";

    /**
     * One token per run of the app. A route is only counted once per token, so "three separate sessions"
     * means three times he used the phone, not three presses in a row.
     */
    private static final String SESSION = Long.toHexString(System.currentTimeMillis())
            + "-" + Long.toHexString(Double.doubleToLongBits(Math.random()));

    private Routes() { }

    public static int state(Context c, String pkg, String goal) {
        String[] rows = read(c);
        for (int i = 0; i < rows.length; i++) {
            String[] f = rows[i].split("\t", -1);
            if (f.length < 4) continue;
            if (f[0].equals(pkg) && f[1].equals(goal)) {
                try { return Integer.parseInt(f[2]); } catch (Throwable t) { return RouteState.PROPOSED; }
            }
        }
        return RouteState.PROPOSED;
    }

    /** One observation: the state moves as the state machine says, and the session count is kept. */
    public static void observe(Context c, String pkg, String goal) {
        if (!Learners.mayLearn("Routes.observe")) return;        // row 19
        String[] rows = read(c);
        StringBuilder out = new StringBuilder();
        boolean found = false;
        for (int i = 0; i < rows.length; i++) {
            String[] f = rows[i].split("\t", -1);
            if (f.length < 4) continue;
            if (f[0].equals(pkg) && f[1].equals(goal)) {
                int state = 0, sessions = 0;
                try { state = Integer.parseInt(f[2]); } catch (Throwable ignored) { }
                try { sessions = Integer.parseInt(f[3]); } catch (Throwable ignored) { }
                String stored = f.length > 4 ? f[4] : "";
                boolean fresh = RouteState.newSession(stored, SESSION);
                int next = RouteState.afterObservation(state, sessions, fresh);
                int counted = state == RouteState.CONFIRMED || !fresh ? sessions : sessions + 1;
                out.append(pkg).append('\t').append(goal).append('\t').append(next).append('\t').append(counted)
                   .append('\t').append(SESSION).append('\n');
                found = true;
            } else {
                out.append(rows[i]).append('\n');
            }
        }
        if (!found) {
            int next = RouteState.afterObservation(RouteState.PROPOSED, 0, true);
            out.append(pkg).append('\t').append(goal).append('\t').append(next).append('\t').append(1)
               .append('\t').append(SESSION).append('\n');
        }
        put(c, out.toString());
        Trail.add(c, "المسار " + pkg + "/" + goal + " بقى " + RouteState.name(state(c, pkg, goal)));
    }

    /** An app update means the screen it was learned on is not the screen that is there. */
    public static void appUpdated(Context c, String pkg) {
        String[] rows = read(c);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < rows.length; i++) {
            String[] f = rows[i].split("\t", -1);
            if (f.length < 4) continue;
            if (f[0].equals(pkg)) {
                int state = RouteState.afterAppUpdate(0);
                out.append(pkg).append('\t').append(f[1]).append('\t').append(state).append('\t').append(0).append('\n');
            } else {
                out.append(rows[i]).append('\n');
            }
        }
        put(c, out.toString());
        Trail.add(c, "تحديث " + pkg + ": مساراته رجعت مقترحة");
    }

    public static void wipe(Context c) {
        try { c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).commit(); }
        catch (Throwable ignored) { }
    }

    private static String[] read(Context c) {
        try {
            String raw = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
            if (raw == null || raw.trim().length() == 0) return new String[0];
            return raw.trim().split("\n");
        } catch (Throwable t) {
            return new String[0];
        }
    }

    private static void put(Context c, String text) {
        try { c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, text).commit(); }
        catch (Throwable ignored) { }
    }
}
