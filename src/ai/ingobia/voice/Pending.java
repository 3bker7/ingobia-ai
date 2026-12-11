package ai.ingobia.voice;

/**
 * The one plan waiting for a press. It is stored here when the screen opens, and the screen can take it
 * exactly once: the same id, not expired, never used before. What runs is the plan he read on the screen,
 * never a fresh answer from the model, so a second press or a stale screen cannot run anything new.
 */
public final class Pending {

    /** How long the screen stays valid. A screen left open for a minute is not a plan any more. */
    public static final long LIFE_MS = 120000L;

    private static String id;
    private static Plan plan;
    private static long expiresAt;
    private static boolean used;

    private Pending() { }

    public static synchronized String put(Plan p, long now) {
        id = "p" + now + "-" + (int) (Math.random() * 1000);
        plan = p;
        expiresAt = now + LIFE_MS;
        used = false;
        return id;
    }

    /** The plan for this id, once. Null when the id is wrong, the time is up, or it already ran. */
    public static synchronized Plan take(String wanted, long now) {
        if (id == null || plan == null) return null;
        if (wanted == null || !wanted.equals(id)) return null;
        if (used) return null;
        if (now > expiresAt) { clear(); return null; }
        used = true;
        Plan out = plan;
        plan = null;
        return out;
    }

    public static synchronized void cancel() { clear(); }

    private static void clear() { id = null; plan = null; used = true; }
}
