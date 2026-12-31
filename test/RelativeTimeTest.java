import ai.ingobia.voice.Assist;
import ai.ingobia.voice.When;

/**
 * A relative time is a time: «بعد تلات ساعات» lands three hours from now, and the app says the exact clock time back.
 *
 * <p>Ahmed, 16 December: «الوقت موجود في الجملة، والسؤال هنا مش أمان، ده تعطيل». The one condition he added is that the
 * resolved moment is read back, so a wrong guess is one word away from being fixed.
 */
public class RelativeTimeTest {


    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        ai.ingobia.voice.ShippedPath.load();
        long now = 1797414000000L;      // a fixed moment, so the test does not depend on the clock
        When.Out three = When.resolve("حطلي موعد بعد تلات ساعات", now);
        t(three.ok(), "«بعد تلات ساعات» resolves instead of asking: " + three.why);
        t(three.at == now + 3L * 60 * 60 * 1000, "and it lands exactly three hours out");
        t(three.said.length() > 0 && three.said.indexOf("الساعة") > 0, "and the moment is read back in words: «" + three.said + "»");

        When.Out half = When.resolve("حطلي موعد بعد نص ساعة", now);
        t(half.ok() && half.at == now + 30L * 60 * 1000, "«بعد نص ساعة» is half an hour out");

        When.Out two = When.resolve("ذكرني بعد ساعتين", now);
        t(two.ok() && two.at == now + 2L * 60 * 60 * 1000, "«بعد ساعتين» is two hours out");

        // what has no time in it still asks: the rule did not become a guess
        When.Out none = When.resolve("حطلي موعد", now);
        t(!none.ok(), "with no time at all it still asks");
        // 31 December: the hour is offered back with the app's own default instead of an empty question, so what
        // must hold is that the line names the hour it would use.
        t(none.why.contains("الساعة") && none.why.contains("الصبح"),
                "and names the hour it would use: «" + none.why + "»");

        // an absolute time is untouched by the new rule
        When.Out abs = When.resolve("حطلي موعد بكرة ٥ العصر", now);
        t(abs.ok() && abs.at > now, "an absolute time still resolves the way it did");

        // and the sentence he hears carries the moment, not just the words he said
        Assist.Reply r = Assist.decide("CALENDAR", "حطلي موعد بعد تلات ساعات", now);
        t(r.confirm.length() > 0 && r.confirm.indexOf("الساعة") > 0, "the confirmation says the clock time: «" + r.confirm + "»");
        t(r.needsConfirm(), "and it is a confirmation, not a silent write");
        // the recogniser doubles a letter and the corrector picks the plural: the unit is still minutes
        t(ai.ingobia.voice.Clock.duration("١٠٠ دقييقة") == 100L * 60 * 1000, "«١٠٠ دقييقة» is a hundred minutes");
        t(ai.ingobia.voice.Clock.duration("١٠٠ دقاييق") == 100L * 60 * 1000, "and so is the plural the corrector picks");
        String[] out = new String[1];
        t("TIMER".equals(ai.ingobia.voice.ShippedPath.act("عايز مؤقت ١٠٠ دقييقة", true, true, out)),
                "«عايز مؤقت ١٠٠ دقييقة» is a timer");
        // a day he named with no hour is asked about, with the hour the app would use in the question: guessing an
        // hour is what must not happen (Ahmed, 16 December; this used to resolve to the morning on its own)
        When.Out sunday = When.resolve("ذكرني الأحد الجاي آخد الدوا", now);
        t(!sunday.ok(), "a named day with no hour is asked about, not given one: " + sunday.why);
        t(sunday.why.indexOf("٨ الصبح") > 0, "and the question carries the hour it would use: «" + sunday.why + "»");
        // and when he says the hour, it resolves
        When.Out told = When.resolve("ذكرني الأحد الجاي الساعة ٨ الصبح آخد الدوا", now);
        t(told.ok(), "and with an hour said it resolves: " + told.said);
        // a bare «بكرة» with no part of day still asks: the old rule stands, and its own tests hold it
        When.Out tomorrow = When.resolve("فكرني بكرة آخد الدوا", now);
        t(!tomorrow.ok(), "a bare «بكرة» still asks instead of guessing an hour");
        When.Out morning = When.resolve("فكرني بكرة الصبح آخد الدوا", now);
        t(morning.ok() && morning.said.indexOf("٨:٠٠ ص") > 0, "and «بكرة الصبح» resolves: «" + morning.said + "»");
        // Muse's fifth set, S48 (19 December): «منبه الحد ٩» was set for today, a Saturday, because «الحد» was not read
        // as a day at all. The short form is the same day as the long one.
        java.util.Calendar sat = java.util.Calendar.getInstance();
        sat.set(2026, java.util.Calendar.DECEMBER, 19, 15, 0, 0);
        sat.set(java.util.Calendar.MILLISECOND, 0);
        long satNow = sat.getTimeInMillis();
        When.Out shortDay = When.resolve("منبه الحد ٩ الصبح", satNow);
        java.util.Calendar got = java.util.Calendar.getInstance();
        got.setTimeInMillis(shortDay.at);
        t(got.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY, "«الحد» is Sunday, not today");
        When.Out longForm = When.resolve("منبه الأحد ٩ الصبح", satNow);
        t(longForm.at == shortDay.at, "and «الحد» is the same day as «الأحد»");
        When.Out monday = When.resolve("منبه الاتنين ٧ الصبح", satNow);
        java.util.Calendar gotM = java.util.Calendar.getInstance();
        gotM.setTimeInMillis(monday.at);
        t(gotM.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.MONDAY, "«الاتنين» is Monday");
        // Muse's fifth set, S45 (19 December): the repeat he said comes back in the question, or the app has quietly
        // dropped the one thing that makes it a daily reminder
        When.Out daily = When.resolve("فكرني كل يوم بالدوا", satNow);
        t(!daily.ok() && daily.why.contains("كل يوم"), "the daily repeat is kept in the question: «" + daily.why + "»");
        When.Out plain = When.resolve("فكرني بالدوا", satNow);
        t(!plain.ok() && !plain.why.contains("كل يوم"), "and a one-off reminder asks without it: «" + plain.why + "»");
        System.out.println(bad == 0 ? "RELATIVE: PASS" : "RELATIVE: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
