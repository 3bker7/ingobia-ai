package ai.ingobia.voice;

/**
 * «شيل تذكير الكهربا»: which reminder he wants taken away.
 *
 * <p>The app used to answer «مش بعرف أشيل منبه أو مؤقت» for every one of these. It can: the reminder is in a list, and the
 * words he says are matched against it. This decides whether the sentence is such a request and what it names.
 */
public final class TakeAway {

    private TakeAway() { }

    /** The verbs that take something back, and the things it can take back. */
    static final String[] VERBS = {"شيل", "امسح", "الغي", "ألغي", "الغى", "ألغى", "بطل", "وقف"};
    // the plural is the same thing: «شيل الموعد من التذكيرات» was not read as taking a reminder back, and the app
    // answered it with a time question (found 20 December, sweeping every cancel verb against every reminder name)
    static final String[] THINGS = {"تذكير", "التذكير", "تذكيرات", "التذكيرات", "منبه", "المنبه", "منبهات", "المنبهات",
        "مؤقت", "المؤقت"};

    /** Words that say nothing about which one: they are the verb and the thing, not the name. */
    static final String[] NOT_A_NAME = {"شيل", "امسح", "الغي", "ألغي", "الغى", "ألغى", "بطل", "وقف", "تذكير",
        "التذكير", "تذكيرات", "التذكيرات", "منبه", "المنبه", "منبهات", "المنبهات", "مؤقت", "المؤقت", "بتاع", "على",
        "عن", "من", "ده", "دي", "دا", "الي", "اللي",
        // «كل» names no reminder: «الغي كل التذكيرات» is the whole list, and it asks which one
        "كل", "كله", "كلهم", "جميع"};

    /** True when the sentence asks to take a reminder back, and names something to find it by. */
    public static boolean asks(String said) {
        String[] t = Reminders.words(said);
        if (t.length == 0) return false;
        boolean verb = false, thing = false;
        for (int i = 0; i < t.length; i++) {
            if (has(t[i], VERBS)) verb = true;
            if (has(t[i], THINGS)) thing = true;
        }
        return verb && thing && name(said).length() > 0;
    }

    /**
     * True when he asked to take a reminder back without saying which one: «الغي المنبه».
     *
     * <p>Blind set six, T38 (19 December): the app refused it whole. Refusing is the wrong answer to a request it can
     * carry out - it can list what is armed and ask which one - so the sentence becomes a question.
     */
    public static boolean asksWhich(String said) {
        String[] t = Reminders.words(said);
        if (t.length == 0) return false;
        boolean verb = false, thing = false;
        for (int i = 0; i < t.length; i++) {
            if (has(t[i], VERBS)) verb = true;
            if (has(t[i], THINGS)) thing = true;
        }
        return verb && thing && name(said).length() == 0;
    }

    /** The words he named, with the verb and the thing taken out: «شيل تذكير الكهربا» is «الكهربا». */
    public static String name(String said) {
        String[] t = Reminders.words(said);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            if (has(t[i], NOT_A_NAME)) continue;
            if (b.length() > 0) b.append(' ');
            b.append(t[i]);
        }
        return b.toString();
    }

    static boolean has(String w, String[] list) {
        for (int i = 0; i < list.length; i++) {
            if (w.equals(NameSlot.norm(Normalize.of(list[i])))) return true;
        }
        return false;
    }
}
