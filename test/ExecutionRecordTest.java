import ai.ingobia.voice.ExecutionRecord;

/**
 * The execution record: frozen at confirmation, revalidated before it runs, and honest about an unknown
 * outcome. The two cases that carry the weight are a target that moved between the screen and the press, and a
 * send whose result nobody knows, which must never be retried blind.
 */
public class ExecutionRecordTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static ExecutionRecord send(long now) {
        return ExecutionRecord.create("message", "com.whatsapp", "01000000000", "صلي على النبي", "chat:محمود", now);
    }

    public static void main(String[] a) {
        long t = 1000000L;

        // --- it runs only when nothing moved
        ExecutionRecord r = send(t);
        ok("an unchanged record passes revalidation",
                r.revalidate(t + 1000, "com.whatsapp", "01000000000", "صلي على النبي", "chat:محمود")
                        == ExecutionRecord.OK);
        ok("and may start", r.markExecuting(t + 1000));
        ok("it is executing", r.state() == ExecutionRecord.EXECUTING);
        ok("a second start is refused", !r.markExecuting(t + 1001));

        // --- every material change stops it
        ExecutionRecord c1 = send(t);
        ok("an expired record is refused",
                c1.revalidate(t + ExecutionRecord.LIFE_MS + 1, "com.whatsapp", "01000000000", "صلي على النبي",
                        "chat:محمود") == ExecutionRecord.EXPIRED);
        ExecutionRecord c2 = send(t);
        ok("a different app in front is refused",
                c2.revalidate(t + 1000, "com.android.chrome", "01000000000", "صلي على النبي", "chat:محمود")
                        == ExecutionRecord.CHANGED_PACKAGE);
        ExecutionRecord c3 = send(t);
        ok("a different recipient is refused",
                c3.revalidate(t + 1000, "com.whatsapp", "01111111111", "صلي على النبي", "chat:محمود")
                        == ExecutionRecord.CHANGED_TARGET);
        ExecutionRecord c4 = send(t);
        ok("different words are refused",
                c4.revalidate(t + 1000, "com.whatsapp", "01000000000", "كلام تاني", "chat:محمود")
                        == ExecutionRecord.CHANGED_TEXT);
        ExecutionRecord c5 = send(t);
        ok("a different screen is refused",
                c5.revalidate(t + 1000, "com.whatsapp", "01000000000", "صلي على النبي", "chat:سارة")
                        == ExecutionRecord.CHANGED_SCREEN);

        // --- and each refusal says which thing moved
        ok("the package refusal names the app",
                ExecutionRecord.saidWhy(ExecutionRecord.CHANGED_PACKAGE).indexOf("البرنامج") >= 0);
        ok("the target refusal says it will not act",
                ExecutionRecord.saidWhy(ExecutionRecord.CHANGED_TARGET).indexOf("مش هعمل") >= 0);
        ok("the expiry says to say it again",
                ExecutionRecord.saidWhy(ExecutionRecord.EXPIRED).indexOf("قولها تاني") >= 0);

        // --- the three outcomes of a send
        ExecutionRecord d = send(t);
        d.markExecuting(t);
        d.markDone();
        ok("a sent message says it was sent", ExecutionRecord.said(d.state()).equals(ExecutionRecord.SAID_DONE));
        ok("a done record is never retried", !ExecutionRecord.mayRetry(d.state()));

        ExecutionRecord f = ExecutionRecord.create("message", "com.whatsapp", "01000000002", "x", "chat", t);
        f.markExecuting(t);
        f.markFailed();
        ok("a clean failure says it was not sent",
                ExecutionRecord.said(f.state()).equals(ExecutionRecord.SAID_FAILED));
        ok("and a clean failure may be retried", ExecutionRecord.mayRetry(f.state()));

        ExecutionRecord u = ExecutionRecord.create("message", "com.whatsapp", "01000000003", "x", "chat", t);
        u.markExecuting(t);
        u.markUnknown();
        ok("an unknown outcome says it is not known",
                ExecutionRecord.said(u.state()).indexOf("مش متأكد") >= 0);
        ok("an unknown outcome is never retried blind", !ExecutionRecord.mayRetry(u.state()));
        ok("unknown is not the same state as failed", u.state() != ExecutionRecord.FAILED);

        // --- the duplicate guard: a second send to the same target is refused while the first is unknown
        ExecutionRecord g = ExecutionRecord.create("message", "com.whatsapp", "01000000004", "x", "chat", t);
        g.markExecuting(t);
        g.markUnknown();
        ok("a fresh unknown record blocks a second send to the same target",
                ExecutionRecord.duplicateRisk("01000000004", t + 1000));
        ok("a different target is not blocked", !ExecutionRecord.duplicateRisk("01000000005", t + 1000));
        ok("the block lifts once the record is old",
                !ExecutionRecord.duplicateRisk("01000000004", t + ExecutionRecord.LIFE_MS + 1));
        ExecutionRecord forget = ExecutionRecord.create("message", "com.whatsapp", "01000000006", "x", "chat", t);
        forget.markExecuting(t);
        forget.markUnknown();
        ExecutionRecord.forget("01000000006");
        ok("forgetting a target clears its guard", !ExecutionRecord.duplicateRisk("01000000006", t + 1000));

        // --- a clean failure does not block the next attempt
        ExecutionRecord ok2 = ExecutionRecord.create("message", "com.whatsapp", "01000000007", "x", "chat", t);
        ok2.markExecuting(t);
        ok2.markFailed();
        ok("a clean failure does not block a retry", !ExecutionRecord.duplicateRisk("01000000007", t + 1000));

        // --- the log line never carries his words or a name
        ExecutionRecord log = ExecutionRecord.create("message", "com.whatsapp", "01000000008", "كلام خاص", "chat:محمود", t);
        ok("the log line has no text", log.line().indexOf("كلام خاص") < 0);
        ok("the log line has no name", log.line().indexOf("محمود") < 0);
        ok("the log line says which end it reached", log.line().indexOf("pending") >= 0);

        System.out.println("ExecutionRecordTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
