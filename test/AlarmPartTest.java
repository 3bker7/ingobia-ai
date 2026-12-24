import ai.ingobia.voice.Clock;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Numbers;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.When;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Every reminder shape against every part of the day, at one fixed clock.
 *
 * <p>Two defects came out of this sweep (measured 20 December, 39 shapes at Saturday 19 December 2026, 15:00 Cairo):
 * «نص الليل» was read as half of the night's own hour and rang at 21:30 instead of midnight, and «نبهني بالليل» was
 * answered «الصبح يعني الساعة كام؟» - a question about a word he never said, twelve of the thirty-nine shapes.
 *
 * <p>So the test is the two rules and not the thirty-nine rows: midnight is midnight however he says it, and a
 * question about a part of the day names the part he said. The shapes that resolve must also resolve to the right
 * day, which is what makes a reminder a reminder.
 */
public class AlarmPartTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    static ZonedDateTime at(long ms) { return Instant.ofEpochMilli(ms).atZone(CAIRO); }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        long now = ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0, CAIRO).toInstant().toEpochMilli();
        ShippedPath.fixNow(now);
        KnownApps.load("assets/apps.tsv");

        // midnight is midnight: «نص الليل» is the coming midnight, not half past nine in the evening
        for (String said : new String[]{"فكرني نص الليل", "نبهني نص الليل", "صحيني نص الليل", "فكرني نصف الليل",
                "نبهني منتصف الليل", "فكرني ١٢ بالليل"}) {
            When.Out w = When.resolve(Numbers.digits(said), now);
            boolean ok = w.at > 0 && at(w.at).getHour() == 0 && at(w.at).getMinute() == 0
                    && at(w.at).getDayOfMonth() == 20;
            t(ok, "«" + said + "» is the coming midnight: " + (w.at <= 0 ? "ASK " + w.why : at(w.at).toString()));
        }

        // a question about a part of the day names the part he said, never «الصبح» every time
        String[][] asks = {
            {"نبهني بالليل", "بالليل"},
            {"صحيني المغرب", "المغرب"},
            {"نبهني العصر", "العصر"},
            {"صحيني بكرة بالليل", "بالليل"},
        };
        for (String[] row : asks) {
            String got = ShippedPath.act(row[0], true, true, new String[1]);
            // the words the phone would say: the alarm's own line, asked with the same clock
            String say = ai.ingobia.voice.Clock.alarm(row[0], now).say;
            boolean names = say.indexOf(row[1]) >= 0;
            t("ASK".equals(got) && names, "«" + row[0] + "» asks about his own word: " + got + " «" + say + "»");
        }

        // and the shapes that do resolve land on the day he meant
        Object[][] lands = {
            {"فكرني بكرة الصبح", 20, 8},
            {"فكرني بعد بكرة الصبح", 21, 8},
            {"فكرني بالليل", 19, 21},
            {"فكرني المغرب", 19, 18},
            {"فكرني السبت الجاي الصبح", 26, 8},
        };
        for (Object[] row : lands) {
            String said = (String) row[0];
            When.Out w = When.resolve(Numbers.digits(said), now);
            boolean ok = w.at > 0 && at(w.at).getDayOfMonth() == (Integer) row[1]
                    && at(w.at).getHour() == (Integer) row[2];
            t(ok, "«" + said + "» is day " + row[1] + " at " + row[2] + ": "
                    + (w.at <= 0 ? "ASK " + w.why : at(w.at).toString()));
        }

        // «بليل» is how he says the night, and it was read as the morning: «نبهني الساعة ٨ بليل» was set at 8:00 ص
        // while «بالليل» in the same sentence was 8:00 م (measured 21 December on the set written by somebody else)
        // the clock is the one the test already fixed above
        Clock.Alarm night = Clock.alarm("نبهني الساعة ٨ بليل", now);
        Clock.Alarm nightLong = Clock.alarm("نبهني الساعة ٨ بالليل", now);
        t(night.at > 0, "«الساعة ٨ بليل» sets an alarm");
        t(night.at == nightLong.at, "and it is the same hour as «الساعة ٨ بالليل»");
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(night.at);
        t(c.get(java.util.Calendar.HOUR_OF_DAY) == 20, "which is eight in the evening, not the morning");
        t(Clock.alarm("حط منبه الساعة ١٠ بليل", now).at > 0, "and ten at night is set too");
        // the length without «بعد» still asks: setting three in the morning for «٣ ساعات» was acting on a wrong meaning
        t(Clock.alarm("حط تنبيه ٣ ساعات", now).at == 0, "«حط تنبيه ٣ ساعات» asks rather than setting three o'clock");

        // main, 24 December: a part of the day with no hour is not a question he has to answer from nothing. The app
        // has its own hour for that part, and the weekday question already offers it - so the part is offered back
        // with that hour, and one «أيوه» sets it. The day he said stays in the question.
        String[][] offers = {
            {"نبهني بكرة الصبح", "بكره", "٨", "الصبح"},
            {"صحيني بالليل", "", "٩", "بالليل"},
            {"نبهني العصر", "", "٣", "العصر"},
        };
        for (String[] row : offers) {
            String say = ai.ingobia.voice.Clock.alarm(row[0], now).say;
            boolean ok = say.indexOf("أصحيك") >= 0 && say.indexOf(row[3]) >= 0
                    && (row[1].length() == 0 || say.indexOf(row[1]) >= 0)
                    && (row[2].length() == 0 || say.indexOf(row[2]) >= 0);
            t(ok, "«" + row[0] + "» is offered back with the app's own hour: «" + say + "»");
        }
        t(ai.ingobia.voice.Clock.alarm("نبهني بكرة الصبح", now).at == 0,
                "and it is still a question, not a silent guess");
        System.out.println(bad == 0 ? "AlarmPartTest: PASS" : "AlarmPartTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
