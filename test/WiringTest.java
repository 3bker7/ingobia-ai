import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The code that exists must be the code the app runs.
 *
 * <p>Main's rule, 21 December, after the release gate found `EmergencySay.answer()` written, tested and never called: a
 * line in a release note has to be checked through the app's own path, not through an isolated function. The isolated
 * test says «the function works», not «the app uses it». This test reads ListeningService - the file the app runs - and
 * fails when a decision is made in a pure class and the service never asks it, or when the emergency offer is put back
 * in front of the command path.
 */
public class WiringTest {

    static int passed = 0, failed = 0;

    static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        String s = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ListeningService.java")),
                StandardCharsets.UTF_8);
        check("the emergency answer is read by the service", s.contains("EmergencySay.answer(said)"));
        check("the emergency offer is armed by the service", s.contains("EmergencySay.arm("));
        // main's ruling, 21 December: the number comes from the phone's country, never from this code
        check("the emergency number comes from the phone", s.contains("EmergencyDial.numberFor("));
        check("with no number the app opens the system's emergency screen", s.contains("EmergencyDial.openEmergencyDialer("));
        check("no emergency number is written in the service", !s.contains("\"123\"") && !s.contains("\"180\"")
                && !s.contains("\"122\""));
        check("the call waits for a yes", s.contains("EmergencySay.SAID_YES.equals(how)"));
        check("a sentence that is not an answer cancels the offer", s.contains("EmergencySay.SAID_OTHER.equals(how)"));
        int run = s.indexOf("runCommand(local);");
        int offer = s.indexOf("EmergencySay.number(said)");
        check("the emergency offer comes after the command path", run > 0 && offer > run);
        check("the contacts rule is wired", s.contains("ContactsSay.asks(said)") && s.contains("ContactsSpeak.answer("));
        check("the display rule is wired", s.contains("DisplaySay.kind(said)") && s.contains("DisplaySay.arm("));
        check("the display offer waits for a yes too", s.contains("DisplaySay.pending("));
        check("the message that waits for a yes is still wired", s.contains("SendAsk.pending("));
        // «اختبر نفسك»: the screen must be reachable from the service, not only from a test
        check("the near-day offer is wired to the service",
                s.contains("NearDay.pending(") && s.contains("NearDay.arm(") && s.contains("NearDay.guess("));
        // 22 December: the offer moved out of the local path and into one function both doors call, so this check
        // reads the new wiring - and it also insists the gate is called where every command passes, which is the
        // half that was missing when 19 rows opened the app on the spot
        check("the app-at-a-time offer is wired to the service",
                s.contains("LaterOpen.app(c)") && s.contains("LaterOpen.ask(")
                        && s.contains("laterNotNow(c, c.raw"));
        check("the future-time gate sits where every command passes", s.contains("LaterGate.blocks(c, said)"));
        // 22 December: «أنا عايز تقول لـطارق اني جاي» said «مش لاقي طارق» with طارق in the phone, because the
        // recipient split could not read the shape and the parser's own name was never looked up
        check("the parser's own recipient is looked up before the app refuses",
                s.contains("Contacts.find2(this, c.target)") && s.contains("FROM_TARGET"));
        check("the self test is wired to the service", s.contains("SelfCheck.asks(said)")
                && s.contains("SelfCheckPage.class"));
        System.out.println("WiringTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
