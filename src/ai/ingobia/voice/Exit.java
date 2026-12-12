package ai.ingobia.voice;

/**
 * What ended the last run, decided from two files and nothing else.
 *
 * He reported the app exiting, and we had no evidence for either a crash or a system kill. The two need
 * different answers from him: a crash is our bug and the record says where; a kill by ColorOS is the phone
 * managing memory and the answer is the autostart and battery settings. So the app writes a heartbeat while it
 * runs and clears it on a clean exit, and on the next start the absence of a clean exit tells it which happened.
 *
 * Pure, so the decision can be tested without a phone: the files are the caller's business.
 */
public final class Exit {

    public static final int CLEAN = 0;
    /** The process vanished without a clean exit and without a Java crash: the system took it. */
    public static final int KILLED_BY_SYSTEM = 1;
    /** There is a crash record: an exception reached the top and was written down. */
    public static final int CRASHED = 2;

    public static final String SAID_KILLED = "النظام قفل البرنامج — التليفون بيدير الذاكرة لوحده. "
            + "من إعدادات التطبيق في التليفون: اسمح بالتشغيل التلقائي، وخلّي البطارية متقفلوش، "
            + "وشيل البرنامج من قايمة التنضيف.";
    public static final String SAID_CRASHED = "البرنامج وقع — التفاصيل محفوظة، و«صدّر» هيطلعها";
    public static final String SAID_CLEAN = "";

    private Exit() { }

    /**
     * @param cleanExit the heartbeat file was cleared by the last run's own exit
     * @param crashFile a crash record exists and is newer than the last clean start
     */
    public static int classify(boolean cleanExit, boolean crashFile) {
        if (crashFile) return CRASHED;
        if (!cleanExit) return KILLED_BY_SYSTEM;
        return CLEAN;
    }

    /** The sentence for the log page. Empty for a clean exit, because there is nothing to say. */
    public static String said(int kind) {
        if (kind == CRASHED) return SAID_CRASHED;
        if (kind == KILLED_BY_SYSTEM) return SAID_KILLED;
        return SAID_CLEAN;
    }

    /** One token for the machine log. */
    public static String code(int kind) {
        if (kind == CRASHED) return "crashed";
        if (kind == KILLED_BY_SYSTEM) return "killed-by-system";
        return "clean";
    }
}
