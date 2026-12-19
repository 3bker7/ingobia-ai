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
