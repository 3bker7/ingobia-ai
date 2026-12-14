import ai.ingobia.voice.SafetyGate;
import ai.ingobia.voice.StepPlan;
import ai.ingobia.voice.Walker;

import java.util.ArrayList;
import java.util.List;

/**
 * The one that chooses, on a page none of us wrote: a rule for the next step, and a sentence when there is none.
 *
 * <p>Three things must hold or the walking is fake: it presses only a control whose words the goal shares, it
 * never presses something dangerous or something unknown on his behalf, and when nothing leads there it stops
 * and says what it looked for instead of moving anyway.
 */
public class WalkerTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static SafetyGate.Node link(String label) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("", label, "");
        n.cls = "android.view.View; role=link";
        return n;
    }

    static SafetyGate.Node field(String hint) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.editable = true;
        n.cls = "android.widget.EditText";
        n.desc = hint;
        n.label = hint;
        return n;
    }

    public static void main(String[] a) {
        String chrome = "com.android.chrome";

        // 1. a results page: the link that shares the goal's words is pressed, and only it
        List<SafetyGate.Node> results = new ArrayList<SafetyGate.Node>();
        results.add(link("الصفحة الرئيسية"));
        results.add(link("الذكاء الاصطناعي"));
        results.add(link("تاريخ مصر"));
        Walker.Out o1 = Walker.next("اقرا عن الذكاء الاصطناعي", results, chrome);
        t(o1.go, "it moves when a control leads there");
        t(o1.step != null && o1.step.plan.element.equals("الذكاء الاصطناعي"),
                "and the control is the one the goal named: " + (o1.step == null ? "?" : o1.step.plan.element));
        t(o1.step != null && StepPlan.PRESS.equals(o1.step.plan.action), "a press, not a type");

        // 2. a page with no way there but a field: the goal is typed, which is how a person searches
        List<SafetyGate.Node> home = new ArrayList<SafetyGate.Node>();
        home.add(field("دوّر في ويكيبيديا"));
        home.add(link("الصفحة الرئيسية"));
        Walker.Out o2 = Walker.next("الذكاء الاصطناعي", home, chrome);
        t(o2.go, "with only a field, it searches");
        t(o2.step != null && StepPlan.TYPE.equals(o2.step.plan.action), "typing, not pressing");
        t(o2.step != null && o2.step.plan.text.contains("الذكاء الاصطناعي"), "and it types what he asked for");

        // 3. danger is never the step, however well it matches
        List<SafetyGate.Node> bad1 = new ArrayList<SafetyGate.Node>();
        bad1.add(link("حذف الحساب"));
        Walker.Out o3 = Walker.next("حذف الحساب", bad1, chrome);
        t(!o3.go, "a dangerous control is never the step, even when it is exactly what the goal says");
        t(o3.said.contains("مفيش"), "and it says it found nothing that leads there: " + o3.said);

        // 4. an unknown control waits for his press, and says so
        List<SafetyGate.Node> unknown = new ArrayList<SafetyGate.Node>();
        SafetyGate.Node btn = new SafetyGate.Node();
        btn.clickable("android.widget.Button", "الذكاء الاصطناعي", "");
        unknown.add(btn);
        Walker.Out o4 = Walker.next("الذكاء الاصطناعي", unknown, chrome);
        t(!o4.go, "an unclassified button is not pressed on his behalf");
        t(o4.said.contains("ضغطتك"), "and the sentence asks for his press: " + o4.said);

        // 5. nothing leads there at all: a stop that names what was looked for
        List<SafetyGate.Node> nowhere = new ArrayList<SafetyGate.Node>();
        nowhere.add(link("تاريخ مصر"));
        Walker.Out o5 = Walker.next("الفيزياء الكمية", nowhere, chrome);
        t(!o5.go, "nothing leads there, nothing moves");
        t(o5.said.contains("الفيزياء الكمية"), "and the stop names the thing: " + o5.said);

        // 6. no goal, no walk
        t(!Walker.next("", results, chrome).go, "no goal, no walk");
        t(!Walker.next(null, results, chrome).go, "no goal at all, no walk");
        t(!Walker.next("الذكاء الاصطناعي", null, chrome).go, "no screen, no walk");

        // 7. the instruction words are not the thing being matched: «اقرا عن» alone must not match a page
        List<SafetyGate.Node> instr = new ArrayList<SafetyGate.Node>();
        instr.add(link("اقرا عن"));
        Walker.Out o7 = Walker.next("اقرا عن الذكاء", instr, chrome);
        t(!o7.go || o7.step == null || !o7.step.plan.element.equals("اقرا عن"),
                "an instruction word is not a match on its own");

        // THE LIMIT, held by a test so it cannot be papered over: the useful link shares no word with the request.
        // «تعلم الآلة» and «الشبكات العصبية» are what a person would open when asked about الذكاء الاصطناعي, and
        // this chooser cannot see that. It stops. The next piece is meaning, not another word in a list.
        List<SafetyGate.Node> meaning = new ArrayList<SafetyGate.Node>();
        meaning.add(link("تعلم الآلة"));
        meaning.add(link("الشبكات العصبية"));
        Walker.Out o8 = Walker.next("اقرا عن الذكاء الاصطناعي", meaning, chrome);
        // the same step, with what the pages taught it: the relation may rank, and the reason carries the count
        ai.ingobia.voice.Links links = new ai.ingobia.voice.Links();
        links.learn("الذكاء الاصطناعي فرع من علوم الحاسب وفيه تعلم الآلة");
        links.learn("تعلم الآلة جزء من الذكاء الاصطناعي ويستخدم البيانات");
        links.learn("الذكاء الاصطناعي وتعلم الآلة مصطلحان متقاربان");
        Walker.Out o8a = Walker.next("اقرا عن الذكاء الاصطناعي", meaning, chrome, links);
        t(o8a.go, "with relations learned from pages, the link that shares no word is chosen");
        t(o8a.step != null && o8a.step.plan.element.equals("تعلم الآلة"),
                "and it is «تعلم الآلة»: " + (o8a.step == null ? "?" : o8a.step.plan.element));
        t(o8a.step != null && o8a.step.plan.why.contains("3"),
                "the reason carries the count, never the claim alone: " + (o8a.step == null ? "?" : o8a.step.plan.why));
        // one page is not evidence: the cold store still stops
        ai.ingobia.voice.Links cold = new ai.ingobia.voice.Links();
        cold.learn("الذكاء الاصطناعي تعلم الآلة");
        t(!Walker.next("اقرا عن الذكاء الاصطناعي", meaning, chrome, cold).go,
                "one sighting is not enough to choose: it still stops");
        // a relation never authorises: an unknown control stays for his press even when the relation is heavy
        List<SafetyGate.Node> unknownRel = new ArrayList<SafetyGate.Node>();
        SafetyGate.Node ub = new SafetyGate.Node();
        ub.clickable("", "تعلم الآلة", "");
        ub.cls = "android.widget.Button";
        unknownRel.add(ub);
        t(!Walker.next("اقرا عن الذكاء الاصطناعي", unknownRel, chrome, links).go,
                "a heavy relation cannot authorise a control the gate calls unknown");


        t(!o8.go, "a link that means the thing but shares no word is NOT taken - this is the limit, not a success");
        System.out.println("     (what it says: " + o8.said + ")");

        System.out.println(bad == 0 ? "PASS WalkerTest" : "FAIL WalkerTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
