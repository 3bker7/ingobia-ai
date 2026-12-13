import ai.ingobia.voice.SendOnce;
import ai.ingobia.voice.WriteAhead;

import java.io.File;
import java.nio.file.Files;

/**
 * The journal wired into the send, tested across a process death.
 *
 * The state machine in SendOnce protects a second tap on a screen that is still alive. These cases are the ones it
 * cannot see: the process died with the press in flight, and the next press must not send the same message again.
 */
public final class WriteAheadSendTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("sendahead").toFile();

        // 1. a send that finished: a later press with the same words is a new press and goes
        File a = new File(dir, "a.log");
        SendOnce.attach(new WriteAhead(a));
        SendOnce s1 = SendOnce.forConfirmation("c1", "SEND", "0100|تمام");
        check("the first press starts", s1.begin(1000L) == SendOnce.ALLOWED, "refused");
        s1.sent(1001L);
        SendOnce s2 = SendOnce.forConfirmation("c2", "SEND", "0100|تمام");
        check("the same words later are a new press", s2.begin(2000L) == SendOnce.ALLOWED, "refused");

        // 2. a send that timed out: the line stays open, and the next press on the same thing is not allowed
        SendOnce s3 = SendOnce.forConfirmation("c3", "SEND", "0101|وصلت");
        check("a press starts", s3.begin(3000L) == SendOnce.ALLOWED, "refused");
        s3.timedOut();
        check("a timed out send is unknown", s3.state() == SendOnce.UNKNOWN, String.valueOf(s3.state()));
        SendOnce.attach(new WriteAhead(a));           // a restart: the memory record is gone, the file is not
        SendOnce s4 = SendOnce.forConfirmation("c4", "SEND", "0101|وصلت");
        check("after a restart the same send starts unknown", s4.state() == SendOnce.UNKNOWN,
                String.valueOf(s4.state()));
        check("after a restart the same send is refused", s4.begin(4000L) == SendOnce.REFUSED, "allowed");
        check("he is asked, not told", SendOnce.SAID_UNKNOWN.equals(SendOnce.said(s4.state())), "wrong words");

        // 3. a different recipient is not blocked by an open line
        SendOnce s5 = SendOnce.forConfirmation("c5", "SEND", "0102|وصلت");
        check("a different recipient goes", s5.begin(5000L) == SendOnce.ALLOWED, "refused");
        s5.sent(5001L);

        // 4. a failure before the press may be retried, and the retry gets its own line
        SendOnce s6 = SendOnce.forConfirmation("c6", "SEND", "0103|بكرة");
        check("a press starts", s6.begin(6000L) == SendOnce.ALLOWED, "refused");
        s6.failedBeforePress();
        check("a failure before the press may be retried", s6.begin(6001L) == SendOnce.ALLOWED, "refused");
        s6.sent(6002L);
        check("the retry closes the record", s6.state() == SendOnce.SENT, String.valueOf(s6.state()));

        // 5. with no journal attached nothing changes for the in-memory path
        SendOnce.attach(null);
        SendOnce s7 = SendOnce.forConfirmation("c7", "SEND", "0104|ماشي");
        check("no journal, still one press", s7.begin(7000L) == SendOnce.ALLOWED
                && s7.begin(7001L) == SendOnce.REFUSED, "second press allowed");

        System.out.println("WriteAheadSendTest: " + passed + " passed, " + failed + " failed");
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
