import ai.ingobia.voice.Run;
import ai.ingobia.voice.Sheet;

import java.util.List;

/**
 * One run of a routine: every step numbered, nothing skipped, and a report in his words from the same numbers.
 *
 * <p>Ahmed, 16 December: «مفيش تخطي» - a failed step stops the run, and the report says what it did, where it stopped,
 * and why, in the words he would use himself.
 */
public class RunTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static void eq(String want, String got, String label) {
        t(want.equals(got), label + (want.equals(got) ? "" : " — want «" + want + "» got «" + got + "»"));
    }

    static final String SHEET =
            "skill\tرفع فاتورة\napp\tcom.example.portal\n"
            + "step\t1\tTAP\tدخول\tviewId:btnLogin\n"
            + "step\t2\tTYPE\tخانة السر\tviewId:edPass\tvault:portal-pass\n"
            + "step\t3\tTYPE\tخانة الرقم\tviewId:edNo\tvar:number\n"
            + "step\t4\tTAP\tحفظ\tviewId:btnSave\n"
            + "step\t5\tCHECK\tتم الحفظ\n"
            + "success\tنص:تم الحفظ\n";

    public static void main(String[] a) {
        Sheet.Read sheet = Sheet.parse(SHEET);
        t(sheet.ok(), "the sheet reads: " + sheet.why);

        // a run that goes all the way
        Run good = new Run();
        for (int i = 0; i < sheet.steps.size(); i++) good.done(sheet.steps.get(i).n);
        eq("عملت ١ و٢ و٣ و٤ و٥", good.line(sheet.steps), "a whole run is said in order");
        t(!good.stopped(), "and it did not stop");

        // a run that stops at step 4, and nothing after it is recorded
        Run stuck = new Run();
        stuck.done(1); stuck.done(2); stuck.done(3);
        stuck.stop(4, "الزرار مش موجود");
        stuck.done(5);
        t(stuck.stopped(), "a failed step stops the run");
        eq("عملت ١ و٢ و٣، ووقفت في ٤ لأن الزرار مش موجود. ماعملتش ٥", stuck.line(sheet.steps),
                "the report says what it did, where it stopped, why, and what it left");
        t(stuck.lastDone() == 4, "the last step it touched is the one it stopped at: " + stuck.lastDone());

        // a password is a step like the others: the vault gives it the value and the run carries on
        Run secret = new Run();
        secret.done(1); secret.done(2); secret.done(3); secret.done(4); secret.done(5);
        t(!secret.stopped(), "a password step does not stop the run");
        // and when the vault cannot answer, the report says the real reason, never a silent stop
        Run vaultLocked = new Run();
        vaultLocked.done(1);
        vaultLocked.stop(2, "الخزنة مقفولة");
        eq("عملت ١، ووقفت في ٢ لأن الخزنة مقفولة. ماعملتش ٣ و٤ و٥", vaultLocked.line(sheet.steps),
                "a locked vault is said in his words");
        Run changed = new Run();
        changed.done(1);
        changed.stop(2, "كلمة السر اتغيرت");
        t(changed.line(sheet.steps).indexOf("كلمة السر اتغيرت") > 0, "and so is a changed password");

        // nothing at all
        Run none = new Run();
        eq("ماعملتش ولا خطوة", none.line(sheet.steps), "a run that did nothing says that");

        // the numbers are the sheet's own, so «وقفت في ٤» means step 4 of the sheet
        List<Integer> left = stuck.notReached(sheet.steps);
        t(left.size() == 1 && left.get(0) == 5, "the step never reached is named by its number: " + left);
        // the outcome schema: finished without proof is not success
        Run proved = new Run();
        for (int i = 0; i < sheet.steps.size(); i++) proved.done(sheet.steps.get(i).n);
        t(ai.ingobia.voice.Proof.NO_EVIDENCE.equals(proved.outcome()), "every step done, no marker seen: completed, not successful");
        proved.sawEvidence();
        t(ai.ingobia.voice.Proof.SUCCESS.equals(proved.outcome()), "with the marker seen it is a success");
        t((ai.ingobia.voice.Proof.FAILED_AT + 4).equals(stuck.outcome()), "a failed step is named in the outcome: " + stuck.outcome());
        t((ai.ingobia.voice.Proof.FAILED_AT + 2).equals(vaultLocked.outcome()), "a locked vault is a failure at that step: " + vaultLocked.outcome());
        System.out.println(bad == 0 ? "RUN: PASS" : "RUN: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
