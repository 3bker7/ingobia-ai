package ai.ingobia.voice;

import java.util.HashMap;
import java.util.Map;

/**
 * How many times a model has failed to plan one screen in this session, so the app stops asking instead of
 * looping. A session is the life of the process: nothing is written to disk, and a restart starts over.
 */
public final class RouteSession {

    public static final int GIVE_UP_AFTER = 2;

    private static final Map<String, Integer> failures = new HashMap<String, Integer>();

    private RouteSession() { }

    /** The key for one screen of one app: the package plus the skeleton's digest. */
    public static String key(String pkg, Skel skel) {
        return keyOf(pkg, skel == null ? "" : skel.digest());
    }

    /**
     * The same key from a digest alone. A success has to clear the counter of the screen the plan was made
     * for, and by the time the plan has run that screen is gone: the phone is on the next one. Passing the
     * screen that is in front now clears a key nothing ever wrote, so the counter of the real screen stayed
     * and the app kept refusing a screen that had already worked.
     */
    public static String keyOf(String pkg, String digest) {
        String p = pkg == null ? "" : pkg.trim();
        String d = digest == null ? "" : digest.trim();
        return p + "#" + d;
    }

    public static void noteFailure(String pkg, Skel skel) {
        String k = key(pkg, skel);
        Integer was = failures.get(k);
        failures.put(k, Integer.valueOf(was == null ? 1 : was.intValue() + 1));
    }

    public static void noteSuccess(String pkg, Skel skel) {
        failures.remove(key(pkg, skel));
    }

    /** The success of the screen a plan was made for, named by its digest. */
    public static void noteSuccessDigest(String pkg, String digest) {
        if (digest == null || digest.trim().length() == 0) return;
        failures.remove(keyOf(pkg, digest));
    }

    /** Counts a failure against a screen named by its digest. */
    public static void noteFailureDigest(String pkg, String digest) {
        String k = keyOf(pkg, digest);
        Integer was = failures.get(k);
        failures.put(k, Integer.valueOf(was == null ? 1 : was.intValue() + 1));
    }

    public static boolean refusedDigest(String pkg, String digest) {
        Integer n = failures.get(keyOf(pkg, digest));
        return n != null && n.intValue() >= GIVE_UP_AFTER;
    }

    /** True when this screen has already been refused twice: do not ask again in this session. */
    public static boolean refused(String pkg, Skel skel) {
        Integer n = failures.get(key(pkg, skel));
        return n != null && n.intValue() >= GIVE_UP_AFTER;
    }

    public static int count(String pkg, Skel skel) {
        Integer n = failures.get(key(pkg, skel));
        return n == null ? 0 : n.intValue();
    }

    /** What he is told when the app stops asking. */
    public static final String STOPPED =
            "الشاشة دي الموديل ماعرفش يخططها مرتين — مش هسأله عنها تاني في الجلسة دي";

    public static void forget() { failures.clear(); }
}
