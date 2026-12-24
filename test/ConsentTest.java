import ai.ingobia.voice.Command;
import ai.ingobia.voice.Consent;
import ai.ingobia.voice.SendAsk;

/**
 * A yes answers the thing that was in front of him when he was asked, and nothing else (main, 24 December).
 *
 * <p>Three states, each one a way the old code could have sent something he never agreed to: a yes after the question
 * ran out, a yes for a message whose name or words changed while the question was open, and a yes to a plan that is no
 * longer the one on screen.
 */
public class ConsentTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean yes) {
        if (yes) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    static Command send(String who, String text) {
        Command c = new Command();
        c.type = Command.WA_MESSAGE;
        c.target = who;
        c.text = text;
        return c;
    }

    public static void main(String[] a) {
        long now = 1000000L;
        ok("a yes ten seconds after the question is an answer", Consent.fresh(now, now - 10000L, Consent.PLAN_LIFE_MS));
        ok("a yes a minute later is not", !Consent.fresh(now, now - 60000L, Consent.PLAN_LIFE_MS));
        ok("a yes with no question at all is not", !Consent.fresh(now, 0L, Consent.PLAN_LIFE_MS));

        ok("the same message he heard is still the same",
                Consent.sameSend("محمود", "اني جاي", "محمود", "اني جاي"));
        ok("another name is not the message he heard", !Consent.sameSend("محمود", "اني جاي", "طارق", "اني جاي"));
        ok("other words are not the message he heard", !Consent.sameSend("محمود", "اني جاي", "محمود", "اني متأخر"));

        SendAsk.clear();
        SendAsk.offer(send("محمود", "اني جاي"), now);
        ok("SendAsk remembers what it said back to him", SendAsk.stillAsked(send("محمود", "اني جاي")));
        ok("SendAsk refuses a message that changed under him", !SendAsk.stillAsked(send("طارق", "اني جاي")));
        ok("SendAsk still waits inside its life", SendAsk.pending(now + 60000L) != null);
        ok("and gives up after it", SendAsk.pending(now + 95000L) == null);
        ok("and says the question ran out", SendAsk.expired(now + 95000L));
        SendAsk.clear();
        ok("nothing waiting means no stale yes", !SendAsk.expired(now + 95000L));

        ok("the stale line is something he can hear", Consent.STALE.length() > 0);
        ok("the re-ask line is something he can hear", Consent.REASK.length() > 0);
        System.out.println("ConsentTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
