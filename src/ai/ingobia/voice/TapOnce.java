package ai.ingobia.voice;

/**
 * One tap inside another app, written down before it happens and answered after.
 *
 * A posted status or a sent message that runs twice is public and cannot be taken back, and «انشر حالة» is the
 * command he gave as his own example. A tap is the moment a plan touches the phone, so it gets the same rule the
 * send got: the intent on disk and synced first, the outcome after, and a tap whose ending nobody saw becomes a
 * question instead of a second tap.
 *
 * Opening an app is deliberately outside this: it changes nothing in the world, and asking him about it would be
 * noise. What is covered is a tap on a control inside an app, which is where a post or a call actually happens.
 */
public final class TapOnce {

    public static final int ALLOWED = 0;
    public static final int ASK = 1;        // an earlier tap on the same control has no ending: he is asked
    public static final int REFUSED = 2;    // the line could not be written, so the tap does not happen

    private final WriteAhead log;
    private final String action;
    private final String detail;
    private String openId;
    private int attempt;

    public TapOnce(WriteAhead log, String action, String detail) {
        this.log = log;
        this.action = action == null ? "" : action;
        this.detail = detail == null ? "" : detail;
    }

    /** The gate, called at the moment of the press and not at the confirmation screen. */
    public int start(long now) {
        if (log == null || action.length() == 0) {
            return ALLOWED;     // no journal: the tap is not written down, which the row says plainly
        }
        if (!log.safeToStart(action, detail)) {
            return ASK;
        }
        attempt++;
        String id = action + ":" + detail + "#" + now + "-" + attempt;
        try {
            log.begin(id, action, detail, now);
        } catch (Exception e) {
            return REFUSED;
        }
        openId = id;
        return ALLOWED;
    }

    /** What was seen afterwards. A tap that failed is closed, so the next attempt is allowed. */
    public void done(boolean ok, String observed, long now) {
        if (log == null || openId == null) {
            return;
        }
        try {
            log.finish(openId, ok, observed, now);
        } catch (Exception ignored) {
            // the line stays open on purpose: the next tap asks instead of repeating
        }
        openId = null;
    }

    /** What he hears when the same tap may already have happened. */
    public String ask() {
        return "الضغطة دي بدأت وماعرفتش خلصت ولا لأ. حصلت فعلًا؟";
    }

    /** The action name a tap is recorded under, so every caller spells it the same way. */
    public static String actionFor(String pkg) {
        return "TAP " + (pkg == null ? "" : pkg);
    }
}
