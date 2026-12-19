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

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
