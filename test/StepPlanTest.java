import ai.ingobia.voice.PageView;
import ai.ingobia.voice.SafetyGate;
import ai.ingobia.voice.StepPlan;

import java.util.ArrayList;
import java.util.List;

/**
 * A step may only be about what is on the page.
 *
 * <p>The two refusals are the whole point. A plan that names a control the page does not have is a plan built
 * from a memory of another screen, and pressing on that memory is how an agent ends up doing something nobody
 * asked for. A plan that names a dangerous control is refused by the gate, and this class cannot overrule it.
 */
public class StepPlanTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static SafetyGate.Node press(String label, int nav) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("", label, "");
        n.navScore = nav;
        return n;
    }

    static SafetyGate.Node field(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.editable = true;
        n.label = label;
        return n;
    }

    public static void main(String[] a) {
        List<SafetyGate.Node> page = new ArrayList<SafetyGate.Node>();
        page.add(field("ابحث في جوجل"));
        page.add(press("بحث", 90));
        page.add(press("حذف الحساب", 90));
        SafetyGate.Node settings = press("إعدادات الحساب", 90);
        settings.destructiveContext = false;
        page.add(settings);

        StepPlan.Out good = StepPlan.type("ابحث في جوجل", "الطقس بكرة", "أكتب اللي هو عايز يدور عليه", page);
        t(good.ok, "typing in a field that is on the page is accepted");
        t(good.said.contains("الطقس بكرة") && good.said.contains("ابحث في جوجل"), "and it says what it will do: " + good.said);

        // a button the gate knows is navigation (R1) is pressed by the loop; anything less certain is not
        SafetyGate.Node known = press("بحث", 90);
        known.navScore = 95;
        List<SafetyGate.Node> knownPage = new ArrayList<SafetyGate.Node>();
        knownPage.add(known);
        StepPlan.Out press = StepPlan.press("بحث", "أدوّر على اللي كتبته", knownPage);
        t(press.ok, "a button the gate knows is navigation (R1) may be pressed by the loop: " + press.said);

        StepPlan.Out invented = StepPlan.press("تسجيل الدخول", "أدخل بحسابي", page);
        t(!invented.ok, "a control that is not on the page is refused: " + invented.said);
        t(invented.said.contains("تسجيل الدخول"), "and the refusal names it, so the mind can correct itself");

        StepPlan.Out danger = StepPlan.press("حذف الحساب", "أخلص من الحساب", page);
        t(!danger.ok, "a dangerous control is refused: " + danger.said);
        t(danger.plan == null, "and no plan comes back to be executed by mistake");

        // an ordinary button on a page nobody has walked is R2: not danger, and not proven safe either. The gate
        // is not widened for it, so the loop stops and the press is his - said in words, not as a silent no.
        StepPlan.Out nav = StepPlan.press("إعدادات الحساب", "أشوف الإعدادات", page);
        t(!nav.ok && nav.said.contains("محتاج ضغطتك"), "an ordinary button on a new page needs his press: " + nav.said);
        t(StepPlan.press("حذف الحساب", "أخلص", page).said.contains("خطر"), "a dangerous one says why it is refused");

        t(!StepPlan.press("بحث", "", page).ok, "a step with no reason is refused");
        t(!StepPlan.type("ابحث في جوجل", "   ", "أكتب", page).ok, "typing nothing is refused");
        t(!StepPlan.press("ابحث في جوجل", "أضغط الخانة", page).ok, "a field is not a thing to press");
        t(!StepPlan.type("بحث", "كلام", "أكتب في الزرار", page).ok, "a button is not a field to type in");

        System.out.println(bad == 0 ? "PASS StepPlanTest" : "FAIL StepPlanTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
