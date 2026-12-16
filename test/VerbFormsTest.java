import ai.ingobia.voice.ShippedPath;

/**
 * The forms he actually says, in the place the app actually runs: «ترن على هدير» is a call, and «عايز أصحى السبت الصبح»
 * is an alarm.
 *
 * <p>Measured, 16 December: «ترن على هدير» said nothing while «رن على هدير» called, and «عايز أصحى السبت الصبح» said
 * nothing while «صحيني السبت الصبح» set the alarm. The same decision was missing from five places, so it was added to
 * all of them.
 */
public class VerbFormsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String act(String s) {
        String[] out = new String[1];
        return ShippedPath.act(s, true, true, out);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        t("CALL".equals(act("ترن على هدير")), "«ترن على هدير» is a call");
        t("CALL".equals(act("رن على هدير")), "and «رن على هدير» still is");
        t("CALL".equals(act("كلم هدير")), "and «كلم هدير» still is");
        t("ALARM".equals(act("عايز أصحى السبت الصبح")), "«عايز أصحى السبت الصبح» is an alarm");
        // and the guard that makes it safe: a story about himself is not a request
        String story = act("أنا بصحى الصبح بدري");
        t(!"ALARM".equals(story), "«أنا بصحى الصبح بدري» does not set an alarm: " + story);
        String story2 = act("أنا بصحى الساعة ستة كل يوم");
        t(!"ALARM".equals(story2), "«أنا بصحى الساعة ستة كل يوم» does not set an alarm: " + story2);
        t("ALARM".equals(act("صحيني السبت الصبح")), "and «صحيني السبت الصبح» still is");
        t("ALARM".equals(act("صحيلي السبت الصبح")), "and «صحيلي السبت الصبح» still is");
        // a sentence that only mentions waking up is not an alarm
        String talk = act("أنا بصحى الصبح بدري");
        t(!"ALARM".equals(talk), "«أنا بصحى الصبح بدري» does not set an alarm: " + talk);
        // Muse's five families, 16 December: the family's own verb is read before anything else, because the verb he
        // opens with is the one that gets broken. «اضرب ١٢ في ١٢» is a calculation, and «حطلي موعد ٦ المغرب» is an
        // appointment, and neither was reaching its own family.
        t("CALC".equals(act("اضرب ١٢ في ١٢")), "«اضرب ١٢ في ١٢» is a calculation: " + act("اضرب ١٢ في ١٢"));
        t("CALC".equals(act("اقسم ٢٠ على ٤")), "and «اقسم ٢٠ على ٤»: " + act("اقسم ٢٠ على ٤"));
        t("CALC".equals(act("احسب 15 في المية من 400")), "and «احسب 15 في المية من 400»: " + act("احسب 15 في المية من 400"));
        t("CALENDAR".equals(act("حطلي موعد ٦ المغرب")), "«حطلي موعد ٦ المغرب» is an appointment: " + act("حطلي موعد ٦ المغرب"));
        t("CALENDAR".equals(act("حطلي موعد بعد يومين")), "and «حطلي موعد بعد يومين»: " + act("حطلي موعد بعد يومين"));
        // and the guard: a reminder that mentions the appointment is still a reminder
        String rem = act("فكرني بالميعاد يوم الأحد");
        t(!"CALENDAR".equals(rem), "«فكرني بالميعاد يوم الأحد» is not turned into an appointment: " + rem);
        // «نبهني» with a time to be woken at is an alarm, and with something to be reminded of it is a reminder
        t("ALARM".equals(act("نبهني الساعة 3 العصر")), "«نبهني الساعة 3 العصر» is an alarm: " + act("نبهني الساعة 3 العصر"));
        t("ALARM".equals(act("نبهني بعد 8 ساعات")), "and «نبهني بعد 8 ساعات»: " + act("نبهني بعد 8 ساعات"));
        String rem2 = act("نبهني بعد ساعة أدفع الكهربا");
        t("REMIND".equals(rem2), "«نبهني بعد ساعة أدفع الكهربا» stays a reminder: " + rem2);
        System.out.println(bad == 0 ? "VERBFORMS: PASS" : "VERBFORMS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
