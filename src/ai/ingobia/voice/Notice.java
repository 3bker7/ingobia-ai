package ai.ingobia.voice;

/**
 * The middle of the screen, for the three things he needs there and nothing else: what is running
 * right now, that the app is waiting for his press, and the result or the exact failure. Every
 * state replaces the same line, so his eye never has to hunt for it, and a finished line clears
 * itself after a few seconds.
 *
 * No Android code in here on purpose: the wording is testable off a phone, and the screen that
 * shows it is whatever implements Screen.
 */
public final class Notice {

    /** How long a finished line stays before it clears itself. A failure stays longer: it gets read. */
    public static final long RESULT_MS = 6000L;
    public static final long FAIL_MS = 9000L;

    public static final String WAITING = "مستني تأكيدك";
    public static final int MAX = 80;

    public interface Screen {
        /** text is never null; hideAfterMs of 0 means it stays until something replaces it. */
        void notice(String text, long hideAfterMs);
    }

    /** The sentence the notification shows when the phone has no Arabic voice at all. */
    static final String NO_VOICE_LINE = "التليفون ده مالوش صوت عربي — الكلام مكتوب هنا";

    private static volatile Screen live;
    /**
     * Whether this phone can speak Arabic. The Android side sets it once it knows, because asking needs a
     * TextToSpeech engine and this class stays free of Android so it can be tested.
     */
    private static volatile boolean arabicVoice = true;

    public static void voiceAvailable(boolean has) { arabicVoice = has; }

    private Notice() { }

    public static void attach(Screen s) { live = s; }

    public static void detach(Screen s) { if (live == s) live = null; }

    public static boolean attached() { return live != null; }

    public static void running(Command c) { show(runningLine(c), 0); }

    public static void begin(String what) {
        String t = oneLine(what);
        show(t.length() == 0 ? "جاري تنفيذ" : "جاري تنفيذ: " + t, 0);
    }

    public static void waiting() { show(WAITING, 0); }

    /** A line shown exactly as written, for the sentences that are already a whole sentence. */
    public static void plain(String text, long hideAfterMs) { show(oneLine(text), hideAfterMs); }

    public static void result(String text) {
        show(resultLine(text), RESULT_MS);
        // the elder screen is told here, once, so a result cannot reach the notification and miss the big screen
        ElderFeed.result(resultLine(text), true);
    }

    public static void failed(String text) {
        show(failLine(text), FAIL_MS);
        ElderFeed.result(failLine(text), false);
    }

    public static void clear() { show("", 0); }

    private static void show(String text, long hideAfterMs) {
        Screen s = live;
        if (s == null) return;
        // the notification is its own surface: when the phone has no Arabic voice it says so here too, because a
        // result arrives exactly when he is not looking at the screen
        String line = text;
        try { line = Elder.noticeLine(text, arabicVoice, NO_VOICE_LINE); }
        catch (Throwable ignored) { }
        try { s.notice(line, hideAfterMs); } catch (Throwable ignored) { }
    }

    /** «جاري تنفيذ: <الأمر>» — the command in words, never a bare type name. */
    public static String runningLine(Command c) {
        if (c == null) return "جاري تنفيذ";
        String what;
        switch (c.type) {
            case Command.CALL:
            case Command.DIAL: what = with(c, "اتصال بـ"); break;
            case Command.OPEN_APP: what = with(c, "فتح "); break;
            case Command.WA_STATUS: what = "نشر حالة واتساب"; break;
            case Command.WA_MESSAGE: what = with(c, "رسالة واتساب لـ"); break;
            case Command.LAST_CALL: what = "آخر مكالمة"; break;
            case Command.MISSED_CALLS: what = "المكالمات اللي فاتت"; break;
            case Command.SEARCH_IN: what = with(c, "بحث في "); break;
            case Command.UPDATE: what = "تحديث البرنامج"; break;
            case Command.REMEMBER: what = "حاجة تحفظها"; break;
            case Command.RECALL: what = "اللي فاكره"; break;
            default: what = "";
        }
        what = oneLine(what);
        return what.length() == 0 ? "جاري تنفيذ" : "جاري تنفيذ: " + what;
    }

    public static String resultLine(String text) {
        String t = oneLine(text);
        return t.length() == 0 ? "تم" : t;
    }

    public static String failLine(String text) {
        String t = oneLine(text);
        return t.length() == 0 ? "مقدرتش أكمّل" : t;
    }

    /** The prefix plus what the command is about, or the prefix alone when there is nothing to add. */
    private static String with(Command c, String prefix) {
        String t = c == null || c.target == null ? "" : c.target.trim();
        if (t.length() > 0) return prefix + t;
        // nothing to name: the line still reads as a sentence, without a dangling «بـ»
        String p = prefix.trim();
        if (p.endsWith(" بـ")) p = p.substring(0, p.length() - 3).trim();
        if (p.endsWith(" لـ")) p = p.substring(0, p.length() - 3).trim();
        return p;
    }

    /** One line, no stray breaks, short enough to read at a glance. */
    public static String oneLine(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').replace('\r', ' ').trim();
        while (t.contains("  ")) t = t.replace("  ", " ");
        if (t.length() > MAX) t = t.substring(0, MAX - 1).trim() + "…";
        return t;
    }
}
