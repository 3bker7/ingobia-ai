import ai.ingobia.voice.Proof;
import ai.ingobia.voice.Sheet;

import java.util.ArrayList;
import java.util.List;

/**
 * A step counts only when its postcondition holds, and a run counts only when the success marker is on the screen.
 *
 * <p>Ahmed and the review of 16 December: without these two, «ten out of ten» is not a number - the routine could press
 * the wrong thing and still say it worked. A Toast is refused as a marker at recording time.
 */
public class ProofTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static Proof.Seen seen(String[] texts, String[] ids, String screen, Boolean checked, Boolean enabled) {
        List<String> tx = new ArrayList<String>(), id = new ArrayList<String>();
        for (int i = 0; i < texts.length; i++) tx.add(texts[i]);
        for (int i = 0; i < ids.length; i++) id.add(ids[i]);
        return new Proof.Seen(tx, id, screen, checked, enabled);
    }

    static List<Proof.Cond> conds(String... pairs) {
        List<Proof.Cond> out = new ArrayList<Proof.Cond>();
        for (int i = 0; i + 1 < pairs.length; i += 2) out.add(new Proof.Cond(pairs[i], pairs[i + 1]));
        return out;
    }

    public static void main(String[] a) {
        // a step is done when its condition holds
        t(Proof.holds(conds("نص", "تم الحفظ"), seen(new String[]{"تم الحفظ"}, new String[]{}, "الفاتورة", null, null)),
                "the text on the screen is the proof");
        t(!Proof.holds(conds("نص", "تم الحفظ"), seen(new String[]{"جاري الحفظ"}, new String[]{}, "الفاتورة", null, null)),
                "and it is not done while the text is not there");
        t(!Proof.holds(new ArrayList<Proof.Cond>(), seen(new String[]{"تم الحفظ"}, new String[]{}, "", null, null)),
                "no condition at all is not proof of anything");

        // every condition has to hold, not one of them
        t(Proof.holds(conds("نص", "تم الحفظ", "شاشة", "الفاتورة"),
                seen(new String[]{"تم الحفظ"}, new String[]{}, "الفاتورة", null, null)), "both hold, so it is done");
        t(!Proof.holds(conds("نص", "تم الحفظ", "شاشة", "الفاتورة"),
                seen(new String[]{"تم الحفظ"}, new String[]{}, "تسجيل الدخول", null, null)),
                "one of them missing is not done");

        // the other kinds
        t(Proof.holds(conds("عنصر", "btnSave"), seen(new String[]{}, new String[]{"btnSave"}, "", null, null)), "an element by its id");
        t(Proof.holds(conds("مختار", "true"), seen(new String[]{}, new String[]{}, "", Boolean.TRUE, null)), "a box that got ticked");
        t(!Proof.holds(conds("مختار", "true"), seen(new String[]{}, new String[]{}, "", Boolean.FALSE, null)), "and one that did not");
        t(Proof.holds(conds("مفعّل", "false"), seen(new String[]{}, new String[]{}, "", null, Boolean.FALSE)), "a button that went disabled");
        t(Proof.holds(conds("مفيش", "جاري الحفظ"), seen(new String[]{"تم الحفظ"}, new String[]{}, "", null, null)), "a spinner that went away");
        t(!Proof.holds(conds("مختار", "true"), seen(new String[]{}, new String[]{}, "", null, null)), "a state nobody reported is not proof");

        // the words the report uses
        t("نجحت".equals(Proof.word(Proof.SUCCESS)), "success is said plainly");
        t(Proof.word(Proof.NO_EVIDENCE).indexOf("من غير دليل") > 0, "finished without proof says exactly that");
        t(Proof.word(Proof.FAILED_AT + 4).indexOf("٤") > 0, "a failure names the step: " + Proof.word(Proof.FAILED_AT + 4));
        t(Proof.word(Proof.STOPPED_AT + 2).indexOf("٢") > 0, "and so does a stop");

        // a Toast can never be the marker
        t(Proof.markerProblem("toast:تم الحفظ").length() > 0, "a toast marker is refused");
        t(Proof.markerProblem("نص:تم الحفظ").length() == 0, "a text on the screen is accepted");
        t(Proof.markerProblem("شاشة:الفاتورة").length() == 0, "and so is a screen");
        t(Proof.markerProblem("").length() > 0, "nothing is not a marker");
        t(Proof.markerProblem("حاجة كده").length() > 0, "a marker with no kind is refused");

        // a sheet that asks for a toast marker does not load, and says why
        Sheet.Read toast = Sheet.parse("skill\tx\napp\ta\nstep\t1\tTAP\tدوس\tviewId:z\nsuccess\ttoast:تم\n");
        t(!toast.ok() && toast.why.indexOf("Toast") > 0, "the sheet itself is refused: " + toast.why);

        // a postcondition travels with the step
        Sheet.Read sheet = Sheet.parse("skill\tx\napp\ta\nstep\t1\tTAP\tحفظ\tviewId:btnSave\tpost:نص:تم الحفظ\nsuccess\tنص:تم الحفظ\n");
        t(sheet.ok(), "a sheet with a postcondition reads: " + sheet.why);
        t(sheet.steps.get(0).post.size() == 1, "the step carries one condition");
        t("نص".equals(sheet.steps.get(0).post.get(0).kind), "and it is the one written");
        t(Sheet.parse("skill\tx\napp\ta\nstep\t1\tTAP\tحفظ\tviewId:z\tpost:بلا معنى\nsuccess\tنص:تم\n").why.indexOf("مش مفهوم") > 0,
                "a condition with no kind is named, not guessed");
        System.out.println(bad == 0 ? "PROOF: PASS" : "PROOF: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
