import ai.ingobia.voice.Budget;
import ai.ingobia.voice.Exit;
import ai.ingobia.voice.Resp;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/** The anti-loop table, the exit classification, the measurements, and the rule that must stay alive. */
public class ResponsivenessTest {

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
        long t = 5000000L;

        // --- the ceilings, one per row of the table
        Budget b = new Budget();
        b.reset(t);
        ok("a screen may be read twice", b.attempt(Budget.READ_SCREEN, false) && b.attempt(Budget.READ_SCREEN, false));
        ok("a third read is refused", !b.attempt(Budget.READ_SCREEN, false));
        ok("the refusal has a sentence", Budget.said(Budget.READ_SCREEN, false).equals(Budget.SAID_SCREEN_UNSTABLE));

        Budget tap = new Budget();
        tap.reset(t);
        ok("one navigation tap is allowed", tap.attempt(Budget.TAP, false));
        ok("a second is refused", !tap.attempt(Budget.TAP, false));

        Budget irr = new Budget();
        irr.reset(t);
        ok("an irreversible action is never retried", !irr.attempt(Budget.TAP, true));
        ok("and it says it needs a new confirmation",
                Budget.said(Budget.TAP, true).equals(Budget.SAID_IRREVERSIBLE));

        Budget ask = new Budget();
        ask.reset(t);
        ok("he is asked once", ask.attempt(Budget.ASK, false));
        ok("not twice", !ask.attempt(Budget.ASK, false));
        ok("the ask ceiling has its sentence", Budget.said(Budget.ASK, false).equals(Budget.SAID_ASK_AGAIN));

        Budget rep = new Budget();
        rep.reset(t);
        ok("a repair happens once", rep.attempt(Budget.REPAIR, false) && !rep.attempt(Budget.REPAIR, false));

        // --- the wall clock
        ok("a request inside twenty seconds is alive", b.withinRequest(t + 19000));
        ok("past twenty seconds it stops", !b.withinRequest(t + Budget.REQUEST_MS + 1));
        ok("and the stop has a sentence", Budget.saidTooLong().equals(Budget.SAID_TOO_LONG));
        ok("a step inside 800 ms is alive", Budget.withinStep(t, t + 700));
        ok("past it, the step is over", !Budget.withinStep(t, t + Budget.STEP_MS + 1));

        // --- the same-step rule
        ok("the same screen and the same intent is the loop",
                Budget.sameStepWithoutNews("sig", "sig", "open", "open"));
        ok("a changed screen is news", !Budget.sameStepWithoutNews("sig1", "sig2", "open", "open"));
        ok("a changed intent is news", !Budget.sameStepWithoutNews("sig", "sig", "open", "send"));
        ok("nothing to compare is not a loop", !Budget.sameStepWithoutNews(null, "sig", "open", "open"));

        // --- the exit classification: a crash and a system kill are different answers for him
        ok("a crash record wins", Exit.classify(true, true) == Exit.CRASHED);
        ok("a missing clean exit is a system kill", Exit.classify(false, false) == Exit.KILLED_BY_SYSTEM);
        ok("a clean exit says nothing", Exit.classify(true, false) == Exit.CLEAN && Exit.said(Exit.CLEAN).length() == 0);
        ok("the system-kill sentence points at autostart and battery",
                Exit.said(Exit.KILLED_BY_SYSTEM).indexOf("التشغيل التلقائي") >= 0
                        && Exit.said(Exit.KILLED_BY_SYSTEM).indexOf("البطارية") >= 0);
        ok("and it is not called a crash", Exit.said(Exit.KILLED_BY_SYSTEM).indexOf("وقع") < 0);

        // --- the measurements
        Resp.clear();
        ok("nothing measured yet", Resp.percentile(Resp.ACK, 50) < 0);
        for (int i = 1; i <= 20; i++) Resp.record(i * 10, i * 20, i * 30, i * 40);
        ok("p50 of the acknowledgement is the middle", Resp.percentile(Resp.ACK, 50) >= 100 && Resp.percentile(Resp.ACK, 50) <= 110);
        ok("p95 of the acknowledgement is the tail", Resp.percentile(Resp.ACK, 95) >= 190);
        ok("the page carries the count and both numbers", Resp.page().indexOf("p50") >= 0 && Resp.page().indexOf("p95") >= 0);
        ok("the machine line names all four checkpoints",
                Resp.code().indexOf("ack=") >= 0 && Resp.code().indexOf("verified=") >= 0);

        // --- the rule stays alive: StrictMode is in the app, and the flavour gate is in the pack card
        String home = read("src/ai/ingobia/voice/Home.java");
        ok("StrictMode is installed for disk and slow calls", home.indexOf("StrictMode.setThreadPolicy") >= 0
                && home.indexOf("detectDiskReads") >= 0 && home.indexOf("detectCustomSlowCalls") >= 0);
        ok("and only in a debuggable build", home.indexOf("FLAG_DEBUGGABLE") >= 0);
        ok("the crash record is installed before anything else", home.indexOf("Crash.install(this)") >= 0);
        ok("the heartbeat is checked on start", home.indexOf("Crash.onStart(this)") >= 0);
        ok("the pack card asks the flavour first", home.indexOf("Flavour.hasEngine(this)") >= 0);

        System.out.println("ResponsivenessTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
