package ai.ingobia.voice;

/**
 * The one plan waiting for a press. It is stored here when the screen opens, and the screen can take it
 * exactly once: the same id, not expired, never used before. What runs is the plan he read on the screen,
 * never a fresh answer from the model, so a second press or a stale screen cannot run anything new.
 */
public final class Pending {

    /** How long the screen stays valid. A screen left open for a minute is not a plan any more. */
    public static final long LIFE_MS = 120000L;

    private static final class Slot {
        final Plan plan;
        final long expiresAt;
        Slot(Plan p, long at) { plan = p; expiresAt = at; }
    }

    /** Keyed by id: a second screen opening does not throw away the first one's plan. */
    private static final java.util.Map<String, Slot> slots = new java.util.HashMap<String, Slot>();

    private Pending() { }

    public static synchronized String put(Plan p, long now) {
        String id = "p" + now + "-" + (int) (Math.random() * 100000);
        slots.put(id, new Slot(p, now + LIFE_MS));
        return id;
    }

    /** The plan for this id, once. Null when the id is wrong, the time is up, or it already ran. */
    public static synchronized Plan take(String wanted, long now) {
        if (wanted == null) return null;
        Slot s = slots.remove(wanted);      // one press: the entry is gone whether it ran or expired
        if (s == null) return null;
        if (now > s.expiresAt) return null;
        return s.plan;
    }

    /** Cancels the plan this screen is showing, and leaves any other screen's plan alone. */
    public static synchronized void cancel(String wanted) {
        if (wanted != null) slots.remove(wanted);
    }

    /** Drops everything that has run out of time. */
    public static synchronized void sweep(long now) {
        java.util.Iterator<java.util.Map.Entry<String, Slot>> it = slots.entrySet().iterator();
        while (it.hasNext()) {
            if (now > it.next().getValue().expiresAt) it.remove();
        }
    }
}
