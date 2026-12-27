package ai.ingobia.voice;

/**
 * How the last request ended, in one sentence he can read: did it ask, and did anything get done.
 *
 * <p>main, 27 December: «عدّاد محلي للجلسة: كل أمر بيتقال، وكل محاولة لحد ما الحاجة تتنفذ، ولو وقف من غير ما حاجة
 * تتنفذ» and «يظهر في سطر واحد جوه «ادخل جوا»». The point is to measure how often the app leaves him with nothing,
 * without asking him a single question about it.
 *
 * <p>Numbers only, and no sentence he said is stored: the words below are the app's own, and the count is three ints.
 */
public final class GiveUp {

    /** Nothing was done in that turn and the app had to ask: the shape that loses him. */
    public static final String STOPPED = "آخر مرة وقفت قبل ما تتنفذ";

    private GiveUp() { }

    /** «مرة واحدة»، «مرتين»، «٣ مرات»: the way a person counts out loud, up to ten. */
    public static String times(int n) {
        if (n <= 0) return "";
        if (n == 1) return "مرة واحدة";
        if (n == 2) return "مرتين";
        if (n <= 10) return ar(n) + " مرات";
        return ar(n) + " مرة";
    }

    private static String ar(int n) {
        String[] d = {"٠", "١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩"};
        StringBuilder b = new StringBuilder();
        String s = String.valueOf(n);
        for (int i = 0; i < s.length(); i++) b.append(d[s.charAt(i) - '0']);
        return b.toString();
    }

    /**
     * The line: what the last request cost him.
     *
     * @param asks     how many questions the app asked him before this turn ended
     * @param executed whether anything actually ran in that turn
     */
    public static String line(int asks, boolean executed) {
        return line(asks, executed, false);
    }

    /**
     * The line, with a turn that is still waiting for his answer told apart from one he walked away from.
     *
     * <p>main, 27 December: «الدور اللي سأل ولسه مستني رد اتحسب «وقف» — ده تعريفك… بس خلّي بالك إنه هيكبّر رقم الوقوف
     * لو أحمد سأل وماردّش بسرعة. لو تقدر تفرّق بين «مستني رد» و«ساب»… افصلهم». So a question still on the screen is
     * «مستني ردك» and only a turn that ended with nothing waiting is «وقفت». The two totals stay separate too: a
     * question he has not answered yet is not a request the app lost.
     */
    public static String line(int asks, boolean executed, boolean waiting) {
        if (executed) {
            if (asks <= 0) return "آخر مرة: من غير سؤال ونفّذت";
            return "آخر مرة: سألتك " + times(asks) + " ونفّذت";
        }
        if (waiting) {
            if (asks <= 0) return WAITING;
            return "آخر مرة: سألتك " + times(asks) + " ومستني ردك";
        }
        if (asks <= 0) return STOPPED;
        return "آخر مرة: سألتك " + times(asks) + " ووقفت قبل ما تتنفذ";
    }

    /** A question is on the screen and he has not answered it yet: not a loss, and not a success either. */
    public static final String WAITING = "آخر مرة: مستني ردك";
}
