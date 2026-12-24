import ai.ingobia.voice.Assist;
import ai.ingobia.voice.AssistAsk;
import ai.ingobia.voice.Consent;
import ai.ingobia.voice.Yes;

/**
 * The proposal the app says out loud, and the voice answer to it (main, 24 December).
 *
 * <p>«أصحيك بكره الساعة ٨ الصبح — أظبطه؟» opened a screen with two buttons, and a man talking to a voice assistant
 * answers with his voice. The question is kept for a short time, an explicit yes runs it, a soft yes asks again, and a
 * late yes answers something that is no longer there (rule 31).
 */
public class AssistAskTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean yes) {
        if (yes) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) {
        long now = 1000000L;
        AssistAsk.clear();
        ok("nothing is waiting before anything is asked", !AssistAsk.waiting(now));
        AssistAsk.offer(Assist.ALARM, now + 3600000L, "اشرب الدوا", "", now);
        ok("a proposal said out loud is waiting", AssistAsk.waiting(now + 5000L));
        ok("and it keeps what it offered", AssistAsk.kind() == Assist.ALARM && AssistAsk.at() == now + 3600000L
                && "اشرب الدوا".equals(AssistAsk.what()));
        ok("his «أيوه» is the yes that runs it", Yes.commit("أيوه"));
        ok("his «تمام» is not", !Yes.commit("تمام"));
        ok("and it is still a yes in words", Yes.of("تمام"));
        ok("«لأ» is neither", !Yes.commit("لأ") && !Yes.of("لأ"));
        ok("a minute later the question has run out", !AssistAsk.waiting(now + 95000L));
        ok("and the life is the same one a message gets", Consent.SEND_LIFE_MS == AssistAsk.LIFE_MS);
        AssistAsk.offer(Assist.ALARM, now + 1000L, "x", "", now);
        AssistAsk.clear();
        ok("a spent question is not waiting", !AssistAsk.waiting(now + 1000L));
        System.out.println("AssistAskTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
