import ai.ingobia.voice.CodeWait;
import ai.ingobia.voice.WriteAhead;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The code stage, tested against the four rules and against the one thing that must never be written down.
 */
public final class CodeWaitTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        String app = "com.example.bank";

        // rule 1: nothing is read unless a route has declared it is waiting
        CodeWait idle = new CodeWait();
        CodeWait.Result r1 = idle.onNotification(new CodeWait.Note(app, "كود التحقق", "1234"), 1000L);
        check("nothing is read before a route asks", r1.what == CodeWait.NONE && !r1.usable(), r1.why);

        // the happy path: the right app, a code word, a code
        CodeWait w = new CodeWait();
        w.begin(app, 1000L);
        CodeWait.Result r2 = w.onNotification(new CodeWait.Note(app, "كود التحقق", "كودك 483920"), 2000L);
        check("a code from the right app is taken", r2.usable() && "483920".equals(r2.code), r2.why);

        // one code per declaration: a second notification cannot replace the first
        CodeWait.Result r3 = w.onNotification(new CodeWait.Note(app, "كود التحقق", "كودك 111111"), 2100L);
        check("a second code is not taken", !r3.usable(), r3.why);

        // rule 3: a code from another app is refused even when the shape is right
        CodeWait other = new CodeWait();
        other.begin(app, 1000L);
        CodeWait.Result r4 = other.onNotification(
                new CodeWait.Note("com.other.app", "كود التحقق", "كودك 483920"), 2000L);
        check("a code from another app is refused", r4.what == CodeWait.WRONG_APP && !r4.usable(), r4.why);

        // rule 4: the window closes and the stage stops instead of waiting for ever
        CodeWait late = new CodeWait();
        late.begin(app, 1000L, 5000L);
        CodeWait.Result r5 = late.onNotification(new CodeWait.Note(app, "كود التحقق", "كودك 483920"), 9000L);
        check("a code after the window is expired, not taken", r5.what == CodeWait.EXPIRED && !r5.usable(), r5.why);
        check("the stage stops after expiring", !late.waiting(), "still waiting");

        // shapes: a price, a date, a phone number and a bare number are not codes
        CodeWait s = new CodeWait();
        s.begin(app, 1000L);
        String[] notCodes = {"الإجمالي 240.50", "التاريخ 25/12/2026", "اتصل على 01012345678",
                "1234", "الرصيد 1200", "طلبك رقم 99887766 في الطريق"};
        for (String text : notCodes) {
            s.begin(app, 1000L);
            CodeWait.Result r = s.onNotification(new CodeWait.Note(app, "", text), 2000L);
            check("not a code: " + text, !r.usable(), r.why);
        }

        // a code in Arabic-Indic digits is the same code
        CodeWait a = new CodeWait();
        a.begin(app, 1000L);
        CodeWait.Result r6 = a.onNotification(new CodeWait.Note(app, "رمز التحقق", "الرمز ٤٨٣٩٢٠"), 2000L);
        check("a code in Arabic-Indic digits is read", r6.usable() && "483920".equals(r6.code), r6.why);

        // a code split into two groups is one code
        CodeWait g = new CodeWait();
        g.begin(app, 1000L);
        CodeWait.Result r7 = g.onNotification(new CodeWait.Note(app, "verification code", "483 920"), 2000L);
        check("a grouped code is read as one", r7.usable() && "483920".equals(r7.code), r7.why);

        // rule 2: the code is in no journal line, and the stage writes none of its own with digits
        File dir = Files.createTempDirectory("codewait").toFile();
        File log = new File(dir, "code.log");
        WriteAhead journal = new WriteAhead(log);
        journal.begin("c1", "SIGNUP", "com.example.bank", 1000L);
        CodeWait j = new CodeWait();
        j.begin(app, 1000L);
        CodeWait.Result r8 = j.onNotification(new CodeWait.Note(app, "كود التحقق", "كودك 483920"), 2000L);
        journal.finish("c1", true, CodeWait.journalLine("filled"), 3000L);
        String written = new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8);
        check("the code is taken", r8.usable(), r8.why);
        check("the code is not in the journal", written.indexOf("483920") < 0, "the code is on disk");
        check("the journal line says the stage ran", written.contains("code-stage"), written);

        System.out.println("CodeWaitTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.out.println("FAILED " + failed);
            System.exit(1);
        }
    }

    private static void check(String what, boolean ok, String detail) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("  FAIL: " + what + " -> " + detail);
        }
    }
}
