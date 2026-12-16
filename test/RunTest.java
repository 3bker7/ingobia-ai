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
            + "step\t2\tTYPE\tخانة السر\tviewId:edPass\tsecret\n"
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

        // a password: it waits for him, and the run ends there
        Run secret = new Run();
        secret.done(1);
        secret.waitForHim(2, "ده سر، اكتبه إنت");
        eq("عملت ١، واستنيتك في ٢ لأن ده سر، اكتبه إنت. ماعملتش ٣ و٤ و٥", secret.line(sheet.steps),
                "a secret step waits for him and says so");

        // nothing at all
        Run none = new Run();
        eq("ماعملتش ولا خطوة", none.line(sheet.steps), "a run that did nothing says that");

        // the numbers are the sheet's own, so «وقفت في ٤» means step 4 of the sheet
        List<Integer> left = stuck.notReached(sheet.steps);
        t(left.size() == 1 && left.get(0) == 5, "the step never reached is named by its number: " + left);
        System.out.println(bad == 0 ? "RUN: PASS" : "RUN: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
