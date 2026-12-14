import ai.ingobia.voice.Match;
import ai.ingobia.voice.TapAsk;

import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The rule that decides whether the matcher may reach the tap path: it may propose, it may never press.
 *
 * <p>The map path matches an exact label and is the proven path. The five rules are more forgiving, and a wrong
 * tap on this phone is a message to the wrong person, so the only safe way to use them is as a question. This test
 * holds that property, and it holds the other half too: when the map found the control, this class has no opinion
 * and the old path runs exactly as it did.
 */
public final class TapAskTest {

    private static int passed = 0, failed = 0;

    private static void t(boolean ok, String what) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("BAD  " + what); }
    }

    private static List<Match.Node> one(String text, String id) {
        List<Match.Node> l = new ArrayList<Match.Node>();
        l.add(new Match.Node(text, "", id, true, id));
        return l;
    }

    public static void main(String[] a) throws Exception {
        // the proven path is untouched: an exact map match is not this class's business
        TapAsk exact = TapAsk.decide(true, one("إرسال", "com.whatsapp:id/send"), "إرسال");
        t(exact.kind == TapAsk.NONE && !exact.asks(), "an exact label leaves the old path alone");
        t(exact.said.length() == 0, "and says nothing, because nothing is wrong");

        // one near candidate is a question, and the question names it
        TapAsk near = TapAsk.decide(false, one("إرسال الآن", "com.whatsapp:id/send2"), "إرسال");
        t(near.asks() && near.kind == TapAsk.ONE, "one near candidate asks instead of pressing");
        t(near.proposedId().endsWith("send2"), "the question carries the id of the control it means: " + near.proposedId());
        t(near.said.contains("أدوس"), "and asks him before pressing: " + near.said);

        // two candidates ask which, and never choose
        List<Match.Node> two = new ArrayList<Match.Node>();
        two.add(new Match.Node("إرسال الآن", "", "id/a", true, "a"));
        two.add(new Match.Node("إرسال دايما", "", "id/b", true, "b"));
        TapAsk many = TapAsk.decide(false, two, "ارسال");
        t(many.asks() && many.kind == TapAsk.MANY, "two candidates ask which one");
        t(many.choices().size() == 2, "and the question carries both: " + many.choices());
        t(many.said.contains("أنهي"), "in his words: " + many.said);

        // nothing on the screen
        TapAsk none = TapAsk.decide(false, one("إلغاء", "id/cancel"), "إرسال");
        t(none.kind == TapAsk.NONE && !none.asks(), "a screen without the control asks nothing");
        t(none.said.length() > 0, "and says what it looked for: " + none.said);

        // an empty request never presses
        t(!TapAsk.decide(false, one("إرسال", "id/x"), "  ").asks(), "an empty label asks nothing");

        // ---- reachability: a decision nobody calls is the untrusted-list mistake again ----
        String svc = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/WhatsAppStatusService.java")),
                StandardCharsets.UTF_8);
        t(svc.contains("askAbout("), "the tap path asks about a label the map could not name");
        t(svc.contains("ChooseTap.ask("), "and it shows the question on a screen");
        t(svc.contains("TapAsk.decide("), "and the decision is the tested one, not a second copy");
        String man = new String(Files.readAllBytes(Paths.get("AndroidManifest.xml")), StandardCharsets.UTF_8);
        t(man.contains(".ChooseTap"), "the question screen is declared, or it would not open on a phone");
        String screen = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ChooseTap.java")),
                StandardCharsets.UTF_8);
        t(!screen.contains("dispatchGesture") && !screen.contains("performAction("),
                "and the screen itself never presses: it records what he chose and the walk presses it");

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
