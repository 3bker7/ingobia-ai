import ai.ingobia.voice.SendOnce;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * «ابعت رسالة لفاروق فيها ازيك» must send exactly once. Four scenarios, one assertion.
 *
 * This is the harm the product must not cause, so the test comes before the code: a duplicated message is
 * worse than a message that did not go, because he cannot take it back.
 */
public class SendOnceTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String read(String rel) {
        try {
            return new String(Files.readAllBytes(new File(root(), rel).toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) {
            return "";
        }
    }

    public static void main(String[] a) {
        long t = 2000000L;

        // ---------------------------------------------------------------- 1. normal
        SendOnce n = SendOnce.forConfirmation("c-normal");
        ok("1: the first confirmation may send", n.begin(t) == SendOnce.ALLOWED);
        ok("1: it is sending", n.state() == SendOnce.SENDING);
        n.sent();
        ok("1: it is sent", n.state() == SendOnce.SENT);
        ok("1: a second press of the same confirmation sends nothing", n.begin(t + 500) == SendOnce.REFUSED);
        ok("1: and the state is still sent", n.state() == SendOnce.SENT);
        ok("1: a sent message is never retried", !SendOnce.mayRetry(n.state()));
        ok("1: it says it was sent", SendOnce.said(n.state()).equals(SendOnce.SAID_SENT));

        // ---------------------------------------------------------------- 2. slow, then unknown
        SendOnce s = SendOnce.forConfirmation("c-slow");
        ok("2: the send starts", s.begin(t) == SendOnce.ALLOWED);
        s.timedOut();
        ok("2: a slow result is UNKNOWN, not FAILED", s.state() == SendOnce.UNKNOWN);
        ok("2: unknown is not the failed state", s.state() != SendOnce.FAILED_BEFORE_PRESS);
        ok("2: an unknown send is never retried", !SendOnce.mayRetry(s.state()));
        ok("2: a second press sends nothing", s.begin(t + 7000) == SendOnce.REFUSED);
        ok("2: and it asks him instead of deciding", SendOnce.said(s.state()).indexOf("مش متأكد") >= 0);
        // late evidence: the service finally reports
        s.sent();
        ok("2: late evidence that it went makes it sent", s.state() == SendOnce.SENT);

        // ---------------------------------------------------------------- 3. killed mid-send
        SendOnce k = SendOnce.forConfirmation("c-killed");
        ok("3: the send starts", k.begin(t) == SendOnce.ALLOWED);
        String blob = k.persist();
        // the process dies here; on the next start the record is read back from disk
        SendOnce back = SendOnce.restore("c-killed", blob, t + 60000);
        ok("3: the record survived the restart", back != null);
        ok("3: an interrupted send comes back as UNKNOWN, never as ready",
                back.state() == SendOnce.UNKNOWN);
        ok("3: so the next start sends nothing by itself", back.begin(t + 60001) == SendOnce.REFUSED);
        ok("3: and it asks him", SendOnce.said(back.state()).indexOf("مش متأكد") >= 0);
        // the same confirmation id after a restart is the same action, not a new one
        ok("3: the restarted record is the one the app holds",
                SendOnce.forConfirmation("c-killed").state() == SendOnce.UNKNOWN);
        // an expired record is still an unknown one: time passing does not make it safe to resend
        SendOnce old = SendOnce.restore("c-killed", blob, t + 10 * 60 * 1000L);
        ok("3: an expired interrupted send is still not retryable",
                old.state() == SendOnce.UNKNOWN && !SendOnce.mayRetry(old.state()));

        // ---------------------------------------------------------------- 4. the screen proves it went
        SendOnce d = SendOnce.forConfirmation("c-screen");
        ok("4: the send starts", d.begin(t) == SendOnce.ALLOWED);
        // the service dies and never reports; the thread shows the message and the box is empty
        d.observedOnScreen(true, true);
        ok("4: the screen alone makes it sent", d.state() == SendOnce.SENT);
        ok("4: so nothing is retried", d.begin(t + 1000) == SendOnce.REFUSED);
        ok("4: and it is not reported as failed", !SendOnce.said(d.state()).equals(SendOnce.SAID_FAILED));

        // a screen that does not prove it leaves it unknown, not sent
        SendOnce half = SendOnce.forConfirmation("c-half");
        half.begin(t);
        half.observedOnScreen(true, false);   // in the thread but the box still holds text
        ok("4: a half-observed screen does not count as sent", half.state() == SendOnce.SENDING);
        half.observedOnScreen(false, true);   // box empty but no message in the thread
        ok("4: an empty box alone does not count as sent", half.state() == SendOnce.SENDING);

        // ---------------------------------------------------------------- the retry rule
        SendOnce f = SendOnce.forConfirmation("c-failed");
        f.begin(t);
        f.failedBeforePress();
        ok("the only retryable state is a failure before the press",
                f.state() == SendOnce.FAILED_BEFORE_PRESS && SendOnce.mayRetry(f.state()));
        ok("a failure before the press may start again", f.begin(t + 100) == SendOnce.ALLOWED);
        ok("but only once: the second start of the retry is absorbed",
                f.begin(t + 200) == SendOnce.REFUSED);
        ok("a state that never started cannot be retried",
                !SendOnce.mayRetry(SendOnce.forConfirmation("c-fresh").state()));

        // ---------------------------------------------------------------- two taps at once
        SendOnce r = SendOnce.forConfirmation("c-race");
        int first = r.begin(t);
        int second = r.begin(t);        // the same instant: the record decides, not a race
        ok("two taps at the same instant: one allowed, one refused",
                first == SendOnce.ALLOWED && second == SendOnce.REFUSED);
        ok("and the record is in one state", r.state() == SendOnce.SENDING);

        // ---- the reviewer's second blocking finding: the key is the confirmation, not the content
        String press1 = "pending-p1";
        SendOnce pressA = SendOnce.forConfirmation(press1);
        ok("the first press of a confirmation is allowed", pressA.begin(t) == SendOnce.ALLOWED);
        pressA.sent();
        SendOnce again = SendOnce.forConfirmation(press1);
        ok("a second press on the same confirmation is refused", again.begin(t + 10) == SendOnce.REFUSED);
        ok("and it says the message went, not that it was typed",
                SendOnce.said(again.state()).indexOf("اتبعتت") >= 0);

        String press2 = "pending-p2";
        SendOnce sameWords = SendOnce.forConfirmation(press2);
        ok("the same words in a new confirmation are a new press and must go",
                sameWords.begin(t + 20) == SendOnce.ALLOWED);

        ok("the records are bounded", SendOnce.held() <= 64);

        // ---- and the wiring: the content is not the key any more
        String svc = read("src/ai/ingobia/voice/WhatsAppStatusService.java");
        ok("the service no longer keys the record on the content",
                svc.indexOf("chatNumber + \"|\" + chatName") < 0);
        ok("the key is the confirmation", svc.indexOf("String sendKey = confirmationId") > 0);
        String run = read("src/ai/ingobia/voice/PlanRun.java");
        ok("the plan run carries the confirmation", run.indexOf("String confirmationId") > 0
                && run.indexOf("svc.sendMessage(s.number, s.name, a.arg(0), confirmationId") > 0);
        ok("the confirmation screen passes its own id",
                read("src/ai/ingobia/voice/ConfirmPlan.java").indexOf("PlanRun.run(ConfirmPlan.this, plan, id)") > 0);
        ok("a send that typed nothing no longer claims it typed",
                run.indexOf("if (\"TYPED\".equals(code[0])) return TYPED_NOT_SENT;") > 0);

        System.out.println("SendOnceTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
