package ai.ingobia.voice;

/**
 * The one command waiting for a permission answer. A request is tied to the permission code it asked
 * with and to a deadline: an answer that belongs to some other request, or arrives too late, runs
 * nothing. Pure logic, so it can be tested off the device.
 */
public final class Ask {

    /** An answer that arrives later than this is not an answer to this request. */
    public static final long TTL_MS = 120000L;

    public static final class Req {
        public final Command cmd;
        public final Object sink;
        public final int code;
        public final long at;
        Req(Command c, Object s, int code, long at) { cmd = c; sink = s; this.code = code; this.at = at; }
    }

    private static Req pending;
    private static boolean lastExpired;

    private Ask() { }

    /** Only one command can ever be waiting: a new request replaces the old one. */
    public static synchronized void put(Command c, Object sink, int code) {
        putAt(c, sink, code, System.currentTimeMillis());
    }

    /** Same, with the clock handed in, so the deadline can be tested without waiting for it. */
    public static synchronized void putAt(Command c, Object sink, int code, long at) {
        pending = new Req(c, sink, code, at);
    }

    /** Takes the waiting command only if this answer is for it and it has not gone stale. */
    public static synchronized Req take(int code) {
        lastExpired = false;
        Req r = pending;
        if (r == null) return null;
        if (r.code != code) return null;                 // an answer for a different request
        pending = null;
        if (System.currentTimeMillis() - r.at > TTL_MS) {
            lastExpired = true;                          // so the owner is told the command was dropped
            return null;
        }
        return r;
    }

    /** True when the last take() threw away a request that had waited too long. */
    public static synchronized boolean lastExpired() { return lastExpired; }

    public static synchronized void clear() { pending = null; }

    public static synchronized boolean waiting() { return pending != null; }
}
