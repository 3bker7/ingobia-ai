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
        // THE CLOCK HE IS STANDING IN (main, 2 January): four rules, the same on both paths, because the alarm and the
        // reminder answered one sentence two ways. At this clock it is three in the afternoon.
        // 1: a stated clock time that already went by today is tomorrow, and the line says «بكرة» in words.
        Clock.Alarm past = Clock.alarm("نبهني ١ العصر", now);
        Clock.Timer pastR = Clock.reminder("فكرني ١ العصر", now);
        t(past.at > now && at(past.at).toLocalDate().equals(at(now).toLocalDate().plusDays(1))
                        && at(past.at).getHour() == 13 && past.say.contains("بكرة"),
                "an hour that went by today is tomorrow and the line says so: " + past.say);
        t(pastR.firesAt == past.at && pastR.say.contains("بكرة"),
                "and the reminder says the same day: " + pastR.say);
        // 2: a stated clock time equal to the current minute is ambiguous, so it asks and sets nothing.
        Clock.Alarm same = Clock.alarm("نبهني ٣ العصر", now);
        Clock.Timer sameR = Clock.reminder("فكرني ٣ العصر", now);
        t(same.at == 0 && same.say.contains("دلوقتي ولا بكرة"),
                "the current minute asks instead of ringing now: " + same.say);
        t(sameR.ms == 0 && sameR.firesAt == 0 && sameR.say.contains("دلوقتي ولا بكرة"),
                "and the reminder asks the same question: " + sameR.say);
        // 3: «دلوقتي» and «حالا» mean now, and ring now.
        t(Clock.alarm("نبهني دلوقتي", now).at == now, "«نبهني دلوقتي» is now: " + Clock.alarm("نبهني دلوقتي", now).say);
        t(Clock.reminder("فكرني حالا", now).firesAt == now,
                "«فكرني حالا» is now too: " + Clock.reminder("فكرني حالا", now).say);
        // 4: no path resolves to a moment already past.
        t(Clock.alarm("نبهني ٤ العصر", now).at > now && Clock.reminder("فكرني ٤ العصر", now).firesAt > now,
                "and an hour still to come today stays today, in the future on both paths");
        // AN HOUR WITH NO HALF OF THE DAY IS THE NEXT TIME IT COMES ROUND (main, 2 January): the nearest five thirty,
        // morning or evening, with the day and the half said out loud. At three in the afternoon that is today at half
        // past five in the evening; the same sentence at eight at night is half past five tomorrow morning.
        Clock.Alarm half = Clock.alarm("نبهني ٥ ونص", now);
        t(half.at > now && at(half.at).getHour() == 17 && at(half.at).getMinute() == 30
                        && half.say.contains("النهاردة") && half.say.contains("م"),
                "«نبهني ٥ ونص» at three in the afternoon is today at half past five in the evening: " + half.say);
        long lateEvening = java.time.ZonedDateTime.of(2026, 12, 19, 20, 0, 0, 0, CAIRO).toInstant().toEpochMilli();
        Clock.Alarm halfNight = Clock.alarm("نبهني ٥ ونص", lateEvening);
        t(halfNight.at > lateEvening && at(halfNight.at).getHour() == 5 && at(halfNight.at).getMinute() == 30
                        && halfNight.say.contains("بكرة") && halfNight.say.contains("ص"),
                "and at eight at night it is half past five tomorrow morning: " + halfNight.say);
        Clock.Timer halfR = Clock.reminder("فكرني ٥ ونص", now);
        t(halfR.firesAt == half.at && halfR.say.contains("النهاردة"),
                "and the reminder sets the same moment and says the day: " + halfR.say);
        KnownApps.load("assets/apps.tsv");

        // midnight is midnight: «نص الليل» is the coming midnight, not half past nine in the evening
        for (String said : new String[]{"فكرني نص الليل", "نبهني نص الليل", "صحيني نص الليل", "فكرني نصف الليل",
                "نبهني منتصف الليل", "فكرني ١٢ بالليل"}) {
            When.Out w = When.resolve(Numbers.digits(said), now);
            boolean ok = w.at > 0 && at(w.at).getHour() == 0 && at(w.at).getMinute() == 0
                    && at(w.at).getDayOfMonth() == 20;
            t(ok, "«" + said + "» is the coming midnight: " + (w.at <= 0 ? "ASK " + w.why : at(w.at).toString()));
        }

        // 24 December (main): a part of the day with no hour is not a question he has to answer from nothing. The app
        // offers its own hour back and confirms - «أصحيك الساعة ٩ بالليل — أظبطه؟» - so the test pins the offer, not
        // the old «بالليل يعني الساعة كام؟». What must hold: his own word is in the line, the hour is the app's own,
        // and nothing is set until he answers.
        // «المغرب» and «العصر» are prayers as well as parts of the day, and a prayer's hour is asked, not offered
        // (main's decision, 31 December): their two checks are below, with the prayer questions.
        String[][] offers = {
            {"نبهني بالليل", "بالليل", "٩"},
            {"صحيني بكرة بالليل", "بالليل", "٩"},
            {"نبهني بكرة الصبح", "الصبح", "٨"},
        };
        for (String[] row : offers) {
            String got = ShippedPath.act(row[0], true, true, new String[1]);
            String say = ai.ingobia.voice.Clock.alarm(row[0], now).say;
            boolean names = say.indexOf(row[1]) >= 0 && say.indexOf(row[2]) >= 0 && say.indexOf("أصحيك") >= 0;
            // the app offers the time and waits for his «أظبطه؟» - the mirror reports the resolved alarm, and the
            // sentence he hears is the offer, in his own word and the app's own hour
            t(("ALARM".equals(got) || "ASK".equals(got)) && names,
                    "«" + row[0] + "» is offered back in his own words and hour: " + got + " «" + say + "»");
        }
        // A PRAYER'S HOUR IS ASKED IN THE ALARM TOO (main, 31 December): «صحيني المغرب» and «نبهني العصر» were
        // offered at six and three; they ask now, and the check fails if the alarm goes back to guessing.
        String[][] prayerAsks = {
            {"صحيني المغرب", "المغرب عندك كام؟"},
            {"نبهني العصر", "العصر عندك كام؟"},
            {"اضبط منبه صلاة المغرب", "المغرب عندك كام؟"},
            {"حط منبه صلاة العشاء", "العشاء عندك كام؟"},
        };
        for (String[] row : prayerAsks) {
            ai.ingobia.voice.Clock.Alarm al = ai.ingobia.voice.Clock.alarm(row[0], now);
            t(al.at == 0 && row[1].equals(al.say),
                    "the alarm asks the prayer's hour: «" + row[0] + "» → " + al.say + " (at " + al.at + ")");
        }

        // and the offer carries a time, so his «أيوه» has something to set
        t(ai.ingobia.voice.Clock.alarm("نبهني بكرة الصبح", now).at > 0, "the offer carries the time it offers");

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

        System.out.println(bad == 0 ? "AlarmPartTest: PASS" : "AlarmPartTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
