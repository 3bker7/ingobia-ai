package ai.ingobia.voice;

/**
 * The two ways out of the log, and the words that keep them apart. The safe copy is the default: the
 * shape of every command with his dictated sentence replaced by its length. The full copy carries what
 * he actually said, so it says so on the button and again under it before anyone presses.
 *
 * The safe copy removes the two lines that hold his dictated sentence, and replaces the person's name
 * in the result lines with «…» while keeping the rest of the line, including the reason a command
 * failed: «بتتكلم مع …»، «مقدرتش أبعت لـ… — المفتاح مرفوض». So it is diagnosable without saying who he
 * spoke to, and the full copy is the only one that carries either.
 */
public final class LogCopy {

    /**
     * What this page is called, and what its button on the settings screen says.
     *
     * <p>Ahmed's screen review, 19 December, item 13: «اللوج» is a word from a workshop, not from his kitchen. The page
     * is what happened in the app, in his words, and the button says so.
     */
    public static final String TITLE = "اللي حصل في التطبيق";

    /** What the page says it is showing, and what it says when there is nothing yet. */
    public static final String SUB = "آخر حاجة حصلت في التطبيق — من غير كلامك";
    public static final String EMPTY = "لسه مفيش حاجة اتسجلت";

    /**
     * The lines he is shown: the last few that are in his Arabic, newest first.
     *
     * <p>A line with Latin in it is the app talking to itself - a package name, an engine name - and it is left out
     * (item 18, 19 December: the page was a developer's log in English).
     */
    public static String readable(String trail, int lines) {
        if (trail == null || trail.trim().length() == 0) return "";
        String[] all = trail.split("\n");
        StringBuilder out = new StringBuilder();
        int kept = 0;
        for (int i = all.length - 1; i >= 0 && kept < lines; i--) {
            String l = all[i].trim();
            if (l.length() == 0) continue;
            if (l.matches(".*[A-Za-z].*")) continue;
            if (out.length() > 0) out.append("\n");
            out.append(l);
            kept++;
        }
        return out.toString();
    }
    public static final String CHIP = "اللي حصل";

    public static final String SAFE_LABEL = "انسخ اللي حصل";
    public static final String FULL_LABEL = "انسخ اللي حصل كامل";
    public static final String FULL_WARNING = "الكامل فيه كلامك انت — ابعته بس لو محتاج";
    public static final String SAFE_DONE = "اتنسخ — من غير كلامك";
    public static final String FULL_DONE = "اتنسخ بالكامل — ده فيه كلامك انت";

    private LogCopy() { }

    public static String safe(String log) { return LogMask.maskAll(log); }

    public static String full(String log) { return log == null ? "" : log; }
}
