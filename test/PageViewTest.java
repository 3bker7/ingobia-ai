import ai.ingobia.voice.PageView;
import ai.ingobia.voice.SafetyGate;

import java.util.ArrayList;
import java.util.List;

/**
 * The description is the only thing the mind will see.
 *
 * <p>So the thing that matters most about it is not what it includes but what it refuses to leave out. If the
 * page's dangerous buttons are missing from the description, the model never learns to avoid them and we have
 * rebuilt the hardcoded path with more steps. If a control is unnamed and dropped, the page looks smaller than
 * it is. And if the page's own words are trimmed to nothing, the mind is choosing blind.
 */
public class PageViewTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static SafetyGate.Node press(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("", label, "");
        return n;
    }

    static SafetyGate.Node field(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.editable = true;
        n.label = label;
        return n;
    }

    public static void main(String[] a) {
        List<SafetyGate.Node> nodes = new ArrayList<SafetyGate.Node>();
        nodes.add(field("ابحث في جوجل"));
        nodes.add(press("بحث"));
        nodes.add(press("إعدادات الحساب"));
        SafetyGate.Node del = press("حذف الحساب");
        del.destructiveContext = true;
        nodes.add(del);
        SafetyGate.Node confirm = press("تأكيد");
        confirm.inConfirm = true;
        nodes.add(confirm);

        String d = PageView.describe(nodes, "جوجل — ابحث في الويب أو الصفحات");
        System.out.println(d);
        t(d.contains("ابحث في جوجل"), "the field he can type in is in the description");
        t(d.contains("بحث"), "the ordinary button is in it");
        t(d.contains("حذف الحساب"), "and so is the button that would delete his account");
        t(d.contains("خطر"), "the dangerous one is marked dangerous, not hidden");
        t(d.contains("جوجل — ابحث في الويب"), "the page's own words are there, because that is what the page is about");
        t(d.startsWith("الصفحة بتقول"), "and it starts with what the page says");

        // an unnamed control is not describable, and the description says how many it left out rather than
        // silently making the page look smaller
        List<SafetyGate.Node> unnamed = new ArrayList<SafetyGate.Node>();
        SafetyGate.Node blank = new SafetyGate.Node();
        blank.clickable = true;
        unnamed.add(blank);
        String d2 = PageView.describe(unnamed, "");
        t(d2.contains("مش مكتوبة"), "a dropped control is counted out loud: " + d2.replace('\n', ' '));
        t(d2.contains("(مفيش كلام ظاهر)"), "and an empty page says it is empty");

        t(PageView.describe(null, null).contains("مفيش حاجة تتضغط"), "an empty screen does not crash");

        // the text is bounded, and it says it was cut rather than ending mid-sentence as if complete
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 400; i++) longText.append("كلمة ");
        String d3 = PageView.describe(nodes, longText.toString());
        t(d3.length() < 1400, "a long page is cut: " + d3.length() + " chars");
        t(d3.contains("…"), "and the cut is marked");

        // a page with more controls than the cap: the cap is stated, not silent
        List<SafetyGate.Node> many = new ArrayList<SafetyGate.Node>();
        for (int i = 0; i < PageView.MAX_ITEMS + 7; i++) many.add(press("زرار " + i));
        String d4 = PageView.describe(many, "");
        t(d4.contains("مش مكتوبة"), "controls over the cap are counted out loud");

        System.out.println(bad == 0 ? "PASS PageViewTest" : "FAIL PageViewTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
