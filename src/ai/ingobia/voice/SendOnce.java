package ai.ingobia.voice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One confirmation, one send, exactly once.
 *
 * The confirmation screen and the send are two moments, and between them anything can happen: the app can be
 * killed, the result can be slower than the timeout, the service can die while the message actually went, or he
 * can press the button twice. Every one of those is a way to send the same message twice, and a duplicated
 * message cannot be taken back.
 *
 * So the send is a record with states, not a boolean:
 *
 *   READY               nothing has left the phone, and a press may start the one send
 *   SENDING             the press happened; nothing may start again
 *   SENT                the message is in the thread and the box is empty
 *   FAILED_BEFORE_PRESS it provably never left the phone, so a retry is allowed
 *   UNKNOWN             it may have gone. Not retryable, ever. He is asked, not told.
 *
 * Two rules hold the whole thing, and both are enforced here rather than trusted to a caller:
 *
 *   1. a retry is allowed only in FAILED_BEFORE_PRESS, which by definition means the press never happened;
 *   2. there is exactly one record per confirmation, so a second tap finds the same record in a non-READY
 *      state and is absorbed. It is not a race between two handlers; it is one state machine.
 *
 * What the record covers, and what it does not: it is keyed on the confirmation he pressed, so it absorbs a second
 * press on the same live screen and lets the same words through as a new press later. The confirmation id lives in
 * memory, so after a process death a new press cannot be matched to the old record at all - the persisted line is
 * kept for the log and for a screen that is still alive, not as cross-death protection. The cross-death guard is
 * the token: a screen that Android rebuilt finds nothing to run, so nothing is sent twice from there either.
 */
public final class SendOnce {

    public static final int READY = 0;
    public static final int SENDING = 1;
    public static final int SENT = 2;
    public static final int FAILED_BEFORE_PRESS = 3;
    public static final int UNKNOWN = 4;

    public static final int ALLOWED = 0;
    public static final int REFUSED = 1;

    public static final String SAID_SENT = "اتبعتت";
    public static final String SAID_FAILED = "ماتبعتتش — محتاج تحاول تاني";
    public static final String SAID_UNKNOWN = "مش متأكد إنها اتبعتت — بص في الشات، ومش هبعت تاني لوحدي";

    private final String confirmationId;
    private int state = READY;

    /**
     * The on-disk journal, when one is attached, and what this send is.
     *
     * The state machine below lives in memory, so it protects a second tap on a screen that is still alive. It
     * cannot protect a press whose process died: a new press finds a new record in READY. That is the hole the
     * journal fills. With it attached, the intent is on disk and synced before the press, the outcome is written
     * after it, and a new record for the same action and the same thing finds the open line and starts UNKNOWN
     * instead of READY. Nothing is sent twice after a crash, and nothing is quietly lost either.
     */
    private static WriteAhead log;
    private String action = "";
    private String detail = "";
    private String openId;
    private int attempt;

    /** The journal in use, or null. The service attaches one when it starts a send. */
    public static synchronized WriteAhead journal() {
        return log;
    }

    /** Attach the journal every send writes to. One for the process, or none. */
    public static synchronized void attach(WriteAhead journal) {
        log = journal;
    }

    /**
     * One record per confirmation id: this is what absorbs a second tap. The key is the confirmation, never the
     * content: an identical message sent again later is a new press and must go, and keying on the words made
     * that impossible. The map is bounded, because a record per confirmation for ever is a leak.
     */
    private static final int KEEP = 64;
    private static final Map<String, SendOnce> records =
            new LinkedHashMap<String, SendOnce>(16, 0.75f, false) {
                protected boolean removeEldestEntry(Map.Entry<String, SendOnce> eldest) {
                    return size() > KEEP;
                }
            };

    private static int counter = 0;

    /** A new confirmation id, for a path that has no screen behind it. */
    public static synchronized String freshId(long now) {
        counter++;
        return "c" + now + "-" + counter;
    }

    private SendOnce(String id) {
        this.confirmationId = id == null ? "" : id;
    }

    /** The record for this confirmation, created on first use and reused after that. */
    public static synchronized SendOnce forConfirmation(String confirmationId) {
        return forConfirmation(confirmationId, "", "");
    }

    /**
     * The same, with what is being done and to whom, so the journal can tell one press from another across a
     * process death. A record whose action already has an open line starts UNKNOWN: it may have gone.
     */
    public static synchronized SendOnce forConfirmation(String confirmationId, String action, String detail) {
        String id = confirmationId == null ? "" : confirmationId;
        SendOnce r = records.get(id);
        if (r == null) {
            r = new SendOnce(id);
            records.put(id, r);
        }
        r.action = action == null ? "" : action;
        r.detail = detail == null ? "" : detail;
        if (r.state == READY && log != null && r.action.length() > 0 && !log.safeToStart(r.action, r.detail)) {
            r.state = UNKNOWN;      // an earlier attempt at the same thing has no ending: it may have gone
        }
        return r;
    }

