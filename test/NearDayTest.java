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
        // The offer opens for a day the app cannot read: «لاحد» is one letter from الأحد and the day parser does not
        // name it. The words it CAN read («الأححد»، «السببت»، «الأد») are read as the day and never asked about - the
        // guard is When.namesDay, and this test says so instead of the opposite (main, 21 December: the note and the
        // test were both claiming an offer that the phone does not make).
        String[][] rows = {
                {"حط منبه لاحد الجاي", "الأحد"},
        };
        for (int i = 0; i < rows.length; i++) {
            String got = ai.ingobia.voice.NearDay.guess(rows[i][0]);
            t(rows[i][1].equals(got), "«" + rows[i][0] + "» is one letter from " + rows[i][1] + ": " + got);
        }
        // a correct day is not a guess, and a sentence with no day in it is not this at all
        t(ai.ingobia.voice.NearDay.guess("حط منبه الأحد الجاي").length() == 0, "a correct day is not guessed at");
        // the days the app already reads are read, not offered: this is the guard that keeps the offer from taking
        // back six rows the app gets right
        String[] read = {"حط منبه الأححد الجاي", "حط منبه الأد الجاي", "حط منبه السببت الجاي", "حط منبه اللسبت الجاي",
                "حط منبه الاتنين الجاي"};
        for (int i = 0; i < read.length; i++) {
            t(ai.ingobia.voice.When.namesDay(read[i]),
                    "the app reads the day itself, so no offer: «" + read[i] + "»");
            t(ai.ingobia.voice.NearDay.guess(read[i]).length() == 0,
                    "and the offer stays shut for it: «" + read[i] + "»");
        }
        t(ai.ingobia.voice.NearDay.guess("فكرني أكلم المدير بكرة").length() == 0, "a sentence with no day in it is left alone");
        t(ai.ingobia.voice.NearDay.guess("شغل الواتساب").length() == 0, "a sentence that is not about a day is left alone");
        // two days equally close: no guess, the plain question
        t(ai.ingobia.voice.NearDay.guess("حط منبه الحأد الجاي").length() == 0,
                "a word two letters from the day is not guessed at");
        // the question says the whole request back with the day in it, and nothing runs before the yes
        String ask = ai.ingobia.voice.NearDay.ask("حط منبه لاحد الجاي", "الأحد");
        t(ask.contains("الأحد") && ask.contains("منبه"), "the question carries the request and the day: " + ask);
        ai.ingobia.voice.NearDay.clear();
        t(ai.ingobia.voice.NearDay.pending(System.currentTimeMillis()) == null, "nothing runs before he says yes");
        ai.ingobia.voice.NearDay.arm("حط منبه لاحد الجاي", "الأحد", System.currentTimeMillis());
        String waiting = ai.ingobia.voice.NearDay.pending(System.currentTimeMillis());
        t(waiting != null && waiting.contains("الأحد") && !waiting.contains("الأححد"),
                "the sentence waiting to run carries the corrected day: " + waiting);
        ai.ingobia.voice.NearDay.clear();
        ai.ingobia.voice.NearDay.arm("حط منبه لاحد الجاي", "الأحد", System.currentTimeMillis() - 200000L);
        t(ai.ingobia.voice.NearDay.pending(System.currentTimeMillis()) == null, "an offer that waited too long is dropped");
        // a word where the day goes that the app can neither read nor guess: it asks instead of dropping the day.
        // «حط منبه القمر الصبح» answered about the hour and set the alarm without a day (main, 21 December).
        t(ai.ingobia.voice.NearDay.unclearDay("حط منبه القمر الصبح").length() > 0,
                "an unreadable day is not dropped silently");
        t(ai.ingobia.voice.NearDay.unclearDay("حط منبه الساعة ٧ الصبح").length() == 0,
                "an hour before the part of the day is not a day");
        t(ai.ingobia.voice.NearDay.unclearDay("نبهني الصبح").length() == 0,
                "the verb that makes it an alarm is not a day either");
        t(ai.ingobia.voice.NearDay.unclearDay("حط منبه الأحد الجاي").length() == 0,
                "a day the app reads asks nothing");
        t(ai.ingobia.voice.NearDay.unclearDay("حط منبه لاحد الجاي").length() == 0,
                "a day it can guess is offered, not asked about plainly");

        // the gate's five sentences, on 389: a word the time parser reads is never an unknown day. Each of these
        // answered «تحب أحطه أنهي يوم؟» instead of setting the alarm (found by the release gate, 21 December).
        String[] readTime = {"حط منبه بكرة الصبح", "حط منبه النهاردة الصبح", "نبهني بكرة بليل",
                "حط منبه الأسبوع الجاي الصبح", "حط منبه بعد ساعة الصبح"};
        for (int i = 0; i < readTime.length; i++) {
            t(ai.ingobia.voice.NearDay.unclearDay(readTime[i]).length() == 0,
                    "a time the app reads is not an unknown day: «" + readTime[i] + "»");
        }

        System.out.println(bad == 0 ? "PASS NearDayTest" : "FAIL NearDayTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
