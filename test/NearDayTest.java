/**
 * A day said with a letter wrong, and the question that offers it.
 *
 * <p>Main's decision, 21 December: one letter from exactly one known day is a guess worth offering with a yes; two days
 * equally close is a coin toss and gets the plain question instead. A wrong day is a missed alarm, so nothing here acts
 * without the yes.
 */
public class NearDayTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        String[][] rows = {
                {"حط منبه الأححد الجاي", "الأحد"},
                {"حط منبه الأد الجاي", "الأحد"},
                {"حط منبه القأحد الجاي", "الأحد"},
                {"حط موعد الأمحد الجاي من فضلك", "الأحد"},
                {"أنا عايز تحط موعد الأححد الجاي من فضلك", "الأحد"},
        };
        for (int i = 0; i < rows.length; i++) {
            String got = ai.ingobia.voice.NearDay.guess(rows[i][0]);
            t(rows[i][1].equals(got), "«" + rows[i][0] + "» is one letter from " + rows[i][1] + ": " + got);
        }
        // a correct day is not a guess, and a sentence with no day in it is not this at all
        t(ai.ingobia.voice.NearDay.guess("حط منبه الأحد الجاي").length() == 0, "a correct day is not guessed at");
        t(ai.ingobia.voice.NearDay.guess("فكرني أكلم المدير بكرة").length() == 0, "a sentence with no day in it is left alone");
        t(ai.ingobia.voice.NearDay.guess("شغل الواتساب").length() == 0, "a sentence that is not about a day is left alone");
        // two days equally close: no guess, the plain question
        t(ai.ingobia.voice.NearDay.guess("حط منبه الحأد الجاي").length() == 0,
                "a word two letters from the day is not guessed at");
        // the question says the whole request back with the day in it, and nothing runs before the yes
        String ask = ai.ingobia.voice.NearDay.ask("حط منبه الأححد الجاي", "الأحد");
        t(ask.contains("الأحد") && ask.contains("منبه"), "the question carries the request and the day: " + ask);
        ai.ingobia.voice.NearDay.clear();
        t(ai.ingobia.voice.NearDay.pending(System.currentTimeMillis()) == null, "nothing runs before he says yes");
        ai.ingobia.voice.NearDay.arm("حط منبه الأححد الجاي", "الأحد", System.currentTimeMillis());
        String waiting = ai.ingobia.voice.NearDay.pending(System.currentTimeMillis());
        t(waiting != null && waiting.contains("الأحد") && !waiting.contains("الأححد"),
                "the sentence waiting to run carries the corrected day: " + waiting);
        ai.ingobia.voice.NearDay.clear();
        ai.ingobia.voice.NearDay.arm("حط منبه الأححد الجاي", "الأحد", System.currentTimeMillis() - 200000L);
        t(ai.ingobia.voice.NearDay.pending(System.currentTimeMillis()) == null, "an offer that waited too long is dropped");
        System.out.println(bad == 0 ? "PASS NearDayTest" : "FAIL NearDayTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
