import ai.ingobia.voice.Clock;

/**
 * A reminder keeps the thing he asked to be reminded of, wherever in the sentence he put it.
 *
 * <p>Found 2 January 2027, sweeping content words: the subject was read from what came AFTER the last time word, so
 * «فكرني أشتري عيش بعد ساعة», «فكرني أدفع الفاتورة بكرة الصبح» and «ذكرني أكلم ماما الساعة ٩ بالليل» were saved with
 * NOTHING to remind him of - they would have rung saying only the time. «فكرني بعد ساعتين أروح للدكتور» worked because
 * its subject came last. A reminder with no subject is not a reminder (main, 31 December: an empty record is a
 * question, not a save).
 *
 * <p>Two things are held here: every reminder that HAS a subject keeps it, and the app does not invent a subject for a
 * sentence that carries none («فكرني بعد ساعة» is a reminder with nothing to say, and that is what he said).
 */
public final class ReminderSubjectTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 14, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();

        // the subject came first, the time last
        String[][] before = {
            {"فكرني أشتري عيش بعد ساعة", "اشتري"},
            {"ذكرني أكلم ماما الساعة ٩ بالليل", "اكلم"},
            {"فكرني أدفع الفاتورة بكرة الصبح", "ادفع"},
            {"فكرني الدوا الساعة ٨ الصبح", "الدوا"},
        };
        for (int i = 0; i < before.length; i++) {
            Clock.Timer t = Clock.reminder(before[i][0], now);
            ok(t.ms > 0, "«" + before[i][0] + "» is set: " + t.say);
            ok(t.what != null && t.what.length() > 0, "and it keeps something to remind him of: " + t.say);
            ok(t.what != null && t.what.contains(before[i][1]), "and that something is what he said: " + t.what);
            ok(t.say.contains("بـ«"), "and the line says it back to him: " + t.say);
            ok(!t.what.contains("فكرني") && !t.what.contains("ذكرني"), "without the verb in it: " + t.what);
        }

        // the shape that already worked keeps working
        Clock.Timer after = Clock.reminder("فكرني بعد ساعتين أروح للدكتور", now);
        ok(after.what != null && after.what.contains("دكتور"), "«فكرني بعد ساعتين أروح للدكتور» keeps its subject: " + after.what);

        // and nothing is invented for a sentence that names no subject
        Clock.Timer bare = Clock.reminder("فكرني بعد ساعة", now);
        ok(bare.ms > 0 && (bare.what == null || bare.what.length() == 0),
                "«فكرني بعد ساعة» is set with no invented subject: [" + bare.what + "] " + bare.say);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
