import ai.ingobia.voice.PageText;
import ai.ingobia.voice.SafetyGate;

import java.util.ArrayList;
import java.util.List;

/**
 * The page's own words, and the check that a claim came from them.
 *
 * <p>A button's label is an action, not a sentence: mixing the two makes the page read like a list of commands
 * and gives a claim a source that was never on the page as text. And what is dropped is marked, because a page
 * whose text was mostly dropped is a page the mind is reading blind.
 */
public class PageTextTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static SafetyGate.Node text(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.label = label;
        return n;
    }

    static SafetyGate.Node button(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("", label, "");
        return n;
    }

    public static void main(String[] a) {
        List<SafetyGate.Node> page = new ArrayList<SafetyGate.Node>();
        page.add(text("الذكاء الاصطناعي"));
        page.add(button("عدّل"));
        page.add(text("هو فرع من علوم الحاسب يبني أنظمة تتعلم من البيانات"));
        page.add(text("هو فرع من علوم الحاسب يبني أنظمة تتعلم من البيانات"));
        page.add(button("شارك"));

        String t1 = PageText.of(page);
        t(t1.contains("الذكاء الاصطناعي"), "the page's own words are there");
        t(t1.contains("تتعلم من البيانات"), "the sentence he would quote is there");
        t(!t1.contains("عدّل") && !t1.contains("شارك"), "button labels are not part of the page text: " + t1);
        t(t1.indexOf("هو فرع") == t1.lastIndexOf("هو فرع"), "a repeated line is kept once");

        t(PageText.has(t1, "تتعلم من البيانات"), "a source that is in the page is found");
        t(!PageText.has(t1, "شارك"), "a button label is not a source");
        t(!PageText.has(t1, ""), "an empty source is not a source");

        // a page with more text than the cap: the cut is marked, not silent
        List<SafetyGate.Node> longPage = new ArrayList<SafetyGate.Node>();
        for (int i = 0; i < 200; i++) longPage.add(text("جملة رقم " + i + " في صفحة طويلة"));
        String cut = PageText.of(longPage, 200);
        t(cut.length() <= 210, "the text is bounded: " + cut.length());
        t(cut.endsWith("…"), "and the cut is marked");

        t(PageText.of(null).length() == 0, "no nodes, no text, no crash");

        System.out.println(bad == 0 ? "PASS PageTextTest" : "FAIL PageTextTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
