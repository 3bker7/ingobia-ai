package ai.ingobia.voice;

/**
 * What the app says while he records a route with his own hand.
 *
 * <p>The recorder is his hand's, and the app is the one walking beside him. A man who cannot see the screen needs a
 * companion, not an instruction: every line says what just happened and what to do next, one breath at a time, and
 * the question at the end is answered with one word.
 *
 * <p>Main's rule of 23 December holds here as everywhere: no line explains what the app cannot do, and no line claims
 * more than was actually recorded. A step that could not be read says so and lets him carry on; nothing is invented to
 * fill the gap.
 */
public final class RecordSay {

    private RecordSay() { }

    /** Before anything: what is about to happen, in his words, and who moves. */
    public static final String START = "هنسجل الحركة مع بعض. اعمل اللي بتعمله بإيدك، وأنا هسجل كل دوسة.";

    /** After each recorded press: what was taken, and that he can carry on. */
    public static String step(int n, String label) {
        String what = label == null || label.trim().length() == 0 ? "دوسة" : label.trim();
        return "سجلت " + n + ": «" + what + "». كمّل.";
    }

    /** A press whose screen could not be read: it is not recorded, and it is not a wall either. */
    public static final String UNREADABLE = "الدوسة دي ماعرفتش أقرا شاشتها. كمّل، وأنا هسجل اللي بعدها.";

    /** Nothing was pressed at all: he has not started, and that is fine. */
    public static final String EMPTY = "لسه ماسجلتش ولا دوسة. اعمل الحركة بإيدك وأنا وراك.";

    /** The end: how many steps, and the one question that saves them. */
    public static String doneAsk(int n, String name) {
        String what = name == null || name.trim().length() == 0 ? "الحركة" : name.trim();
        return "سجلت " + n + " خطوات. أحفظهم باسم «" + what + "»؟";
    }

    /** Saved: what will happen the next time he asks for it - and nothing more than that. */
    public static String saved(String name) {
        String what = name == null || name.trim().length() == 0 ? "الحركة" : name.trim();
        return "حفظت. أول ما تقول «افتح " + what + "» هستخدم المسار ده.";
    }

    /** Refused or dropped: say what stands, without pretending anything was kept. */
    public static final String NOT_SAVED = "مفيش حاجة اتحفظت. المسار اللي كان موجود زي ما هو.";

    /** True when a line is short enough to say in one breath and, if it asks, asks one question at the end. */
    public static boolean oneBreath(String line) {
        if (line == null) return false;
        String t = line.trim();
        if (t.length() == 0) return false;
        if (t.indexOf('؟') >= 0 && (t.indexOf('؟') != t.lastIndexOf('؟') || !t.endsWith("؟"))) return false;
        return t.split("\\s+").length <= SectionPath.MAX_WORDS;
    }
}
