import ai.ingobia.voice.StatusGuard;

/**
 * The status flow ends out loud, and it names the step it stopped at.
 *
 * <p>Ahmed, 16 December: it reached WhatsApp's status screen and stood still with nothing on screen. A step that
 * kept saying «advanced» reset the deadline for ever; these checks hold the two limits that end that.
 */
public final class StatusGuardTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a fresh step keeps trying", !StatusGuard.giveUp(0, 0));
        ok("and so does a few tries in", !StatusGuard.giveUp(5, 3000));
        ok("but a step that never advances gives up: " + StatusGuard.MAX_TRIES_IN_STEP,
                StatusGuard.giveUp(StatusGuard.MAX_TRIES_IN_STEP, 1000));
        ok("and the whole flow has its own limit", StatusGuard.giveUp(1, StatusGuard.MAX_FLOW_MS));
        ok("a long flow is a stop even if steps keep advancing", StatusGuard.giveUp(0, StatusGuard.MAX_FLOW_MS + 1));

        // --- the sentence names the step, and says nothing was published
        ok("the stop names the last step: " + StatusGuard.stoppedAt("دخلت إنشاء حالة"),
                StatusGuard.stoppedAt("دخلت إنشاء حالة").indexOf("دخلت إنشاء حالة") >= 0);
        ok("with no step it says it was from the start",
                StatusGuard.stoppedAt("").indexOf("أول ما بدأت") >= 0);
        String typed = StatusGuard.sentence("كتبت النص", true);
        ok("when the text was typed it says the send is his to press: " + typed,
                typed.indexOf("ماضغطتش إرسال") >= 0);
        String nothing = StatusGuard.sentence("دخلت إنشاء حالة", false);
        ok("and it says plainly that nothing was published", nothing.indexOf("مفيش حاجة اتنشرت") >= 0);
        ok("never a silent stop", nothing.indexOf("وقفت عند") >= 0);

        System.out.println("StatusGuardTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
