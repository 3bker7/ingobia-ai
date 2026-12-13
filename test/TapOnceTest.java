import ai.ingobia.voice.TapOnce;
import ai.ingobia.voice.WriteAhead;

import java.io.File;
import java.nio.file.Files;

/**
 * The tap, written before it happens: the cases that decide whether a post can go twice.
 */
public final class TapOnceTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("tap").toFile();
        File log = new File(dir, "tap.log");
        String action = TapOnce.actionFor("com.whatsapp");
        String detail = "نشر|com.whatsapp:id/send";

        // 1. a tap that finished: the same control may be tapped again later
        TapOnce a = new TapOnce(new WriteAhead(log), action, detail);
        check("a tap is allowed", a.start(1000L) == TapOnce.ALLOWED, "refused");
        a.done(true, "الشاشة اتغيرت", 1001L);
        TapOnce b = new TapOnce(new WriteAhead(log), action, detail);
        check("the same control later is a new press", b.start(2000L) == TapOnce.ALLOWED, "refused");
        b.done(true, "", 2001L);

        // 2. a tap that started and never ended: the next tap on the same control is a question
        TapOnce c = new TapOnce(new WriteAhead(log), action, "نشر|send");
        check("a second control is allowed", c.start(3000L) == TapOnce.ALLOWED, "refused");
        TapOnce d = new TapOnce(new WriteAhead(log), action, "نشر|send");
        check("an open tap asks instead of tapping", d.start(4000L) == TapOnce.ASK, "allowed");
        check("the question says what it is", d.ask().contains("الضغطة"), d.ask());

        // 3. a different app is not blocked by another app's open tap
        TapOnce e = new TapOnce(new WriteAhead(log), TapOnce.actionFor("com.instagram"), "نشر|send");
        check("another app is not blocked", e.start(5000L) == TapOnce.ALLOWED, "refused");
        e.done(false, "ماداسش", 5001L);

        // 4. a tap that provably did not happen closes its line, so a retry is allowed
        TapOnce f = new TapOnce(new WriteAhead(log), action, "نشر|send2");
        check("after a closed failure the tap may be retried", f.start(6000L) == TapOnce.ALLOWED, "refused");
        f.done(true, "", 6001L);

        // 5. no journal: the tap still happens, and nothing pretends it was written down
        TapOnce g = new TapOnce(null, action, "x");
        check("with no journal the tap goes", g.start(7000L) == TapOnce.ALLOWED, "refused");
        g.done(true, "", 7001L);

        System.out.println("TapOnceTest: " + passed + " passed, " + failed + " failed");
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
