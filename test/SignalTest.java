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
        String missing = "ما تنساني أروح للدكتور";
        ok("a reminder with no time asks when, instead of saving a note",
                "ASK".equals(ai.ingobia.voice.ShippedPath.act(missing, true, true, new String[1]))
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

        System.out.println("SignalTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
