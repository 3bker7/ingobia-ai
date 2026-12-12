package ai.ingobia.voice;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * A one-shot token for an action the confirmation screen is allowed to perform exactly once.
 *
 * A boolean field in the activity is not a guard. Android recreates an activity on a rotation, and on a 3 GB
 * phone it kills and restores one while a slow walk is running; both times the field comes back false and the
 * payload is still in the Intent, so the button is live again and the status posts twice or the call dials
 * twice. Saved instance state does not cover process death, and process death is what happens on his phone.
 *
 * So the payload lives here, keyed by an id, taken exactly once and expiring, which is what ConfirmPlan already
 * did with Pending. The screen receives only the id; the second press finds nothing to take, and the refusal is
 * a sentence rather than a silent no-op.
 */
public final class Token {

    /** How long a confirmation stays usable. Past this, the screen may not even be the one he is looking at. */
    public static final long LIFE_MS = 120000L;

    public static final String SAID_USED = "الشاشة دي اتعملت خلاص — مش هعملها تاني";
    public static final String SAID_EXPIRED = "الشاشة دي قديمة — قول الطلب تاني";
    /** A screen that Android rebuilt: the payload was taken by the instance before it, and nothing ran. */
    public static final String SAID_RECREATED = "الشاشة اتفتحت تاني — اقفلها واطلبها من الأول، مفيش حاجة اتعملت";

    private static final class Slot {
        final String kind;
        final String payload;
        final long expiresAt;
        Slot(String k, String p, long at) { kind = k; payload = p; expiresAt = at; }
    }

    private static final Map<String, Slot> slots = new HashMap<String, Slot>();
    private static int counter = 0;

    private Token() { }

    /** Puts the payload and returns the id the screen is given. The payload never travels in the Intent. */
    public static synchronized String put(String kind, String payload, long now) {
        counter++;
        String id = "t" + now + "-" + counter;
        slots.put(id, new Slot(kind == null ? "" : kind, payload == null ? "" : payload, now + LIFE_MS));
        sweep(now);
        return id;
    }

    /** The payload, once. Null when the id is wrong, the kind does not match, the time is up, or it was used. */
    public static synchronized String take(String kind, String id, long now) {
        if (id == null) return null;
        Slot s = slots.get(id);
        if (s == null) return null;
        if (kind != null && !s.kind.equals(kind)) return null;
        if (now > s.expiresAt) {
            // expired is not used: it stays until the sweep, so the sentence he reads can say "this is old"
            // rather than "you already did this", which are different things to him
            return null;
        }
        slots.remove(id);
        return s.payload;
    }

    /** True when this token is still there to be taken: used to tell "already used" from "expired" in words. */
    public static synchronized boolean present(String id) {
        return id != null && slots.containsKey(id);
    }

    public static synchronized void cancel(String id) {
        if (id != null) slots.remove(id);
    }

    public static synchronized void sweep(long now) {
        Iterator<Map.Entry<String, Slot>> it = slots.entrySet().iterator();
        while (it.hasNext()) {
            if (now > it.next().getValue().expiresAt) it.remove();
        }
    }

    /** What he is told when a press finds nothing to run. */
    public static String said(String id) {
        return present(id) ? SAID_EXPIRED : SAID_USED;
    }

    /** Tests only. */
    public static synchronized void clearAll() {
        slots.clear();
    }
}
