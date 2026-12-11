import ai.ingobia.voice.Explorer;
import ai.ingobia.voice.SafetyGate;

import java.util.ArrayList;
import java.util.List;

/** The walker's decisions: it presses only what the gate allows, and every stop says why. */
public class ExplorerTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    static SafetyGate.Node tab(String label, int group) {
        SafetyGate.Node n = new SafetyGate.Node().clickable("com.x:id/tab" + group, label, "");
        n.navScore = 100;
        n.groupIndex = group;
        return n;
    }

    static Explorer.State state(long now) {
        Explorer.State s = new Explorer.State();
        s.startedAt = now;
        return s;
    }

    static Explorer.Frame frame(String sig, SafetyGate.Node... nodes) {
        List<SafetyGate.Node> list = new ArrayList<SafetyGate.Node>();
        for (int i = 0; i < nodes.length; i++) list.add(nodes[i]);
        return new Explorer.Frame("com.x", sig, list);
    }

    public static void main(String[] a) {
        long now = 5000000L;

        // ---- the two lines he reads ----
        eq("the start line names the app", Explorer.startLine("فيسبوك"), "بتعلم «فيسبوك» — أول مرة بس");
        eq("the finish line counts the taps", Explorer.finishLine(3, true), "خلصت التعلم: ٣ ضغطة ووصلت");
        eq("a finish that found nothing says so", Explorer.finishLine(2, false), "خلصت التعلم: ٢ ضغطة ومش لاقي المكان");

        // ---- the happy path: a destination on the screen is pressed ----
        Explorer.State s = state(now);
        Explorer.Decision d = Explorer.next(s, frame("sig1", tab("بحث", 1), tab("الرئيسية", 0)), "search", "com.x", false, now);
        ok("it presses", d.pressing());
        eq("and it is the search tab", d.node == null ? "" : d.node.label, "بحث");
        eq("the code says why", d.code_en, "PRESS_DESTINATION");

        // ---- no destination: one safe step, in a fixed order (bottom group first) ----
        Explorer.Decision step = Explorer.next(state(now), frame("sig1", tab("رجوع", -1), tab("الرئيسية", 2)), "profile", "com.x", false, now);
        ok("it takes a safe step", step.pressing());
        eq("bottom group before a plain label", step.node == null ? "" : step.node.label, "الرئيسية");
        eq("the code says it is a step", step.code_en, "PRESS_STEP");

        // ---- and it never presses anything the gate refuses ----
        SafetyGate.Node edit = tab("بحث", 0); edit.editable = true;
        SafetyGate.Node send = tab("إرسال", 1);
        SafetyGate.Node unknown = tab("الأصدقاء", 2);
        Explorer.Decision refuseAll = Explorer.next(state(now), frame("sig2", edit, send, unknown), "profile", "com.x", false, now);
        eq("a screen of dangerous nodes stops the walk", refuseAll.code_en, "NO_SAFE_NODE");
        ok("and it presses nothing", !refuseAll.pressing());
        ok("with a sentence", refuseAll.say.contains("مفيش زرار آمن"));

        // ---- hard stops ----
        eq("a different app in front", Explorer.next(state(now), frame("s", tab("بحث", 0)), "search", "com.other", false, now).code_en, "WRONG_PACKAGE");
        eq("a system window", Explorer.next(state(now), frame("s", tab("بحث", 0)), "search", "com.x", true, now).code_en, "SYSTEM_WINDOW");
        eq("no screen", Explorer.next(state(now), null, "search", "com.x", false, now).code_en, "NO_SCREEN");

        // ---- the budget ----
        Explorer.State spent = state(now);
        spent.taps = 8;
        eq("the tap budget stops it", Explorer.next(spent, frame("s3", tab("بحث", 0)), "search", "com.x", false, now).code_en, "BUDGET");
        Explorer.State slow = state(now);
        eq("the time budget stops it", Explorer.next(slow, frame("s4", tab("بحث", 0)), "search", "com.x", false, now + 60000).code_en, "BUDGET");
        Explorer.State deep = state(now);
        deep.depth = 3;
        eq("the depth limit stops it", Explorer.next(deep, frame("s5", tab("بحث", 0)), "search", "com.x", false, now).code_en, "BUDGET");

        // ---- going back to a screen it has been on ----
        Explorer.State walked = state(now);
        walked.taps = 1;
        walked.visited.add("sig6");
        eq("returning to a known screen stops it", Explorer.next(walked, frame("sig6", tab("بحث", 0)), "search", "com.x", false, now).code_en, "REVISITED");

        // ---- an ambiguous screen is asked about, not guessed ----
        SafetyGate.Node a1 = tab("", -1); a1.id = ""; a1.desc = "بحث";
        SafetyGate.Node a2 = tab("", -1); a2.id = ""; a2.desc = "بحث";
        Explorer.Decision amb = Explorer.next(state(now), frame("sig7", a1, a2), "search", "com.x", false, now);
        eq("two identical candidates stop the walk", amb.code_en, "AMBIGUOUS");
        ok("with the sentence about not being able to tell", amb.say.contains("مش قادر أحدد"));

        // ---- a destination the gate refuses is a stop, not a second guess ----
        SafetyGate.Node tricky = tab("بحث", 0);
        tricky.inForm = true;
        Explorer.Decision gated = Explorer.next(state(now), frame("sig8", tricky), "search", "com.x", false, now);
        ok("a gated destination is a stop", !gated.pressing());
        ok("and it names the gate's reason", gated.code_en.startsWith("GATE_"));

        System.out.println("ExplorerTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
