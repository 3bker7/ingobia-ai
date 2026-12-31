import ai.ingobia.voice.Reminders;
import ai.ingobia.voice.Schedule;
import ai.ingobia.voice.ShippedPath;

/**
 * «هو أنا عندي حاجة بكرة؟» is a question about his own list.
 *
 * <p>Owner's seventh set, U50 (19 December): the app wrote the sentence down as a note. It is the question a man asks when he has
 * forgotten what he set, and the answer is in the reminders the app already keeps.
 */
public final class ScheduleTest {

    static final long NOW = 1797685200000L;   // Saturday 19 December 2026, 15:00 Cairo
    static int pass = 0, fail = 0;

    static void ok(boolean c, String what) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(NOW);
        ok(Schedule.ask("هو أنا عندي حاجة بكرة").equals(Schedule.TOMORROW), "«عندي حاجة بكرة» asks about tomorrow");
        ok(Schedule.ask("عندي مواعيد النهاردة").equals(Schedule.TODAY), "«عندي مواعيد النهاردة» asks about today");
        ok(Schedule.ask("اكتب ملاحظة اشتري فول").length() == 0, "a note is not this question");

        // an empty list says so plainly
        java.util.List<Reminders.Item> none = new java.util.ArrayList<Reminders.Item>();
        ok(Schedule.answer(Schedule.TOMORROW, none, NOW).indexOf("مفيش") >= 0, "an empty tomorrow says there is nothing");

        String[] out = new String[1];
        ok("STATE".equals(ShippedPath.act("هو أنا عندي حاجة بكرة", true, true, out)), "the mirror answers instead of writing a note");
        ok(ShippedPath.detail("هو أنا عندي حاجة بكرة").indexOf("reminders") >= 0, "and the detail says where the answer comes from");

        for (String note : new String[]{"اكتب ملاحظة عندي ميعاد بكرة", "سجل عندي تذكير النهاردة"}) {
            ok(Schedule.ask(note).isEmpty() && "NOTE".equals(ShippedPath.act(note, true, true, new String[1]))
                    && ShippedPath.detail(note).contains("عندي"), "a note that mentions his schedule stays a note: " + note);
        }
        String remind = "فكرني عندي ميعاد بكرة";
        // main, 31 December: a day with no hour is set at the app's hour and the line says it, so this is a reminder
        // with a time, not a question about the existing list.
        ok(Schedule.ask(remind).isEmpty() && ShippedPath.detail(remind).startsWith("at="),
                "a request to be reminded is not a question about the existing list");
        ok("STATE".equals(ShippedPath.act("قوللي عندي حاجة بكرة", true, true, new String[1])),
                "a real list question still reads his own reminders");

        java.util.TimeZone previous = java.util.TimeZone.getDefault();
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Africa/Cairo"));
            java.time.ZoneId cairo = java.time.ZoneId.of("Africa/Cairo");
            int matched = 0;
            int[][] dates = {{2026, 12, 31}, {2028, 12, 31}, {2028, 2, 29}};
            for (int[] date : dates) {
                java.time.ZonedDateTime day = java.time.ZonedDateTime.of(date[0], date[1], date[2], 15, 0, 0, 0, cairo);
                long atNow = day.toInstant().toEpochMilli();
                Reminders.clear();
                Reminders.add(day.plusHours(1).toInstant().toEpochMilli(), "النهاردة بس", "");
                Reminders.add(day.plusDays(1).withHour(8).toInstant().toEpochMilli(), "ميعاد بكرة", "");
                Reminders.add(day.plusDays(2).withHour(8).toInstant().toEpochMilli(), "بعد بكرة", "");
                String answer = Schedule.answer(Schedule.TOMORROW, Reminders.list(), atNow);
                if (answer.contains("ميعاد بكرة") && !answer.contains("النهاردة بس") && !answer.contains("بعد بكرة")) matched++;
            }
            ok(matched == dates.length, "tomorrow includes only its own items at year and leap-month boundaries: " + matched + " of " + dates.length);
        } finally {
            java.util.TimeZone.setDefault(previous);
            Reminders.clear();
        }

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
