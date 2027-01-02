import ai.ingobia.voice.Clock;

/**
 * A repeat with no hour is one answer in both families.
 *
 * <p>Found 2 January 2027, sweeping repeats: «نبهني كل يوم» was answered «كل يوم الساعة ٨ الصبح؟» - the app's own hour,
 * offered, nothing set - and «فكرني كل يوم» was answered «أفكرك إمتى؟», which asks him to compose a time the other path
 * is already offering. One sentence, two answers.
 *
 * <p>What this does NOT do: it does not set the hour on the reminder path. The first attempt at this fix did, and the
 * reminder began setting eight in the morning for «كل يوم» without asking - a guess, and worse than the open question.
 * The offer sets nothing until he answers.
 *
 * <p>And a weekday repeat («كل جمعة») is not this case: it names its day, so both paths set the same moment through the
 * day default and each says so in its own voice, which the guard at the bottom holds.
 */
public final class RepeatNoHourTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 14, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();

        String[] said = {"نبهني كل يوم", "فكرني كل يوم", "نبهني كل شهر", "فكرني كل شهر",
            "نبهني كل اسبوع", "فكرني كل اسبوع"};
        for (int i = 0; i < said.length; i++) {
            Clock.Alarm al = Clock.alarm(said[i], now);
            Clock.Timer t = Clock.reminder(said[i], now);
            ok(al.at == 0, "«" + said[i] + "» sets nothing on the alarm path, it asks: " + al.say);
            ok(t.ms == 0, "«" + said[i] + "» sets nothing on the reminder path either: " + t.say);
            ok(al.say.equals(t.say), "and the two paths ask the same question word for word: " + al.say + " / " + t.say);
            ok(al.say.contains("٨ الصبح"), "the question offers the app's own hour: " + al.say);
        }

        // the guard: a weekday repeat names its day, so both paths set the same moment and neither asks
        Clock.Alarm friA = Clock.alarm("نبهني كل جمعة", now);
        Clock.Timer friR = Clock.reminder("فكرني كل جمعة", now);
        ok(friA.at > now && friR.ms > 0, "«كل جمعة» is set on both paths: " + friA.say + " / " + friR.say);
        ok(friA.at == friR.firesAt, "and both set the same moment: " + friA.at + " vs " + friR.firesAt);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
