import ai.ingobia.voice.Command;
import ai.ingobia.voice.SendAsk;
import ai.ingobia.voice.Yes;

/**
 * A message waits for his yes, and the question is in the words the app understood.
 *
 * <p>Main's instruction, 21 December: «اكتب لسارة انى هروح السوق» is a message to a person, it never leaves on its
 * own, and the question is not «هتبعت إيه؟» - which asks him to say it all again - but «هبعت لسارة: أنا هروح السوق.
 * أبعتها؟». A yes sends it, a softer yes asks again, anything else drops it.
 */
public final class SendAskTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("هبعت لـساره: انى هروح السوق. أبعتها؟".equals(SendAsk.line("ساره", "انى هروح السوق")),
                "the question carries the person and the words");
        ok(SendAsk.line("ساره", "").startsWith("هبعت لـساره"), "and with no words it still names the person");
        ok(!SendAsk.line("ساره", "").contains(":"), "without asking him to say the message again");

        Command m = new Command();
        m.type = Command.WA_MESSAGE;
        m.target = "ساره";
        m.text = "انى هروح السوق";
        long now = 1797685200000L;
        String said = SendAsk.offer(m, now);
        ok(said.contains("انى هروح السوق"), "the sentence he hears is the one that was built");
        ok(SendAsk.pending(now + 1000) == m, "the message waits for an answer");
        ok(SendAsk.pending(now + SendAsk.LIFE_MS + 1) == null, "and it does not wait forever");
        // asked again after the time ran out, so the yes below is a fresh message and not the expired one
        SendAsk.offer(m, now);
        ok(SendAsk.take() == m, "the yes takes it once");
        ok(SendAsk.take() == null, "and a second yes has nothing to take");

        // the words that send and the words that only agree (Ahmed's rule, 16 December)
        ok(Yes.commit("آه"), "«آه» is an explicit yes");
        ok(Yes.commit("أيوه"), "and «أيوه»");
        ok(!Yes.commit("تمام"), "«تمام» agrees with a fact, it does not send a message");
        ok(Yes.of("تمام"), "and it is still a yes to be asked again about");

        System.out.println("SendAskTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
