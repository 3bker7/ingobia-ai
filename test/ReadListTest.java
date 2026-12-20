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

        // the singular, the «where» and the «I want to hear» shapes are the same reading request: they asked what time
        // he meant, or searched the web for the word «التذكيرات» (found 20 December, sweeping every reading verb and
        // every where/when question against every list)
        String[] same = {"اقرا التذكير", "قوللي المنبه", "وريني التذكير", "عايز أسمع التذكيرات", "فين التذكيرات",
                "فين التذكير", "امتى التذكيرات"};
        int read = 0;
        for (int i = 0; i < same.length; i++) {
            String got = ShippedPath.act(same[i], true, true, new String[1]);
            String d = ShippedPath.detail(same[i]);
            if ("SAY".equals(got) && (d.indexOf("الدوا") >= 0 || d.indexOf("تذكيرات") >= 0)) read++;
            else System.out.println("BAD  «" + same[i] + "» -> " + got + " " + d);
        }
        t(read == same.length, "the singular and the where/when shapes read the list: " + read + " of " + same.length);
        // a note with «فين» in it is still a note: the reading lead stopped «اكتب ملاحظة فين المفاتيح» from being saved
        // (release gate, parent, 20 December)
        String[] notesWithWhere = {"اكتب ملاحظة فين المفاتيح", "سجل فين العربية واقفة", "احفظ ملاحظة فين المفاتيح",
                "اكتب فين المفاتيح", "دون فين العربية"};
        int saved = 0;
        for (int i = 0; i < notesWithWhere.length; i++) {
            String got = ShippedPath.act(notesWithWhere[i], true, true, new String[1]);
            if ("NOTE".equals(got)) saved++;
            else System.out.println("BAD  «" + notesWithWhere[i] + "» -> " + got + " " + ShippedPath.detail(notesWithWhere[i]));
        }
        t(saved == notesWithWhere.length, "a note with «فين» in it is saved, not read: " + saved + " of " + notesWithWhere.length);
        t(ShippedPath.detail("اكتب ملاحظة فين المفاتيح").indexOf("فين المفاتيح") >= 0,
                "and it keeps his words: " + ShippedPath.detail("اكتب ملاحظة فين المفاتيح"));
        String msgs = ShippedPath.detail("فين الرسايل");
        t(msgs.indexOf("الرسايل") >= 0, "«فين الرسايل» says where the messages are: " + msgs);
        Reminders.clear();

        String[] personal = {"فين المفاتيح", "فين العربية", "فين المحفظة", "فين الشاحن", "فين فلوسي",
                "فين المفاتيح بتاعتي", "امتى الاجتماع", "إمتى معادنا", "إمتى ميعاد الدكتور", "امتى الامتحان"};
        int answeredPersonally = 0;
        for (String q : personal) {
            String got = ShippedPath.act(q, true, true, new String[1]);
            if ("SAY".equals(got) && ShippedPath.detail(q).startsWith("say=مش عارف")) answeredPersonally++;
            else System.out.println("BAD  «" + q + "» -> " + got + " " + ShippedPath.detail(q));
        }
        t(answeredPersonally == personal.length, "personal questions get an honest answer: " + answeredPersonally + " of " + personal.length);
        t("SEARCH".equals(ShippedPath.act("فين اقرب صيدلية", true, true, new String[1])),
                "a public location lookup still searches");
        t("SAY".equals(ShippedPath.act("فين التذكيرات", true, true, new String[1])),
                "a question about his list still reads it");

        System.out.println("ReadListTest: " + n + " sentences, " + answered + " answered, " + searched
                + " searched, " + notes + " written as notes");
        System.out.println(bad == 0 ? "ReadListTest: PASS" : "ReadListTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
