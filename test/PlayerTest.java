import ai.ingobia.voice.Ladder;
import ai.ingobia.voice.Player;
import ai.ingobia.voice.Proof;
import ai.ingobia.voice.Run;
import ai.ingobia.voice.Sheet;

import java.util.ArrayList;
import java.util.List;

/**
 * Playing a whole sheet: every step found, acted on, and proved - and the first thing that does not hold stops the run.
 *
 * <p>This is Ahmed's own example in miniature: enter the app, type the data, save, and the confirmation appears.
 */
public class PlayerTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    /** A screen that can be changed by the fake act, so a step can prove itself. */
    static final class Fake implements Player.Screen, Player.Act {
        final List<Ladder.Node> nodes = new ArrayList<Ladder.Node>();
        final List<String> texts = new ArrayList<String>();
        final List<String> ids = new ArrayList<String>();
        String screen = "تسجيل الدخول";
        boolean spinner = false;
        String typed = "";

        Fake add(String id, String text, String cls, boolean click, boolean edit) {
            nodes.add(new Ladder.Node(id, text, cls, click, edit, nodes.size()));
            ids.add(id);
            texts.add(text);
            return this;
        }
        public List<Ladder.Node> nodes() { return nodes; }
        public Proof.Seen seen() { return new Proof.Seen(texts, ids, screen, null, null); }
        public boolean spinner() { return spinner; }
        public long quietMs() { return 1000; }
        boolean neverConfirm = false;
        public boolean tap(Ladder.Node n) {
            if ("btnSave".equals(n.viewId) && !neverConfirm) { screen = "الفاتورة"; texts.add("تم الحفظ"); }
            return true;
        }
        public boolean type(Ladder.Node n, String v) { typed = v; return true; }
    }

    static final class Box implements Player.Vault {
        final String value, why;
        Box(String v, String w) { value = v; why = w; }
        public String value(String id) { return value; }
        public String why(String id) { return why; }
    }

    static final String SHEET =
            "skill\tرفع فاتورة\napp\tcom.example.portal\n"
            + "step\t1\tTYPE\tالاسم\tviewId:edName\tvar:أحمد\tpost:نص:الاسم\n"
            + "step\t2\tTAP\tحفظ\tviewId:btnSave\tpost:نص:تم الحفظ\n"
            + "success\tنص:تم الحفظ\n";

    public static void main(String[] a) {
        Sheet.Read sheet = Sheet.parse(SHEET);
        t(sheet.ok(), "the sheet reads: " + sheet.why);

        Fake phone = new Fake().add("edName", "الاسم", "android.widget.EditText", false, true)
                .add("btnSave", "حفظ", "android.widget.Button", true, false);
        Run run = Player.play(sheet, phone, phone, new Box("", ""));
        t(run.outcome().equals(Proof.SUCCESS), "the whole routine succeeds and proves it: " + run.outcome());
        t("أحمد".equals(phone.typed), "the value it typed is the one in the sheet");

        // the button is not there: the run stops at step 2 with the real reason, and step 2 is not recorded as done
        Fake missing = new Fake().add("edName", "الاسم", "android.widget.EditText", false, true);
        Run stuck = Player.play(sheet, missing, missing, new Box("", ""));
        t(stuck.outcome().equals(Proof.FAILED_AT + 2), "it stops at the step it could not do: " + stuck.outcome());
        t(stuck.line(sheet.steps).indexOf("مش لاقي") > 0, "and the reason is the real one: «" + stuck.line(sheet.steps) + "»");

        // the steps have no conditions of their own and the confirmation never appears: completed, not successful
        Sheet.Read loose = Sheet.parse(
                "skill\tx\napp\ta\n"
                + "step\t1\tTAP\tحفظ\tviewId:btnSave\n"
                + "success\tنص:تم الحفظ\n");
        Fake silent = new Fake().add("btnSave", "حفظ", "android.widget.Button", true, false);
        silent.neverConfirm = true;
        Run noProof = Player.play(loose, silent, silent, new Box("", ""));
        t(noProof.outcome().equals(Proof.NO_EVIDENCE), "no marker means completed without proof: " + noProof.outcome());

        // and when the step does carry the confirmation as its condition, a missing confirmation is a failed step
        Fake silent2 = new Fake().add("edName", "الاسم", "android.widget.EditText", false, true)
                .add("btnSave", "حفظ", "android.widget.Button", true, false);
        silent2.neverConfirm = true;
        Run failedStep = Player.play(sheet, silent2, silent2, new Box("", ""));
        t(failedStep.outcome().equals(Proof.FAILED_AT + 2), "a condition on the step makes it a failure at that step: " + failedStep.outcome());

        // a secret step: the vault supplies it, and a locked vault stops with its own reason
        Sheet.Read withSecret = Sheet.parse(
                "skill\tx\napp\ta\n"
                + "step\t1\tTYPE\tخانة السر\tviewId:edPass\tvault:portal-pass\tpost:نص:خانة السر\n"
                + "success\tنص:تم الحفظ\n");
        Fake pass = new Fake().add("edPass", "خانة السر", "android.widget.EditText", false, true);
        Run ok = Player.play(withSecret, pass, pass, new Box("hunter2", ""));
        t("hunter2".equals(pass.typed), "the vault value is what gets typed");
        t(ok.outcome().equals(Proof.NO_EVIDENCE), "and the run carries on to the marker check: " + ok.outcome());
        Fake pass2 = new Fake().add("edPass", "خانة السر", "android.widget.EditText", false, true);
        Run locked = Player.play(withSecret, pass2, pass2, new Box("", "الخزنة مقفولة"));
        t(locked.outcome().equals(Proof.FAILED_AT + 1), "a locked vault stops at that step: " + locked.outcome());
        t(locked.line(withSecret.steps).indexOf("الخزنة مقفولة") > 0, "and says why: «" + locked.line(withSecret.steps) + "»");

        // a broken sheet plays nothing and says why
        Run broken = Player.play(Sheet.parse("skill\tx\n"), phone, phone, new Box("", ""));
        t(!broken.outcome().equals(Proof.SUCCESS), "a sheet that cannot run does not run: " + broken.outcome());
        System.out.println(bad == 0 ? "PLAYER: PASS" : "PLAYER: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
