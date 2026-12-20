import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Reminders;

/**
 * Every way he takes something back: a reminder, an alarm, a note, a message, an appointment, everything at once.
 * 32 sentences.
 *
 * <p>Swept on 20 December. Taking a reminder back by name worked, and the rest did not: «الغي الموعد» and «الغي كل
 * التذكيرات» were answered «يعني الساعة كام تقريبًا؟», and «الغي الرسالة» became «أبعت لمين، وأقول إيه؟» — a question
 * about sending, for a request to take something back. The test holds the whole list: nothing ends in silence, and no
 * cancel is answered with a question about a time or a message.
 */
public class CancelSweepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] SAID = {
        "الغي التذكير", "الغي التذكير بتاع الدوا", "شيل تذكير الكهربا", "امسح التذكير", "وقف التذكير",
        "الغي المنبه", "الغي منبه الساعة ٧", "شيل المنبه", "وقف المنبه",
        "امسح الملاحظة", "امسح آخر ملاحظة", "شيل الملاحظة", "امسح الملاحظات كلها",
        "ارجع اللي عملته", "الغي آخر حاجة", "امسح آخر حاجة", "رجّع آخر حاجة",
        "الغي الرسالة", "امسح الرسالة", "الغي البوست", "امسح الحالة",
        "الغي المؤقت", "وقف المؤقت", "الغي العدّاد", "وقف العدّاد",
        "الغي الموعد", "شيل الموعد من التقويم", "امسح الموعد",
        "الغي كل التذكيرات", "امسح كل المنبهات", "شيل كل الملاحظات"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        int n = 0, silent = 0, timeAsk = 0, sendAsk = 0, answered = 0;
        for (int i = 0; i < SAID.length; i++) {
            n++;
            String got = ShippedPath.act(SAID[i], true, true, new String[1]);
            String d = ShippedPath.detail(SAID[i]);
            if ("NOTHING".equals(got) || got.length() == 0) { silent++; System.out.println("BAD  silence: «" + SAID[i] + "»"); continue; }
            answered++;
            if (d.indexOf("الساعة كام") >= 0) { timeAsk++; System.out.println("BAD  a time question for a cancel: «" + SAID[i] + "» " + d); }
            if (d.indexOf("أبعت لمين") >= 0) { sendAsk++; System.out.println("BAD  a send question for a cancel: «" + SAID[i] + "» " + d); }
        }
        t(silent == 0, "none of the " + n + " ends in silence (" + silent + " did)");
        t(answered == n, "every one of the " + n + " is answered (" + answered + " were)");
        t(timeAsk == 0, "no cancel is answered with a question about a time (" + timeAsk + " were)");
        t(sendAsk == 0, "no cancel is answered with a question about sending (" + sendAsk + " were)");

        t("CANCEL".equals(ShippedPath.act("الغي التذكير بتاع الدوا", true, true, new String[1])),
                "a reminder by name is still cancelled");
        t(ShippedPath.detail("الغي الموعد").indexOf("التقويم") >= 0, "an appointment says the calendar: " + ShippedPath.detail("الغي الموعد"));
        // a reminder he named with a word this guard also knows keeps its own path (found by the release gate)
        t("CANCEL".equals(ShippedPath.act("شيل تذكير الموعد", true, true, new String[1])),
                "«شيل تذكير الموعد» cancels the reminder named «الموعد»: " + ShippedPath.detail("شيل تذكير الموعد"));
        t(ShippedPath.detail("الغي كل التذكيرات").indexOf("أنهي واحد") >= 0, "all of them asks which one: " + ShippedPath.detail("الغي كل التذكيرات"));

        // «من التذكيرات» is the reminder list, not a time and not the phone's own clean-up: «شيل الموعد من التذكيرات»
        // asked «يعني الساعة كام تقريبًا؟» and «شيل المكالمة من التذكيرات» answered as if he wanted a message deleted
        // (found 20 December, sweeping every cancel verb against every reminder name)
        String[] byList = {"شيل الموعد من التذكيرات", "شيل المكالمة من التذكيرات", "الغي الدوا من التذكيرات",
                "امسح القسط من التذكيرات", "بطّل تذكير الاجتماع"};
        int listOk = 0;
        for (int i = 0; i < byList.length; i++) {
            String got = ShippedPath.act(byList[i], true, true, new String[1]);
            if ("CANCEL".equals(got)) listOk++;
            else System.out.println("BAD  «" + byList[i] + "» -> " + got + " " + ShippedPath.detail(byList[i]));
        }
        t(listOk == byList.length, "a reminder named after «من التذكيرات» cancels: " + listOk + " of " + byList.length);

        Reminders.clear();
        Reminders.add(1798000000000L, "قسط الكهربا", "M:1");
        Reminders.add(1798100000000L, "قسط الكهربا", "M:1");
        Reminders.add(1798200000000L, "قسط العربية", "");
        String ambiguousRequest = "شيل تذكير قسط";
        String choice = ShippedPath.detail(ambiguousRequest);
        t("ASK".equals(ShippedPath.act(ambiguousRequest, true, true, new String[1]))
                && choice.contains("قسط الكهربا") && choice.contains("قسط العربية"),
                "a shared word asks which reminder instead of cancelling both: " + choice);
        t(Reminders.list().size() == 3, "an ambiguous request leaves all three moments alone");
        t("CANCEL".equals(ShippedPath.act("شيل تذكير قسط الكهربا", true, true, new String[1]))
                && Reminders.findAll("قسط الكهربا").size() == 2,
                "one full name still selects both of its moments, not the other reminder");
        Reminders.clear();

        System.out.println("CancelSweepTest: " + n + " sentences, " + answered + " answered, " + silent + " silent, "
                + timeAsk + " time questions, " + sendAsk + " send questions");
        System.out.println(bad == 0 ? "CancelSweepTest: PASS" : "CancelSweepTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
