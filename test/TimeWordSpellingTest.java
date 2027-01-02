import ai.ingobia.voice.Clock;

/**
 * A part of the day is part of the time, however he spells it.
 *
 * <p>Found 2 January 2027, sweeping the day parts: «فكرني الضهر بكرة» was saved with «الضهر» as the thing to remember -
 * the reminder would have said it was reminding him of the noon. The list of time words carried «الظهر» and not
 * «الضهر», which is how it is written in Egypt, and the same for «المسا» (the evening). A time word left in the subject
 * is the defect «نص الليل» had on 21 December, on the spellings the list never had.
 */
public final class TimeWordSpellingTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 14, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();

        String[] parts = {"فكرني الضهر بكرة", "فكرني الظهر بكرة", "فكرني المسا بكرة", "فكرني العشا بكرة",
            "نبهني الضهر بكرة"};
        for (int i = 0; i < parts.length; i++) {
            Clock.Timer t = Clock.reminder(parts[i], now);
            ok(t.ms > 0, "«" + parts[i] + "» is set: " + t.say);
            ok(t.what == null || t.what.length() == 0,
                    "and no part of the day is left as the subject: [" + t.what + "]");
            ok(!t.say.contains("بـ«الضهر") && !t.say.contains("بـ«المسا") && !t.say.contains("بـ«العشا")
                    && !t.say.contains("بـ«الظهر"),
                    "and the line does not say it is reminding him of the time: " + t.say);
        }

        // A WEEKDAY IS PART OF THE TIME TOO (2 January, the same defect on the other kind of day word): «فكرني الجمعة
        // الصبح» was saved with «الجمعه» as the thing to remember.
        String[] days = {"فكرني الجمعة الصبح", "فكرني السبت الصبح", "فكرني الخميس الصبح", "نبهني الجمعة الصبح"};
        for (int i = 0; i < days.length; i++) {
            Clock.Timer t = Clock.reminder(days[i], now);
            ok(t.ms > 0, "«" + days[i] + "» is set: " + t.say);
            ok(t.what == null || t.what.length() == 0,
                    "and the weekday he named is not the subject: [" + t.what + "]");
            ok(!t.say.contains("بـ«الجمعه") && !t.say.contains("بـ«السبت") && !t.say.contains("بـ«الخميس"),
                    "and the line does not say it is reminding him of the day: " + t.say);
        }

        // the guard: a real subject still comes through, on both sides of the time
        Clock.Timer before = Clock.reminder("فكرني أشتري عيش بعد ساعة", now);
        ok(before.what != null && before.what.contains("اشتري"), "a subject before the time still comes through: " + before.what);
        Clock.Timer after = Clock.reminder("فكرني بعد ساعتين أروح للدكتور", now);
        ok(after.what != null && after.what.contains("دكتور"), "a subject after the time still comes through: " + after.what);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
