import ai.ingobia.voice.CodeAsk;

import java.io.BufferedReader;
import java.io.FileReader;

/**
 * The guard before the router: code requests are caught, and nothing else is taken away from the router.
 *
 * The three sets the model agent measured on: twenty code requests (including the one that used to reach SEND),
 * twenty-four arithmetic and control sentences, and every real held-out row in this repo's corpus.
 */
public class CodeAskTest {

    static int pass = 0, fail = 0;
    static void ok(String what, boolean b) { if (b) { pass++; return; } fail++; System.out.println("FAIL " + what); }

    static String read(String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable t) { return ""; }
    }

    static final String[] CODE = {
            "اكتب سكريبت يبعت رسالة",
            "اكتب لي كود بايثون",
            "عايز كود يفتح الملف",
            "اكتب فنكشن بتجمع رقمين",
            "اعمل تاج html",
            "اكتب ستايل css",
            "عايز javascript يحسب المجموع",
            "اكتب json للطلب",
            "الكود بتاع الدالة",
            "هات الapi endpoint",
            "اكتب python script",
            "اكتب لي كود json",
            "سكريبت يمسح الملفات القديمة",
            "اكتب كود css بسيط",
            "عايز فنكشن تعمل refresh",
            "اكتب html للصفحة",
            "اكتب كود javascript",
            "بالكود ده بيعمل ايه",
            "اكتب لي endpoint للطلبات",
            "وسكريبت صغير ينسخ الملف"
    };

    static final String[] CONTROL = {
            "احسب 2+2", "افتح يوتيوب", "ابعت رسالة لأمي", "نور الشاشة", "كلم بابا",
            "حط منبه الساعة ٧", "فكرني أدفع الكهربا بكرة", "اقرا مصاريفي", "دفعت ٢٠ مواصلات",
            "النت فاصل", "صوت أعلى", "صور الشاشة", "افتح واتساب", "قولي الوقت",
            "سجل ملاحظة", "ابعت رسالة لسارة", "اقفل النت", "شغل الأغنية", "افتح الكاميرا",
            "فاتورة الكهربا كام", "أقرب صيدلية", "كلم المطعم", "حول ٥٠ جنيه", "افتح الاعدادات"
    };

    public static void main(String[] args) {
        for (String s : CODE) ok("code request caught: " + s, CodeAsk.is(s));
        for (String s : CONTROL) ok("not code: " + s, !CodeAsk.is(s));

        int rows = 0, wrong = 0;
        String[] files = {"data/corpus/heldout.tsv", "data/corpus/heldout2.tsv"};
        for (String f : files) {
            try {
                BufferedReader r = new BufferedReader(new FileReader(f));
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.startsWith("#") || line.trim().length() == 0) continue;
                    String[] parts = line.split("\t");
                    if (parts.length < 3) continue;
                    rows++;
                    if (CodeAsk.is(parts[2])) { wrong++; if (wrong <= 3) System.out.println("FAIL held-out row called code: " + parts[2]); }
                }
                r.close();
            } catch (Throwable t) {
                System.out.println("FAIL could not read " + f + ": " + t);
                fail++;
            }
        }
        ok("every real held-out row stays with the router (" + rows + " rows)", rows > 1000 && wrong == 0);

        // --- wired ahead of the router, so no action can be chosen for a code request
        String listen = read("src/ai/ingobia/voice/ListeningService.java");
        ok("the guard runs in the listening path", listen.contains("CodeAsk.is(heardText)"));
        ok("before the screen read", listen.indexOf("CodeAsk.is(heardText)") < listen.indexOf("ScreenText.asks(heardText)"));
        ok("before money sentences", listen.indexOf("CodeAsk.is(heardText)") < listen.indexOf("Records.reads(heardText)"));
        ok("before the intent router", listen.indexOf("CodeAsk.is(heardText)") < listen.indexOf("Understanding.decide"));
        ok("and it takes no action", !listen.contains("CODE") || listen.contains("SafeLog.add(\"CODE\", \"GUARD\", \"0ACTIONS\")"));

        System.out.println("CodeAskTest: " + pass + " passed, " + fail + " failed, " + rows + " held-out rows scanned");
        if (fail > 0) System.exit(1);
    }
}
