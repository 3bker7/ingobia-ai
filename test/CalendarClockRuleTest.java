import ai.ingobia.voice.Assist;
import ai.ingobia.voice.Clock;

/**
 * The appointment answers a clock time the way the alarm and the reminder answer it.
 *
 * <p>Found 2 January 2027, sweeping the calendar family: main's decision that night - a stated clock time is its next
 * coming round, with the day and the half said out loud - reached the alarm and the reminder, and the appointment kept
 * asking «الساعة ٥ الصبح ولا بالليل؟» for the same words. The build decision of 25 December says the three families are
 * one rule, and the question was asked from a helper that could not follow the rule when the rule itself changed.
 *
 * <p>What is held here is agreement, not a particular answer: whatever the alarm does with a sentence, the appointment
 * does the same - it asks when the alarm asks, and it sets the same moment when the alarm sets one.
 */
public final class CalendarClockRuleTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = java.time.ZonedDateTime.of(2027, 1, 2, 14, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();

        String[] said = {"حط ميعاد الساعة ١٠", "حطلي ميعاد الساعة ٥ ونص", "حطلي ميعاد بكرة الساعة ٥",
            "حطلي ميعاد الدكتور بكرة الساعة ٥ ونص", "ميعاد النهاردة ٥ ونص", "حطلي ميعاد بكرة ٧",
            "حطلي ميعاد ٣ العصر", "ميعاد مع محمود بكرة ٣ العصر"};
        for (int i = 0; i < said.length; i++) {
            // the alarm's sentence is the same request with its own verb, so the clock rule is the one being compared
            String asAlarm = said[i].replace("حطلي ميعاد", "نبهني").replace("حط ميعاد", "نبهني").replace("ميعاد", "نبهني");
            Clock.Alarm clock = Clock.alarm(asAlarm, now);
            Assist.Reply r = Assist.decide("CALENDAR", said[i], now);
            ok(r != null, "«" + said[i] + "» is answered by the calendar");
            if (r == null) continue;
            boolean alarmAsks = clock.at == 0;
            boolean calAsks = r.at == 0;
            ok(alarmAsks == calAsks, "«" + said[i] + "» asks exactly when the alarm asks: alarm=" + (alarmAsks ? "ask" : "set") + " calendar=" + (calAsks ? "ask" : "set"));
            if (!alarmAsks && !calAsks) {
                ok(clock.at == r.at, "and sets the same moment: " + clock.at + " vs " + r.at);
            }
            if (calAsks) ok(r.say.length() > 0, "and a question that says something: " + r.say);
        }

        // the sentence that was wrong on the old code, stated plainly: ten in the evening is the next ten, not a question
        Assist.Reply ten = Assist.decide("CALENDAR", "حط ميعاد الساعة ١٠", now);
        ok(ten != null && ten.at == now + 7L * 3600 * 1000 + 30 * 60 * 1000,
                "«حط ميعاد الساعة ١٠» at 14:30 is ten tonight: " + (ten == null ? "null" : ten.at));

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
