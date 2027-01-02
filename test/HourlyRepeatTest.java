import ai.ingobia.voice.Clock;

/**
 * «كل ساعة» is one answer in both families: the first ring is an hour from now, and the line says so.
 *
 * <p>Found 2 January 2027, sweeping repeats: main's 31 December rule for «كل ساعة» - first ring in an hour, said out
 * loud so a wrong start is one word away - was written in the reminder only. The reminder said «هفكرك كل ساعة، أول مرة
 * بعد ساعة من دلوقتي» and the alarm asked «كل ساعة الساعة ٨ الصبح؟» for the same words. One sentence, two answers, and
 * the alarm's answer is the one that makes him say the whole thing again.
 *
 * <p>Only the hourly case moves. «كل ساعتين» is two hours and «كل نص ساعة» is half an hour on both paths already, and
 * the guards at the bottom hold them.
 */
public final class HourlyRepeatTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        int[] clocks = {0, 9, 14, 23};
        for (int i = 0; i < clocks.length; i++) {
            long now = java.time.ZonedDateTime.of(2027, 1, 2, clocks[i], 30, 0, 0,
                    java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
            String[] said = {"نبهني كل ساعة", "فكرني كل ساعة", "نبهني كل ساعه"};
            for (int j = 0; j < said.length; j++) {
                Clock.Alarm al = Clock.alarm(said[j], now);
                Clock.Timer t = Clock.reminder(said[j], now);
                ok(al.at == now + 3600000L, "«" + said[j] + "» at " + clocks[i] + ":30 rings an hour from now: "
                        + (al.at == 0 ? al.say : (al.at - now) + "ms"));
                ok(al.say.contains("أول مرة بعد ساعة"), "and the alarm says the first ring is in an hour: " + al.say);
                ok(t.ms == 3600000L, "«" + said[j] + "» is an hour from now on the reminder path too: "
                        + (t.ms == 0 ? t.say : t.ms + "ms"));
                ok(al.at == t.firesAt, "the two paths agree on the same moment: " + al.say + " / " + t.say);
            }
        }

        long now = java.time.ZonedDateTime.of(2027, 1, 2, 9, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        // the guards: the other repeats keep their own length, on both paths
        ok(Clock.alarm("نبهني كل ساعتين", now).at == now + 2 * 3600000L, "«كل ساعتين» is still two hours");
        ok(Clock.reminder("فكرني كل ساعتين", now).ms == 2 * 3600000L, "«كل ساعتين» is two hours on the reminder too");
        ok(Clock.reminder("فكرني كل نص ساعة", now).ms == 30L * 60 * 1000, "«كل نص ساعة» is still half an hour");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
