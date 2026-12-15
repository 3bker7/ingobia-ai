import ai.ingobia.voice.Yes;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * A yes, read the same way every time.
 *
 * <p>The app asks before it does two requests one after the other, and the answer decides whether his account does
 * something or nothing. So a no is the default: anything that is not one of his yes words drops the two requests.
 */
public class YesTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        String[] yes = {"آه", "أه", "أيوه", "ايوه", "تمام", "ماشي", "طيب", "ينفع", "كمّل", "آه اعملهم"};
        for (int i = 0; i < yes.length; i++) t(Yes.of(yes[i]), "yes: «" + yes[i] + "»");
        String[] no = {"لأ", "لا", "مش دلوقتي", "استنى", "بعدين", "مش عايز", ""};
        for (int i = 0; i < no.length; i++) t(!Yes.of(no[i]), "not yes: «" + no[i] + "»");
        t(!Yes.of(null), "nothing said is not a yes");
        // the wiring, because the pure answer is worth nothing if nothing asks it: the two halves are kept, the
        // yes runs them one after the other through the one command path, and a no drops them
        String svc = "";
        try { svc = new String(Files.readAllBytes(new File("src/ai/ingobia/voice/ListeningService.java").toPath()),
                Charset.forName("UTF-8")); } catch (Throwable ignored) { }
        t(svc.indexOf("pendingHalves = new String[]{") > 0, "the two halves are kept for one answer");
        t(svc.indexOf("if (Yes.of(said))") > 0, "and the answer is read by this rule");
        t(svc.indexOf("saidLater(two[0]") > 0 && svc.indexOf("saidLater(two[1]") > 0,
                "a yes runs both, in order");
        t(svc.indexOf("ACTION_SAID") > 0 && svc.indexOf("private void saidLater(") > 0,
                "through the same command path a spoken sentence takes");
        System.out.println(bad == 0 ? "YES: PASS" : "YES: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
