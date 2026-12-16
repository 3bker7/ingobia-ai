import ai.ingobia.voice.Secrets;

import java.util.List;

/**
 * The «سر» button: from that press the recorder keeps that a typing step happened, and never what was typed.
 *
 * <p>Ahmed, 16 December, final: he presses it before the password; the recording pauses until «كمّل»; the value lives in
 * the vault; and `isPassword` is only a fallback, never the rule.
 */
public class SecretsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        Secrets rec = new Secrets();
        t(Secrets.RECORDING.equals(rec.phase()), "the recording starts recording");

        // a normal field keeps what he typed
        Secrets.Event name = rec.typed("edName", "أحمد");
        t(name.kept && "أحمد".equals(name.value), "an ordinary field keeps its text");

        // he presses «سر» before the password field
        rec.pressSecret("edPass");
        t(rec.holding(), "pressing «سر» pauses the recording");
        t(rec.holdLine().indexOf("مش هسجل") > 0, "and the screen says so in his words: «" + rec.holdLine() + "»");

        // what he types there is not kept
        Secrets.Event pass = rec.typed("edPass", "hunter2");
        t(!pass.kept, "the password is not kept");
        t(pass.value.length() == 0, "and its text is not even carried");
        t("TYPE".equals(pass.kind) && "edPass".equals(pass.field), "but the step itself is understood: a typing step there");
        t(rec.clean(), "nothing secret is in what was kept");

        // he presses «كمّل»
        rec.continueAfter();
        t(!rec.holding() && Secrets.RECORDING.equals(rec.phase()), "«كمّل» carries on");
        Secrets.Event next = rec.typed("edNote", "فاتورة ١٢");
        t(next.kept && "فاتورة ١٢".equals(next.value), "and the recording keeps working after it");

        // the fallback marker, when he did not press the button
        Secrets fallback = new Secrets();
        fallback.markPasswordField("edPass2");
        Secrets.Event f = fallback.typed("edPass2", "hunter3");
        t(!f.kept && fallback.clean(), "a password field the phone marks is dropped the same way");
        t(!fallback.holding(), "and it does not pause the recording: the button is what pauses");

        // the whole run of events is in order, and only the safe ones carry text
        List<Secrets.Event> kept = rec.kept();
        t(kept.size() == 3, "three events kept: " + kept.size());
        t(kept.get(1).value.length() == 0 && kept.get(0).value.length() > 0, "the order is the order he did them");
        t(rec.secretFields().size() == 1 && "edPass".equals(rec.secretFields().get(0)), "the field he called secret is known");
        System.out.println(bad == 0 ? "SECRETS: PASS" : "SECRETS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
