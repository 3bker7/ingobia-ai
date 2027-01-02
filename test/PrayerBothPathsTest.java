import ai.ingobia.voice.Clock;

/**
 * A prayer asks its own hour in both families, and a plain weekday is not a prayer.
 *
 * <p>Found 2 January 2027, sweeping prayer × day: «نبهني صلاة الجمعة» was answered by the alarm with «الصلاة عندك كام
 * الجمعه؟» and by the reminder with eight in the morning on Friday - one sentence, two answers, and the reminder's
 * answer guessed an hour that is never guessed (a prayer's hour moves through the year and differs by where he prays).
 * The reminder's day-default arm fired before its prayer arm, because «الجمعة» is a day word.
 *
 * <p>What is NOT this rule: «نبهني الجمعة» with no «صلاة» in it is a day, and both paths set it with the app's own hour
 * and say so - the guard at the bottom holds that, so the fix cannot swallow an ordinary weekday.
 */
public final class PrayerBothPathsTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 14, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();

        String[] prayers = {"نبهني صلاة الجمعة", "فكرني صلاة الجمعة", "نبهني صلاة العيد", "فكرني صلاة العيد",
            "نبهني صلاة الفجر", "فكرني صلاة الفجر", "نبهني صلاة العصر بكرة", "فكرني صلاة العصر بكرة"};
        for (int i = 0; i < prayers.length; i++) {
            Clock.Alarm al = Clock.alarm(prayers[i], now);
            Clock.Timer t = Clock.reminder(prayers[i], now);
            ok(al.at == 0, "«" + prayers[i] + "» asks instead of setting on the alarm path: " + al.say);
            ok(t.ms == 0, "and asks instead of setting on the reminder path: " + t.say);
            ok(al.say.equals(t.say), "and the two paths ask the same question: " + al.say + " / " + t.say);
            ok(al.say.contains("عندك كام"), "and the question is about his own hour: " + al.say);
        }

        // the guard: a plain weekday is not a prayer, and both paths set it
        Clock.Alarm friA = Clock.alarm("نبهني الجمعة", now);
        Clock.Timer friR = Clock.reminder("فكرني الجمعة", now);
        ok(friA.at > now && friR.ms > 0, "«الجمعة» with no «صلاة» is set on both paths: " + friA.say + " / " + friR.say);
        ok(friA.at == friR.firesAt, "and both set the same moment: " + friA.at + " vs " + friR.firesAt);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
