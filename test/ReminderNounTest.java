import ai.ingobia.voice.Signal;

/**
 * «تنبيه» is a reminder, and «حط» alone is not enough to make an appointment.
 *
 * <p>BUILD DECISION, 23 December: the two sets nobody here wrote each had exactly one wrong class left, and it was
 * this one - «حط تنبيه ٣ ساعات» and «حط تنبيه الغدا الساعة ٢» went to CALENDAR as an appointment because «حط» is an
 * appointment verb and the noun saying what kind of thing it is was not in the reminder's word list. The fix is in
 * the classification, not on the three rows: a sentence that names a reminder is a reminder whatever verb opens it.
 *
 * <p>The plural is not in the list on purpose: «الغي التنبيهات» is a switch the app cannot throw and it is answered
 * before classification, so this test holds both ends of that line.
 */
public class ReminderNounTest {
    static int pass = 0, fail = 0;

    static void ok(boolean c, String what) {
        if (c) { pass++; System.out.println("ok   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) {
        ok("REMIND".equals(Signal.intent("حط تنبيه ٣ ساعات")), "«حط تنبيه ٣ ساعات» is a reminder: " + Signal.intent("حط تنبيه ٣ ساعات"));
        ok("REMIND".equals(Signal.intent("حط تنبيه الغدا الساعة ٢")), "and «حط تنبيه الغدا الساعة ٢»: " + Signal.intent("حط تنبيه الغدا الساعة ٢"));
        ok("REMIND".equals(Signal.intent("اضبط تنبيه نص الليل")), "and «اضبط تنبيه نص الليل»: " + Signal.intent("اضبط تنبيه نص الليل"));
        ok("REMIND".equals(Signal.intent("حطلي تنبيهي بكرة الصبح")), "and the possessive «تنبيهي»: " + Signal.intent("حطلي تنبيهي بكرة الصبح"));
        ok("CALENDAR".equals(Signal.intent("حطلي موعد ٦ المغرب")), "«حطلي موعد ٦ المغرب» is still an appointment: " + Signal.intent("حطلي موعد ٦ المغرب"));
        ok(!"REMIND".equals(Signal.intent("الغي التنبيهات")), "«الغي التنبيهات» is not a reminder: " + Signal.intent("الغي التنبيهات"));
        System.out.println("ReminderNounTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
