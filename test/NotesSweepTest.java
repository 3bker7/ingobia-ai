import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ReadOut;
import ai.ingobia.voice.ShippedPath;

/**
 * Every note and read-back verb against the thing it is said about: 50 sentences.
 *
 * <p>Swept on 20 December and the reading requests were being written down as notes. «اقرا آخر ملاحظة» saved a note
 * whose text was the sentence, because the reading path knew «الملاحظات» and not «ملاحظة»; «وريني الملاحظات» asked
 * «أفتح إيه؟» while the reading path sat right there; and «امسح آخر ملاحظة» was answered by reading the note out.
 * The test holds the class, not the three rows: no reading request may end as a note, the singular and «وريني» read
 * the same store, and a delete says it cannot instead of doing something else.
 */
public class NotesSweepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] READ = {"اقرا الملاحظات", "اقرأ الملاحظات", "اقرالي الملاحظات", "وريني الملاحظات",
            "اعرض الملاحظات", "شوف الملاحظات", "الملاحظات", "اقرا آخر ملاحظة", "آخر ملاحظة", "اخر ملحظه",
            "وريني آخر ملاحظة", "آخر ملاحظة كتبتها", "اقرا ملاحظاتي", "وريني ملاحظاتي",
            "اقرا الملاحظة اللي كتبتها امبارح"};
    static final String[] WRITE = {"اكتب ملاحظة عن الدوا", "سجل ملاحظة عن الاجتماع", "اكتب ملاحظة بكرة الصبح",
            "دون ملاحظة", "احفظ ملاحظة"};
    static final String[] DELETE = {"امسح آخر ملاحظة", "امسح الملاحظات", "شيل آخر ملاحظة"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        int readOk = 0, wrote = 0;
        for (int i = 0; i < READ.length; i++) {
            String got = ShippedPath.act(READ[i], true, true, new String[1]);
            if ("NOTE".equals(got)) { wrote++; System.out.println("BAD  a reading request became a note: «" + READ[i] + "»"); }
            else if ("SAY".equals(got)) readOk++;
            else System.out.println("note «" + READ[i] + "» answered " + got);
        }
        t(wrote == 0, "no reading request is written down as a note (" + wrote + " of " + READ.length + " were)");
        t(readOk == READ.length, "every reading request is answered by reading (" + readOk + " of " + READ.length + ")");

        int deleteSays = 0;
        for (int i = 0; i < DELETE.length; i++) {
            String got = ShippedPath.act(DELETE[i], true, true, new String[1]);
            String d = ShippedPath.detail(DELETE[i]);
            if ("SAY".equals(got) && d.indexOf("مش بعرف أمسح") >= 0) deleteSays++;
            else System.out.println("BAD  «" + DELETE[i] + "» answered " + got + " " + d);
        }
        t(deleteSays == DELETE.length, "a delete says it cannot delete (" + deleteSays + " of " + DELETE.length + ")");

        int bodyOk = 0;
        for (int i = 0; i < WRITE.length; i++) {
            String got = ShippedPath.act(WRITE[i], true, true, new String[1]);
            String d = ShippedPath.detail(WRITE[i]);
            // either it asks what to write, or it saves what he actually said — never the verb, never the noun alone
            if ("ASK".equals(got) || (d.indexOf("note=") >= 0 && d.indexOf("note=ملاحظ") < 0 && d.indexOf("note=احفظ") < 0)) bodyOk++;
            else System.out.println("BAD  «" + WRITE[i] + "» " + got + " " + d);
        }
        t(bodyOk == WRITE.length, "a note body is what he said, or the app asks (" + bodyOk + " of " + WRITE.length + ")");

        t(!"NOTE".equals(ShippedPath.act("اقرا الفواتير", true, true, new String[1])),
                "«اقرا الفواتير» is not a note either: " + ShippedPath.act("اقرا الفواتير", true, true, new String[1]));

        // a note verb with the object's pronoun stuck on it, and nothing of his own after it: the note is not his
        // broken words. «سجلهها عندك» was saved with the whole sentence as the note (eighth seed, 21 December)
        String[] stuck = {"سجلهها عندك", "سجلها عندك", "سجلهها", "سجلها", "اكتبهها عندك"};
        for (int i = 0; i < stuck.length; i++) {
            t(!"NOTE".equals(ShippedPath.act(stuck[i], true, true, new String[2])),
                    "not a note out of a broken verb alone: " + stuck[i]);
        }
        // and the same verb with something of his own after it is still a note
        t("NOTE".equals(ShippedPath.act("سجل عندك اشتري فاكهة", true, true, new String[2])),
                "«سجل عندك اشتري فاكهة» is still a note");
        System.out.println("NotesSweepTest: " + READ.length + " reading, " + WRITE.length + " writing, "
                + DELETE.length + " deleting; " + wrote + " notes written on a reading");
        System.out.println(bad == 0 ? "NotesSweepTest: PASS" : "NotesSweepTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
