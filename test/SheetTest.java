import ai.ingobia.voice.Sheet;

/**
 * A skill sheet is data outside the code, read when it runs; a sheet that cannot be run says why instead of throwing.
 *
 * <p>Ahmed, 16 December: the engine stays fixed and the sheets are data, so a new routine never needs a new build. And
 * a wrong sheet is said, not guessed at.
 */
public class SheetTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static final String GOOD =
            "# مهارة: رفع فاتورة\n"
            + "skill\tرفع فاتورة\n"
            + "app\tcom.example.portal\n"
            + "step\t1\tTAP\tدخول\tviewId:btnLogin\tx:540\ty:1200\twait:1500\n"
            + "step\t2\tTYPE\tخانة السر\tviewId:edPass\tvault:portal-pass\twait:400\n"
            + "step\t3\tREAD\tرقم الفاتورة\tviewId:tvNo\tvar:number\twait:300\n"
            + "success\tنص:تم الحفظ بنجاح\n"
            + "onmiss\tASK\n";

    public static void main(String[] a) {
        Sheet.Read r = Sheet.parse(GOOD);
        t(r.ok(), "a whole sheet is read: " + r.why);
        t("رفع فاتورة".equals(r.name), "the name is the sheet's own: " + r.name);
        t("com.example.portal".equals(r.app), "the app it was recorded on is kept");
        t(r.steps.size() == 3, "three steps: " + r.steps.size());
        t(r.steps.get(0).n == 1 && "TAP".equals(r.steps.get(0).kind), "the first step is a tap");
        t("viewId:btnLogin".equals("viewId:" + r.steps.get(0).viewId), "its identity is kept");
        t(r.steps.get(0).waitMs == 1500, "and how long he waited there");
        t(r.steps.get(0).x == 540 && r.steps.get(0).y == 1200, "and where he pressed, as the last resort");
        t(r.steps.get(1).secret, "the password step is marked secret");
        t("portal-pass".equals(r.steps.get(1).vault), "and it names the vault entry, not the value: " + r.steps.get(1).vault);
        t(!Sheet.parse("skill\tx\napp\ta\nstep\t1\tTYPE\tسر\tviewId:z\tsecret\nsuccess\tنص:تم\n").ok(),
                "a secret step that does not say where the value comes from is refused");
        t(!Sheet.parse("skill\tx\napp\ta\nstep\t1\tTYPE\tسر\tviewId:z\tvalue:1234\nsuccess\tنص:تم\n").ok(),
                "a value written into the sheet is refused: a sheet is not a place for a secret");
        t("number".equals(r.steps.get(2).var), "a read fills the variable it names");
        t(r.success.indexOf("تم الحفظ") > 0, "the success marker is the one recorded: " + r.success);

        // every way a sheet can be wrong is said, and none of them throws
        t(!Sheet.parse("").ok(), "an empty sheet says so");
        t(!Sheet.parse("skill\tx\napp\ta\nstep\t1\tTAP\t\nsuccess\tنص:تم\n").ok(), "a step with nothing to find it by says so");
        t(Sheet.parse("skill\tx\napp\ta\nstep\t1\tTAP\tدوس\nsuccess\tنص:تم\n").ok(), "a step with only the words on the screen is enough");
        t(!Sheet.parse("skill\tx\napp\ta\nstep\t1\tFLY\tدوس\tviewId:z\nsuccess\tنص:تم\n").ok(), "an unknown step kind says so");
        t(!Sheet.parse("skill\tx\napp\ta\nstep\t1\tTAP\tدوس\tviewId:z\n").ok(), "a sheet with no success marker says so");
        t(!Sheet.parse("app\ta\nstep\t1\tTAP\tدوس\tviewId:z\nsuccess\tنص:تم\n").ok(), "a sheet with no name says so");
        t(!Sheet.parse("skill\tx\napp\ta\n").ok(), "a sheet with no steps says so");
        t(Sheet.parse("skill\tx\napp\ta\nwat\t3\nstep\t1\tTAP\tدوس\tviewId:z\nsuccess\tنص:تم\n").why.indexOf("مش معروف") > 0,
                "an unknown line is named, and the rest of the sheet is still read");

        // a wrong sheet never throws, whatever it holds
        String[] junk = {"\t\t\t", "step", "step\tx", "skill", "success", "step\t1\tTAP", "step\t1\tTAP\t\t\t\t\t"};
        for (int i = 0; i < junk.length; i++) {
            Sheet.Read j = Sheet.parse(junk[i]);
            t(j != null && !j.ok(), "junk is a sheet that says why: «" + junk[i] + "»");
        }
        System.out.println(bad == 0 ? "SHEET: PASS" : "SHEET: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
