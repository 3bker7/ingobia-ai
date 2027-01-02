import ai.ingobia.voice.Clock;

/**
 * A timer he named keeps its name, and a subject does not carry the word that hung it on the sentence.
 *
 * <p>Found 2 January 2027, sweeping timers with a name: «حط مؤقت ١٠ دقايق اسمه شاي», «مؤقت ٥ دقايق للشاي» and «مؤقت ٣
 * دقايق اسمه البيض» were all saved with NOTHING in them, so the timer would ring saying only that it is done - the same
 * empty record the reminder had, on the other verb. «نبهني بعد ساعة على الدوا» kept the «على» and said it would remind
 * him of «علي الدوا».
 *
 * <p>A timer with no name is still a timer: «حط مؤقت ١٠ دقايق» is unchanged, with nothing invented for it.
 */
public final class TimerNameTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 14, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();

        String[][] named = {
            {"حط مؤقت ١٠ دقايق اسمه شاي", "شاي", "600000"},
            {"مؤقت ٥ دقايق للشاي", "شاي", "300000"},
            {"حط مؤقت ١٠ دقايق للشاي", "شاي", "600000"},
            {"مؤقت شاي ٥ دقايق", "شاي", "300000"},
            {"مؤقت ٣ دقايق اسمه البيض", "البيض", "180000"},
        };
        for (int i = 0; i < named.length; i++) {
            Clock.Timer t = Clock.timer(named[i][0], now);
            ok(String.valueOf(t.ms).equals(named[i][2]), "«" + named[i][0] + "» is " + named[i][2] + "ms: " + t.ms);
            ok(t.what != null && t.what.equals(named[i][1]), "and it keeps the name he gave it: [" + t.what + "]");
            ok(t.say.contains("بـ«" + named[i][1] + "»"), "and the line says the name: " + t.say);
            ok(!t.what.contains("مؤقت") && !t.what.contains("اسمه") && !t.what.contains("لل"),
                    "and the name carries none of the scaffolding: " + t.what);
        }

        // a timer with no name is unchanged: nothing invented
        Clock.Timer bare = Clock.timer("حط مؤقت ١٠ دقايق", now);
        ok(bare.ms == 600000 && (bare.what == null || bare.what.length() == 0),
                "«حط مؤقت ١٠ دقايق» keeps no name and invents none: [" + bare.what + "] " + bare.say);
        ok(!bare.say.contains("بـ«"), "and its line says only the length: " + bare.say);

        // the connector is not part of the subject, on the reminder path
        Clock.Timer on = Clock.reminder("نبهني بعد ساعة على الدوا", now);
        ok(on.what != null && on.what.equals("الدوا"), "«على الدوا» is «الدوا»: [" + on.what + "] " + on.say);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
