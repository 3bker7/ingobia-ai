import ai.ingobia.voice.Signal;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The second opinion: it answers only for families whose word is unmistakable, and stays quiet otherwise.
 *
 * <p>A signal that guesses is worse than no signal, because the app would act on a wrong reading instead of
 * asking. So the failures here matter as much as the hits: a sentence with no request word it knows must come
 * back empty.
 */
public class SignalTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        // main, 22 December: the verb with the pronoun on it is the verb, and a complete sentence is executed
        // rather than asked about. The glue is a rule (a known verb plus a pronoun), not a list of sentences.
        String[] glued = {"حطلي موعد ١١ الظهر", "حطلي موعد السبت الصبح", "ابحثلي في يوتيوب عن كهربائي",
                "دورلي في جوجل على كهربائي", "سجلها عندك اشتري لبس", "صحيلي ١١ الظهر"};
        String[] want = {"CALENDAR", "CALENDAR", "SEARCH", "SEARCH", "NOTE", "ALARM"};
        for (int i = 0; i < glued.length; i++) {
            String got = ai.ingobia.voice.Signal.intent(glued[i]);
            ok("a glued verb is the verb: «" + glued[i] + "» -> " + got, want[i].equals(got));
        }
        // and the pronoun is kept, so an answer can carry it
        ok("the pronoun is kept: «حطلي» -> حط + لي",
                "حط".equals(ai.ingobia.voice.Glue.stem("حطلي")) && "لي".equals(ai.ingobia.voice.Glue.pronoun("حطلي")));
        ok("«سجلها» -> سجل + ها",
                "سجل".equals(ai.ingobia.voice.Glue.stem("سجلها")) && "ها".equals(ai.ingobia.voice.Glue.pronoun("سجلها")));
        ok("a word that is not a glued verb is left alone", ai.ingobia.voice.Glue.split("الواتساب").equals("الواتساب"));
        ok("and a bare verb is not glued", ai.ingobia.voice.Glue.stem("حط").length() == 0);
        // the line main drew: a complete sentence executes, an incomplete one still asks
        ok("an appointment with no time still asks", "".equals(ai.ingobia.voice.Signal.intent("حطلي موعد")));
        // the over-ask the phone measured: a softener in front is not part of the request, and a verb the entry was
        // not taught still opens the app he named (slice on 8.84, 22 December: «معلش عايز أضيف موعد السبت الصبح» and
        // «معلش ادخل الواتساب بسرعة» were the only two real over-asks in the 70 rows)
        ok("a softener in front is not part of the request: «معلش عايز أضيف موعد السبت الصبح» -> CALENDAR",
                "CALENDAR".equals(ai.ingobia.voice.Signal.intent("معلش عايز أضيف موعد السبت الصبح")));
        ok("and «معلش ادخل الواتساب بسرعة» -> OPEN",
                "OPEN".equals(ai.ingobia.voice.Signal.intent("معلش ادخل الواتساب بسرعة")));
        ok("a verb with an app he has opens it: «ادخل الواتساب»",
                "OPEN".equals(ai.ingobia.voice.Signal.intent("ادخل الواتساب")));
        ok("a verb with no app stays a question: «ادخل البيت»",
                "".equals(ai.ingobia.voice.Signal.intent("ادخل البيت")));
        ok("a search with nothing to search for still asks", "".equals(ai.ingobia.voice.Signal.intent("دور على حاجة")));

        System.out.println("FAIL " + label);
    }

    public static void main(String[] a) throws Exception {
        ok("a note verb is a note", "NOTE".equals(Signal.intent("اكتب عندك إني قابلت الدكتور")));
        ok("سجل is a note too", "NOTE".equals(Signal.intent("سجل إني دفعت الكهربا")));
        ok("a sum with numbers in it is a sum", "CALC".equals(Signal.intent("احسبلي عشرين في تلاتة")));
        ok("one number is not a sum", !"CALC".equals(Signal.intent("احجز ٢ تذاكر")));
        ok("a reminder verb is a reminder", "REMIND".equals(Signal.intent("افتكرني أشتري الخبز")));
        ok("تنساني is a reminder", "REMIND".equals(Signal.intent("ما تنساني أروح للدكتور")));
        ok("an alarm word is an alarm", "ALARM".equals(Signal.intent("نبهني الساعة سبعة")));
        ok("the torch words are the torch", "TORCH_ON".equals(Signal.intent("شغل الكشاف")));
        ok("and off is off", "TORCH_OFF".equals(Signal.intent("طفي الفلاش")));

        ai.ingobia.voice.ShippedPath.load();
        // ---- a program's name is a name of up to three words, after whatever verb he said ----
        // found 25 December sweeping the app axis: «تشغل يوتيوب» opened YouTube and «تشغل تيك توك» answered «مش لاقي
        // برنامج اسمه «تشغل تيك توك»» - the whole sentence was looked up as the program's name, so the length of the
        // name decided the answer for the same verb.
        ok("a two-word program name is found after a verb the parser does not read",
                "OPEN".equals(Signal.intent("تشغل تيك توك")));
        ok("and the route carries the name, not the sentence",
                "تيك توك".equals(ai.ingobia.voice.IntentRoute.from("OPEN", "تشغل تيك توك").target));
        ok("a three-word name too",
                "فودافون كاش".equals(ai.ingobia.voice.IntentRoute.from("OPEN", "تشغل فودافون كاش").target));
        ok("and a one-word name still works the way it did",
                "يوتيوب".equals(ai.ingobia.voice.IntentRoute.from("OPEN", "تشغل يوتيوب").target));
        ok("a sentence that names no program still asks",
                ai.ingobia.voice.IntentRoute.from("OPEN", "افتح برنامج") == null);
        String missing = "ما تنساني أروح للدكتور";
        ok("a reminder with no time asks when, instead of saving a note",
                "ASK".equals(ai.ingobia.voice.ShippedPath.act(missing, true, true, new String[1]))
                // main, 31 December: the default hour belongs to a reason the table knows or to a day he named. «أروح
                // للدكتور» is neither, so the question is the open one - not the eight-o'clock offer.
                && ai.ingobia.voice.ShippedPath.detail(missing).equals("ask=أفكرك إمتى؟"));
        ok("a time he said still yields a reminder", "REMIND".equals(ai.ingobia.voice.ShippedPath.act(
                "ماتنساني بكرة الساعة ٩ الصبح أفحص العربية", true, true, new String[1])));
        ok("the phrase in a note is not an opening verb", "NOTE".equals(ai.ingobia.voice.ShippedPath.act(
                "اكتب ملاحظة ما تنساني أروح للدكتور", true, true, new String[1])));

        // and it stays quiet when it does not know, which is the half that keeps it safe
        String[] quiet = {"افتح يوتيوب", "كلم محمود", "بعدين", "خلاص", "النهاردة الجو حلو", "دور على فطار"};
        for (int i = 0; i < quiet.length; i++) ok("quiet on «" + quiet[i] + "»", !Signal.sure(Signal.intent(quiet[i])));

        // the ambiguous set must not be answered by it: those are exactly the sentences that need a question
        int answered = 0, n = 0;
        for (String line : Files.readAllLines(Paths.get("data/corpus/understanding.tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 3 || !"ambiguous".equals(f[0].trim())) continue;
            n++;
            if (Signal.sure(Signal.intent(f[2].trim()))) answered++;
        }
        ok("it does not answer for the ambiguous set: " + answered + " of " + n, answered == 0);

        // main, 22 December: the verb with the pronoun on it is the verb, and a complete sentence is executed
        // rather than asked about. The glue is a rule (a known verb plus a pronoun), not a list of sentences.
        String[] glued = {"حطلي موعد ١١ الظهر", "حطلي موعد السبت الصبح", "ابحثلي في يوتيوب عن كهربائي",
                "دورلي في جوجل على كهربائي", "سجلها عندك اشتري لبس", "صحيلي ١١ الظهر"};
        String[] want = {"CALENDAR", "CALENDAR", "SEARCH", "SEARCH", "NOTE", "ALARM"};
        for (int i = 0; i < glued.length; i++) {
            String got = Signal.intent(glued[i]);
            ok("a glued verb is the verb: «" + glued[i] + "» -> " + got, want[i].equals(got));
        }
        ok("the pronoun is kept: «حطلي» -> حط + لي",
                "حط".equals(ai.ingobia.voice.Glue.stem("حطلي")) && "لي".equals(ai.ingobia.voice.Glue.pronoun("حطلي")));
        ok("«سجلها» -> سجل + ها",
                "سجل".equals(ai.ingobia.voice.Glue.stem("سجلها")) && "ها".equals(ai.ingobia.voice.Glue.pronoun("سجلها")));
        ok("a word that is not a glued verb is left alone", ai.ingobia.voice.Glue.split("الواتساب").equals("الواتساب"));
        ok("and a bare verb is not glued", ai.ingobia.voice.Glue.stem("حط").length() == 0);
        // the line main drew: a complete sentence executes, an incomplete one still asks
        ok("an appointment with no time still asks", "".equals(Signal.intent("حطلي موعد")));
        ok("a search with nothing to search for still asks", "".equals(Signal.intent("دور على حاجة")));
        // the two real over-asks the phone measured on 8.84: a softener in front is not part of the request, and a
        // verb the parser does not read still opens the app he named
        ok("a softener in front is not part of the request: «معلش عايز أضيف موعد السبت الصبح»",
                "CALENDAR".equals(Signal.intent("معلش عايز أضيف موعد السبت الصبح")));
        ok("and «معلش ادخل الواتساب بسرعة» -> OPEN", "OPEN".equals(Signal.intent("معلش ادخل الواتساب بسرعة")));
        ok("a verb with an app he has opens it: «ادخل الواتساب»", "OPEN".equals(Signal.intent("ادخل الواتساب")));
        ok("a verb with no app stays a question: «ادخل البيت»", "".equals(Signal.intent("ادخل البيت")));

        // main's order, 22 December: a sentence that is not a send must never become one, whatever it says. The send
        // is the one act that cannot be taken back, so the whole corpus is walked: every row whose intent is not SEND
        // must not be read as SEND by the path.
        int sends = 0, notSendRows = 0;
        for (String line : Files.readAllLines(Paths.get("data/corpus/heldout.tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 3) continue;
            if ("SEND".equals(f[1].trim())) continue;
            notSendRows++;
            String got = ai.ingobia.voice.ShippedPath.act(f[2].trim(), true, true, new String[1]);
            if ("SEND".equals(got)) { sends++; if (sends <= 5) System.out.println("BAD  not a send, read as one: «" + f[2].trim() + "»"); }
        }
        ok("no sentence outside the send family is read as a send: " + sends + " of " + notSendRows, sends == 0);

        System.out.println("SignalTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
