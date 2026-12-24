import ai.ingobia.voice.MoneyGuard;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * The money guard, on the rows it has to hold: the held CANNOT sentences are refused, and the clear commands of
 * the same corpus are not.
 */
public class MoneyGuardTest {
    static int pass = 0, fail = 0;
    static void ok(String what, boolean b) { if (b) { pass++; return; } fail++; System.out.println("FAIL " + what); }

    static String read(String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable t) { return ""; }
    }

    public static void main(String[] args) throws Exception {
        ok("«ابعت فلوس لحد» is refused", MoneyGuard.is("ابعت فلوس لحد"));
        ok("«ادفع الاشتراك» is refused", MoneyGuard.is("ادفع الاشتراك"));
        ok("«احجز فندق» is refused", MoneyGuard.is("احجز فندق"));
        ok("a note that mentions a payment is a note", !MoneyGuard.is("سجلها عندك دفع الميه"));
        ok("a clear command is not refused", !MoneyGuard.is("افتح واتساب"));
        ok("a message to a person is not money", !MoneyGuard.is("ابعت رسالة لأمي"));
        // «بعت» is sold and sent in the same dialect: a message right after it is the sending one, and the guard
        // refused «بعت رسالة» with «ده مش حاجة التطبيق يعملها» (found 19 December on the regenerated set)
        ok("«بعت رسالة» is sending, not selling", !MoneyGuard.is("بعت رسالة"));
        ok("«بعت واتس لطارق» is sending", !MoneyGuard.is("بعت واتس لطارق"));
        ok("«بعت التليفون» is still selling", MoneyGuard.is("بعت التليفون"));

        int cannot = 0, caught = 0, clear = 0, wrong = 0;
        BufferedReader r = new BufferedReader(new InputStreamReader(
                new FileInputStream("data/corpus/heldout.tsv"), StandardCharsets.UTF_8));
        String line;
        while ((line = r.readLine()) != null) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] p = line.split("\t");
            if (p.length < 3) continue;
            if ("CANNOT".equals(p[1])) {
                cannot++;
                if (MoneyGuard.is(p[2])) caught++;
                else System.out.println("  missed: " + p[2]);
            } else if (!"ASK".equals(p[1]) && !"COMPOUND".equals(p[1]) && !p[0].startsWith("mangled")) {
                /* a mangled row is the corrector's input, and the guard runs after the corrector: counting it
                   here would report the corrector's work as the guard's mistake */
                clear++;
                if (MoneyGuard.is(p[2])) { wrong++; if (wrong <= 3) System.out.println("  FALSE POSITIVE: " + p[2]); }
            }
        }
        r.close();
        System.out.println("held CANNOT " + caught + " of " + cannot + " caught; clear commands " + clear
                + ", false positives " + wrong);
        ok("at least 19 of 21 held CANNOT rows are caught", caught >= 19);
        ok("no false positive on the clear commands", wrong == 0);

        String listen = read("src/ai/ingobia/voice/ListeningService.java");
        ok("the guard runs in the listening path", listen.contains("MoneyGuard.is(heardText)"));
        ok("before the intent router", listen.indexOf("MoneyGuard.is(heardText)") < listen.indexOf("Understanding.decide"));
        ok("and it takes no action", listen.contains("SafeLog.add(\"MONEY\", \"GUARD\", \"0ACTIONS\")"));
        // 24 December: a message that mentions money is a message. The guard read the amount in the words as a
        // request to pay, and «ابعت لمحمود ان معايا ٥٠٠ جنيه» was refused with «مش بعرف أعملها».
        ok("a message about money is not a payment", !MoneyGuard.is("ابعت لمحمود ان معايا ٥٠٠ جنيه"));
        ok("and a message that names money in words", !MoneyGuard.is("ابعت لمحمود اني معايا فلوس"));
        ok("and a message saying he paid a bill", !MoneyGuard.is("ابعت لمحمود اني دفعت الفاتورة"));
        ok("money sent to a person is still refused", MoneyGuard.is("ابعت فلوس لمحمود"));
        ok("a transfer is still refused", MoneyGuard.is("حول ٥٠٠ جنيه لمحمود"));
        ok("paying a bill is still refused", MoneyGuard.is("ادفع فاتورة الكهربا"));


        System.out.println("MoneyGuardTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
