package ai.ingobia.voice;

/**
 * Whether the part of the app that listens is actually running, said in his words and never silently.
 *
 * On this phone the operating system is the thing most likely to kill it: ColorOS stops background services
 * and the accessibility service when the screen turns off. The app cannot prevent that, and pretending it can
 * would be worse than saying it. What it can do is notice, say it plainly, offer one press to come back, and
 * not turn into a silent restart loop that hides the problem.
 */
public final class Alive {

    /** Restarts inside this window count towards the loop guard. */
    public static final long LOOP_WINDOW_MS = 10L * 60L * 1000L;
    /** More restarts than this inside the window is a loop, not a recovery. */
    public static final int MAX_RESTARTS = 3;

    public static final String STOPPED_TITLE = "الخدمة وقفت — دوس ترجع شغالة";
    public static final String LOOP_LINE = "الخدمة بتقف كل شوية — مش هحاول أشغلها لوحدي تاني، دوس ترجع شغالة";

    private static long startedAt;
    private static long lastStopAt;
    private static String lastStopCode = "";
    private static int restarts;
    private static boolean givingUp;

    private Alive() { }

    /** A service that has just come up. Returns false when this is a loop rather than a recovery. */
    public static boolean start(long now) {
        if (lastStopAt > 0 && now - lastStopAt < LOOP_WINDOW_MS) {
            restarts++;
        } else {
            restarts = 0;
            givingUp = false;
        }
        if (restarts > MAX_RESTARTS) givingUp = true;
        startedAt = now;
        lastStopAt = 0;
        return !givingUp;
    }

    /** A service that has gone away. The code says why, in one ASCII token, for the report. */
    public static void stop(long now, String code) {
        lastStopAt = now;
        lastStopCode = code == null ? "" : code;
        startedAt = 0;
    }

    public static boolean givingUp() { return givingUp; }
    public static int restarts() { return restarts; }
    public static String lastStopCode() { return lastStopCode; }
    public static long lastStopAt() { return lastStopAt; }
    public static long startedAt() { return startedAt; }

    /** How long it has been up, or how long it has been down. Both are facts, and both are useful. */
    public static String upLine(long now) {
        if (startedAt > 0) return "الخدمة شغالة من " + duration(now - startedAt);
        if (lastStopAt > 0) return "الخدمة وقفت من " + duration(now - lastStopAt);
        return "الخدمة لسه مبتدتش من أول ما فتحت البرنامج";
    }

    /** What the notification says: the time it stopped, and one press to come back. */
    public static String stopSentence(long now) {
        if (lastStopAt <= 0) return STOPPED_TITLE;
        return "الخدمة وقفت الساعة " + clock(lastStopAt) + " — دوس ترجع شغالة";
    }

    /**
     * When the phone's own battery management is what killed it, say so and point at the settings path this
     * phone actually has, instead of pretending the app can fix it.
     */
    public static String batterySentence(Dict dict, String skin, String app, long now) {
        // the skin is what this class is given; the model is not known here, so the guide says the path is
        // the skin's rather than pretending it is his own
        OemPath.Guide g = OemPath.forDevice(dict, Device.skinOnly(skin), OemPath.BATTERY, app);
        String base = "التليفون قفل الخدمة عشان البطارية";
        if (g.missing) return base + " — مش عندي مسار الإعدادات لتليفونك، هدور عليه معاك";
        return base + " — الطريق على تليفونك: " + g.all();
    }

    /** A duration in his words: seconds, minutes, hours, and the hours and minutes together. */
    public static String duration(long ms) {
        long sec = ms / 1000L;
        if (sec < 60) return Calc.toArabicDigits("" + Math.max(1, sec)) + " ثانية";
        long min = sec / 60L;
        if (min < 60) return Calc.toArabicDigits("" + min) + (min == 1 ? " دقيقة" : " دقيقة");
        long hours = min / 60L;
        long rest = min % 60L;
        String h = Calc.toArabicDigits("" + hours) + (hours == 1 ? " ساعة" : " ساعة");
        if (rest == 0) return h;
        return h + " و" + Calc.toArabicDigits("" + rest) + " دقيقة";
    }

    /** The wall clock as he reads it: ٣:٤٠ م. */
    public static String clock(long at) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        int h = c.get(java.util.Calendar.HOUR);
        if (h == 0) h = 12;
        int m = c.get(java.util.Calendar.MINUTE);
        String mm = (m < 10 ? "٠" : "") + m;
        String half = c.get(java.util.Calendar.AM_PM) == java.util.Calendar.AM ? "ص" : "م";
        return Calc.toArabicDigits("" + h) + ":" + Calc.toArabicDigits(mm) + " " + half;
    }

    /** For a test or a fresh process. */
    public static void reset() {
        startedAt = 0;
        lastStopAt = 0;
        lastStopCode = "";
        restarts = 0;
        givingUp = false;
    }
}
