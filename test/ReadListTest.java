import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ReadOut;
import ai.ingobia.voice.Reminders;
import ai.ingobia.voice.ShippedPath;

/**
 * Every read verb against every list he might ask to hear: 60 sentences.
 *
 * <p>Swept on 20 December and the lists were answered with a question or with a web search: «اقرا التذكيرات» asked
 * «يعني الساعة كام تقريبًا؟» while the app keeps its own reminders list, «اقرا المكالمات» and «اقرا الفواتير» said
 * «مفهمتش», and «شوف التذكيرات» searched the web for the word «التذكيرات». The test holds all sixty: a reading
 * request about a list is answered out loud, the reminders are read from the app's own store, and nothing he asks to
 * hear is searched for on the web.
 */
public class ReadListTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] VERBS = {"اقرا ", "اقرأ ", "وريني ", "اعرض ", "شوف ", "اقرالي "};
    static final String[] LISTS = {"التذكيرات", "المنبهات", "المكالمات", "الفواتير", "المواعيد", "المهام"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        Reminders.clear();
        int n = 0, answered = 0, searched = 0, notes = 0;
        for (int v = 0; v < VERBS.length; v++) {
            for (int i = 0; i < LISTS.length; i++) {
                String said = VERBS[v] + LISTS[i];
                n++;
                String got = ShippedPath.act(said, true, true, new String[1]);
                if ("SEARCH".equals(got)) { searched++; System.out.println("BAD  searched the web: «" + said + "»"); }
                else if ("NOTE".equals(got)) { notes++; System.out.println("BAD  written as a note: «" + said + "»"); }
                else if ("SAY".equals(got)) answered++;
                else System.out.println("note «" + said + "» answered " + got);
            }
        }
        t(searched == 0, "no list he asks to hear is searched for on the web (" + searched + " of " + n + " were)");
        t(notes == 0, "and none is written down as a note (" + notes + " were)");
        t(answered == n, "every one of the " + n + " is answered out loud (" + answered + " were)");

        // an empty store says so, and a full one reads the reminders back in his own words
        String empty = ShippedPath.detail("اقرا التذكيرات");
        t(empty.indexOf("مفيش تذكيرات") >= 0, "an empty store says there is nothing: " + empty);
        Reminders.add(java.time.ZonedDateTime.of(2026, 12, 20, 8, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli(), "الدوا", "");
        Reminders.add(java.time.ZonedDateTime.of(2026, 12, 20, 18, 30, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli(), "الكهربا", "");
        String full = ShippedPath.detail("اقرا التذكيرات");
        t(full.indexOf("الدوا") >= 0 && full.indexOf("الكهربا") >= 0, "the reminders are read back: " + full);
        t(full.indexOf("٢") >= 0, "and the count is in his digits: " + full);

        String calls = ShippedPath.detail("اقرا المكالمات");
        t(calls.indexOf("سجل المكالمات") >= 0, "the call log says where it lives: " + calls);
        String cal = ShippedPath.detail("وريني المواعيد");
        t(cal.indexOf("التقويم") >= 0, "the appointments say the calendar: " + cal);
        Reminders.clear();

        System.out.println("ReadListTest: " + n + " sentences, " + answered + " answered, " + searched
                + " searched, " + notes + " written as notes");
        System.out.println(bad == 0 ? "ReadListTest: PASS" : "ReadListTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
