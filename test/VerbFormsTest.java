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
        // the verb form is what this file is about; the hour is a separate decision, and since 16 December a day
        // with no hour asks for it, so a question is the right answer here too
        String sun = act("عايز أصحى السبت الصبح");
        t("ALARM".equals(sun) || "ASK".equals(sun), "«عايز أصحى السبت الصبح» is an alarm, or asks for its hour: " + sun);
        // and the guard that makes it safe: a story about himself is not a request
        String story = act("أنا بصحى الصبح بدري");
        t(!"ALARM".equals(story), "«أنا بصحى الصبح بدري» does not set an alarm: " + story);
        String story2 = act("أنا بصحى الساعة ستة كل يوم");
        t(!"ALARM".equals(story2), "«أنا بصحى الساعة ستة كل يوم» does not set an alarm: " + story2);
        String sat = act("صحيني السبت الصبح");
        t("ALARM".equals(sat) || "ASK".equals(sat), "and «صحيني السبت الصبح» still is: " + sat);
        String sat2 = act("صحيلي السبت الصبح");
        t("ALARM".equals(sat2) || "ASK".equals(sat2), "and «صحيلي السبت الصبح» still is: " + sat2);
        // and with the hour said, it sets the alarm
        t("ALARM".equals(act("صحيني السبت الصبح ٧")), "and with an hour it sets it: " + act("صحيني السبت الصبح ٧"));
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
        // an appointment at a time he named is an appointment; a day to come with no hour asks the hour first
        // (main's decision, 23 December): the answer is the question «أحطه بعد يومين الساعة ٨ الصبح؟», not an entry at
        // a time nobody said. The appointment family is unchanged when the hour is there - the line above holds.
        t("ASK".equals(act("حطلي موعد بعد يومين")), "and «حطلي موعد بعد يومين» asks the hour: " + act("حطلي موعد بعد يومين"));
        t("CALENDAR".equals(act("حطلي موعد ٦ المغرب")), "and an appointment with its hour is still an appointment");
        // and the guard: a reminder that mentions the appointment is still a reminder
        String rem = act("فكرني بالميعاد يوم الأحد");
        t(!"CALENDAR".equals(rem), "«فكرني بالميعاد يوم الأحد» is not turned into an appointment: " + rem);
        // «نبهني» with a time to be woken at is an alarm, and with something to be reminded of it is a reminder
        t("ALARM".equals(act("نبهني الساعة 3 العصر")), "«نبهني الساعة 3 العصر» is an alarm: " + act("نبهني الساعة 3 العصر"));
        t("ALARM".equals(act("نبهني بعد 8 ساعات")), "and «نبهني بعد 8 ساعات»: " + act("نبهني بعد 8 ساعات"));
        String rem2 = act("نبهني بعد ساعة أدفع الكهربا");
        t("REMIND".equals(rem2), "«نبهني بعد ساعة أدفع الكهربا» stays a reminder: " + rem2);
        // a sum with no verb in it is still a sum, and a bill is never one (Muse's calculator family, 16 December)
        t("CALC".equals(act("52 زايد 38")), "«52 زايد 38» is a calculation: " + act("52 زايد 38"));
        t("CALC".equals(act("3 في 7")), "and «3 في 7»: " + act("3 في 7"));
        String bill = act("فاتورة الكهربا 300 في شهر 12");
        t(!"CALC".equals(bill), "«فاتورة الكهربا 300 في شهر 12» is not a multiplication: " + bill);
        t("CALC".equals(act("اضرب 12 في 12")), "«اضرب 12 في 12» is a calculation: " + act("اضرب 12 في 12"));
        t("١٤٤".equals(ai.ingobia.voice.Calc.answer("اضرب 12 في 12")) || "144".equals(ai.ingobia.voice.Calc.answer("اضرب 12 في 12")),
                "and the answer is 144: " + ai.ingobia.voice.Calc.answer("اضرب 12 في 12"));
        t("٦٠".equals(ai.ingobia.voice.Calc.answer("عايز اعرف 15 في المية من 400"))
                        || "60".equals(ai.ingobia.voice.Calc.answer("عايز اعرف 15 في المية من 400")),
                "«15 في المية من 400» is 60: " + ai.ingobia.voice.Calc.answer("عايز اعرف 15 في المية من 400"));
        t("١٢٥".equals(ai.ingobia.voice.Calc.answer("500 قسمة 4")) || "125".equals(ai.ingobia.voice.Calc.answer("500 قسمة 4")),
                "and «500 قسمة 4» is 125: " + ai.ingobia.voice.Calc.answer("500 قسمة 4"));
        // «على» is written «علي» after the normaliser, and it was missing from the operator words (16 December)
        t("CALC".equals(act("1 على 8")), "«1 على 8» is a calculation: " + act("1 على 8"));
        t("CALC".equals(act("كم 180 على 3")), "and «كم 180 على 3»: " + act("كم 180 على 3"));
        t("٦٠".equals(ai.ingobia.voice.Calc.answer("كم 180 على 3")) || "60".equals(ai.ingobia.voice.Calc.answer("كم 180 على 3")),
                "and its answer is 60: " + ai.ingobia.voice.Calc.answer("كم 180 على 3"));
        // the timer is the assistant's, and a bare «مؤقت» asks for its length (Muse's timer family, 16 December)
        // the right answer to a bare «مؤقت» is the question «قوللي المدة», not opening an app called «مؤقت»
        t("ASK".equals(act("مؤقت")), "a bare «مؤقت» asks for its length instead of opening an app: " + act("مؤقت"));
        // a sum the calculator cannot do is a question, not an answer
        t(!"CALC".equals(act("احسب 25 في")), "«احسب 25 في» does not count as answered: " + act("احسب 25 في"));
        t(!"CALC".equals(act("كام 100 على صفر")), "and neither does «كام 100 على صفر»: " + act("كام 100 على صفر"));
        // «شغل المؤقت ساعتين» sets a timer, it does not open an app called «مؤقت» (Muse's timer family, 16 December)
        t("TIMER".equals(act("شغل المؤقت ساعتين")), "«شغل المؤقت ساعتين» is a timer: " + act("شغل المؤقت ساعتين"));
        // without a length «شغل المؤقت» is a request to open the clock app, and that is a different sentence
        t("OPEN".equals(act("شغل المؤقت")) || "ASK".equals(act("شغل المؤقت")),
                "«شغل المؤقت» with no length is not a timer: " + act("شغل المؤقت"));
        System.out.println(bad == 0 ? "VERBFORMS: PASS" : "VERBFORMS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
