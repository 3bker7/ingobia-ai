package ai.ingobia.voice;

/**
 * What the app says while he records a route with his own hand.
 *
 * <p>The recorder is his hand's, and the app is the one walking beside him. A man who cannot see the screen needs a
 * companion, not an instruction: every line says what just happened and what to do next, in one breath, and the
 * question at the end is answered with one word.
 *
 * <p>Main's five corrections of 23 December, each closing a real hole: he is told the word that ends the recording
 * (otherwise he records forever or goes quiet), the reminder comes every third press (a man who cannot see the screen
 * forgets), counts are said in words rather than digits and colons, the app's name is in the save question (a story in
 * Instagram and a story in Facebook would otherwise collide on one name), and an existing route with the same name is
 * asked about before it is replaced - a route he recorded by hand is not something to throw away quietly.
 */
public final class RecordSay {

    private RecordSay() { }

    private static final String[] CARDINAL = {"", "واحدة", "اتنين", "تلات", "أربع", "خمس", "ست", "سبع", "تمانية",
            "تسعة", "عشرة"};
    private static final String[] ORDINAL = {"", "الأولى", "التانية", "التالتة", "الرابعة", "الخامسة", "السادسة",
            "السابعة", "التامنة", "التاسعة", "العاشرة"};

    static String cardinal(int n) {
        return n >= 1 && n < CARDINAL.length ? CARDINAL[n] : String.valueOf(n);
    }

    static String ordinal(int n) {
        return n >= 1 && n < ORDINAL.length ? ORDINAL[n] : String.valueOf(n);
    }

    /** Before anything: what happens, who moves, and the word that ends it. */
    public static final String START = "هنسجل الحركة مع بعض. اعمل اللي بتعمله بإيدك وقول «خلصت» لما توصل.";

    /**
     * After a recorded press. Every third one reminds him how to finish: the reminder is cheaper than another press he
     * did not mean to make.
     */
    public static String step(int n, String label) {
        String what = label == null || label.trim().length() == 0 ? "دوسة" : label.trim();
        if (n <= 1) return "سجلت دوسة واحدة: «" + what + "». كمّل.";
        if (n % 3 == 0) return "سجلت " + cardinal(n) + " دوسات. كمّل، ولما تخلص قول «خلصت».";
        return "سجلت الدوسة " + ordinal(n) + ": «" + what + "». كمّل.";
    }

    /** A press whose screen could not be read: it is not recorded, and it is not a wall either. */
    public static final String UNREADABLE = "الدوسة دي ماعرفتش أقرا شاشتها. كمّل، وأنا هسجل اللي بعدها.";

    /** Nothing was pressed at all: he has not started, and that is fine. */
    public static final String EMPTY = "لسه ماسجلتش ولا دوسة. اعمل الحركة بإيدك وقول «خلصت» لما توصل.";

    /**
     * The end: how many presses, in which app, and one question. A step that could not be read is said here rather
     * than at the end on its own, so he knows about the gap before he agrees to keep it.
     */
    public static String doneAsk(int n, String app, String name, boolean gap) {
        String where = app == null || app.trim().length() == 0 ? "البرنامج" : app.trim();
        String what = name == null || name.trim().length() == 0 ? "الحركة" : name.trim();
        String count = "سجلت " + cardinal(n) + " دوسات في " + where;
        if (gap) count = count + "، وخطوة ماعرفتش أسجلها";
        return count + ". أحفظهم باسم «" + what + "»؟";
    }

    /** Saved: what will happen next time, with the app named so two routes cannot share one sentence. */
    public static String saved(String name, String app) {
        String where = app == null || app.trim().length() == 0 ? "البرنامج" : app.trim();
        String what = name == null || name.trim().length() == 0 ? "الحركة" : name.trim();
        return "حفظت. أول ما تقول «افتح " + what + " على " + where + "» هستخدم المسار ده.";
    }

    /** A route with the same name is replaced only after he says so. */
    public static String replaceAsk(String name, String app) {
        String where = app == null || app.trim().length() == 0 ? "البرنامج" : app.trim();
        String what = name == null || name.trim().length() == 0 ? "الحركة" : name.trim();
        return "فيه مسار قديم باسم «" + what + "» في " + where + ". أستبدله بالجديد؟";
    }

    /**
     * He left the app while recording (main, 23 December). A step recorded outside the app would replay somewhere else
     * entirely, so the recording stops and asks - it does not save by itself and it does not throw his work away.
     */
    public static String leftApp(String app) {
        String where = app == null || app.trim().length() == 0 ? "البرنامج" : app.trim();
        return "خرجت من " + where + ". أحفظ اللي سجلته؟";
    }

    /** The back button is not a step: it takes the last press off, and the route keeps only real presses. */
    public static final String BACK_UNDO = "الرجوع مش خطوة. شيلت آخر دوسة. كمّل.";

    /** Back with nothing to take off: still not a step, and nothing to undo. */
    public static final String BACK_EMPTY = "الرجوع مش خطوة، ومفيش دوسة تتشال. كمّل.";

    /**
     * The one settings trip the recorder needs. Main's correction, 23 December: «الإعدادات › إمكانية الوصول › إنجوبيا»
     * is a path written for somebody who can see the screen. The app opens that screen itself and then says one action,
     * so what he hears is a thing to do, not an address.
     */
    public static final String A11Y_OPENED = "فتحت لك شاشة إمكانية الوصول. دوّر على «إنجوبيا» في القايمة وشغّله.";

    /** And when he comes back with the service running. */
    public static final String A11Y_ON = "تمام، الإذن شغال.";

    /** Kept for the places that cannot open the screen: the same trip, said as a fallback. */
    public static final String A11Y = "محتاج تشغّل إذن الوصول الأول — الإعدادات › إمكانية الوصول › إنجوبيا";

    /** The step cap: it stops, and says so, rather than recording a route nobody could follow. */
    public static String cap() {
        return "وصلت لحد التسجيل. هوقف هنا. أحفظ اللي سجلته؟";
    }

    /** Refused or dropped: say what stands, without pretending anything was kept. */
    public static final String NOT_SAVED = "مفيش حاجة اتحفظت. المسار اللي كان موجود زي ما هو.";

    /** True when a line is short enough to say in one breath and, if it asks, asks one question at the end. */
    public static boolean oneBreath(String line) {
        if (line == null) return false;
        String t = line.trim();
        if (t.length() == 0) return false;
        if (t.indexOf('؟') >= 0 && (t.indexOf('؟') != t.lastIndexOf('؟') || !t.endsWith("؟"))) return false;
        return t.split("\\s+").length <= 16;
    }
}