    public synchronized int state() { return state; }

    /** How many records are held. Bounded on purpose: one per confirmation for ever would be a leak. */
    public static synchronized int held() { return records.size(); }

    public synchronized String id() { return confirmationId; }

    /**
     * The press. Allowed once, and only from READY. Everything else is refused, including the second of two
     * taps at the same instant, because the first one already moved the state.
     */
    public synchronized int begin(long now) {
        // a retry is allowed only from a failure that provably never pressed send; every other state is
        // already committed one way or the other, and a second start there would be the duplicate
        if (state != READY && state != FAILED_BEFORE_PRESS) return REFUSED;
        if (log != null && action.length() > 0) {
            if (!log.safeToStart(action, detail)) {
                state = UNKNOWN;
                return REFUSED;
            }
            attempt++;
            String id = confirmationId + "#" + attempt;
            try {
                log.begin(id, action, detail, now);
            } catch (Exception e) {
                return REFUSED;     // no line, no press: the intent has to be on disk before the action
            }
            openId = id;
        }
        state = SENDING;
        return ALLOWED;
    }

    /** The service or the screen proved the message is in the thread with an empty box. */
    public synchronized void sent() {
        sent(0L);
    }

    /** The same, with the time the proof arrived, so the journal records when it ended. */
    public synchronized void sent(long now) {
        if (state == SENT) return;
        // late evidence still counts: an unknown send that turns out to have gone is SENT, not a second send
        state = SENT;
        close(true, now);
    }

    /** The press never happened: nothing left the phone, so this one may be tried again. */
    public synchronized void failedBeforePress() {
        if (state == SENDING) {
            state = FAILED_BEFORE_PRESS;
            close(false, 0L);
        }
    }

    /** The result did not arrive in time. It may have gone, so it is unknown and never retried. */
    public synchronized void timedOut() {
        if (state == SENDING) state = UNKNOWN;     // the line stays open on purpose: nobody saw how it ended
    }

    private void close(boolean ok, long now) {
        if (log == null || openId == null) return;
        try {
            log.finish(openId, ok, ok ? "في الشات" : "ماتضغطش", now);
        } catch (Exception ignored) {
            // the line stays open, which is the safe direction: the next press asks instead of repeating
        }
        openId = null;
    }

    /**
     * What the screen says. Both halves are needed: the message in the thread and the box empty. Half of it
     * proves nothing and leaves the state where it was.
     */
    public synchronized void observedOnScreen(boolean inThread, boolean boxEmpty) {
        if (inThread && boxEmpty) state = SENT;
    }

    /** Only a provable failure before the press may be retried. */
    public static boolean mayRetry(int state) {
        return state == FAILED_BEFORE_PRESS;
    }

    /** What he hears. Unknown asks him to look; it never claims success and never claims failure. */
    public static String said(int state) {
        if (state == SENT) return SAID_SENT;
        if (state == FAILED_BEFORE_PRESS) return SAID_FAILED;
        if (state == UNKNOWN) return SAID_UNKNOWN;
        if (state == SENDING) return "بيبعت…";
        return "";
    }

    /** The token written to disk. No text, no name: the confirmation id and the state only. */
    public synchronized String persist() {
        return confirmationId + "|" + state;
    }

    /**
     * Read back after a restart. A record that was SENDING when the process died is UNKNOWN, because the
     * press may already have happened, and the app must ask rather than send again.
     */
    public static synchronized SendOnce restore(String confirmationId, String blob, long now) {
        if (blob == null || blob.length() == 0) return null;
        int bar = blob.lastIndexOf('|');
        if (bar < 0) return null;
        int saved;
        try {
            saved = Integer.parseInt(blob.substring(bar + 1).trim());
        } catch (Throwable t) {
            return null;
        }
        SendOnce r = forConfirmation(confirmationId);
        if (saved == SENDING || saved == UNKNOWN) {
            r.state = UNKNOWN;
        } else if (saved == SENT) {
            r.state = SENT;
        } else if (saved == FAILED_BEFORE_PRESS) {
            r.state = FAILED_BEFORE_PRESS;
        }
        return r;
    }

    /** One line for the log page. Never the message, never the name. */
    public synchronized String line() {
        return "send · " + code() + " · " + confirmationId.length() + "حرف";
    }

    public synchronized String code() {
        if (state == SENT) return "sent";
        if (state == SENDING) return "sending";
        if (state == FAILED_BEFORE_PRESS) return "failed-before-press";
        if (state == UNKNOWN) return "unknown";
        return "ready";
    }

    /** Tests and a fresh install: drop every record. */
    public static synchronized void clearAll() {
        records.clear();
    }
}
