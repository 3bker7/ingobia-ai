import ai.ingobia.voice.Calc;
import ai.ingobia.voice.RouteExec;
import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.RouteState;
import ai.ingobia.voice.Template;
import ai.ingobia.voice.TemplateWalk;

import android.view.accessibility.AccessibilityNodeInfo;

/**
 * A documented template cannot act: not before the phone walks it, not while it is half walked, and not after a
 * step of it failed. The tap counter is the proof, and the same counter is shown to work on a whole template, so
 * a zero here is a refusal and not a broken harness.
 */
public class TemplateTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** The flow his own sentence names, as the official Arabic help page lists it. */
    static Template whatsapp() {
        return Template.documented(
                "https://faq.whatsapp.com/643144237275579/", Template.HELP_CENTER, "com.whatsapp",
                "افتح الواتس وانشر حالة",
                new String[]{"حالتي", "نص", "إرسال المنشور"},
                new String[]{"افتح الحالات", "اختار نص", "انشر الحالة"});
    }

    /** The screen the phone walks: the labels the document used, and a screen that moves after a press. */
    static final class FakeScreen implements TemplateWalk.Screen {
        final java.util.HashSet<String> there = new java.util.HashSet<String>();
        int presses = 0;
        int refuseAfter = 99;
        boolean moves = true;

        public String find(String label) {
            return there.contains(label) ? "id/" + label : "";
        }

        public boolean press(String label) {
            presses++;
            return presses <= refuseAfter;
        }

        public boolean moved() { return moves; }
    }

    /** The executor's phone: a tree that changes after every tap, so a tap counts as having landed. */
    static final class FakeUi implements RouteExec.Ui {
        int taps = 0;
        int screens = 0;
        boolean moves = true;

        public AccessibilityNodeInfo root() { return node("v" + (moves ? screens : 0)); }
        public int width() { return 1080; }
        public int height() { return 1920; }

        public boolean tap(RoutePlan.Step step) {
            taps++;
            screens++;
            return true;
        }

        public void settle() { }
    }

    static AccessibilityNodeInfo node(String id) {
        AccessibilityNodeInfo n = new AccessibilityNodeInfo();
        n.cls = "android.widget.TextView";
        n.id = "com.whatsapp:id/" + id;
        n.text = "شيء";
        n.bounds.left = 10;
        n.bounds.top = 10;
        n.bounds.right = 200;
        n.bounds.bottom = 90;
        return n;
    }

    /** Exactly what the app's call site does with a template: take its plan, and run it if there is one. */
    static int tapsFrom(Template t, FakeUi ui) {
        RoutePlan plan = t.plan();
        if (plan == null) return 0;
        RouteExec.run(plan, ui);
        return ui.taps;
    }

    public static void main(String[] args) {
        // --- a template with no source, a source kind that is not one of ours, or a package that is not one,
        //     does not exist: nothing is invented to fill the gap
        ok("no source means no template", Template.documented("", Template.HELP_CENTER, "com.whatsapp", "افتح",
                new String[]{"حالتي"}, new String[]{"افتح"}) == null);
        ok("an unknown kind is refused", Template.documented("x", 7, "com.whatsapp", "افتح",
                new String[]{"حالتي"}, new String[]{"افتح"}) == null);
        ok("a package that is not one is refused", Template.documented("x", Template.HELP_CENTER, "whatsapp",
                "افتح", new String[]{"حالتي"}, new String[]{"افتح"}) == null);
        ok("no steps is not a template", Template.documented("x", Template.HELP_CENTER, "com.whatsapp", "افتح",
                new String[0], new String[0]) == null);
        ok("more steps than a plan carries is refused",
                Template.documented("x", Template.HELP_CENTER, "com.whatsapp", "افتح",
                        new String[]{"a", "b", "c", "d", "e", "f", "g", "h", "i"},
                        new String[]{"1", "2", "3", "4", "5", "6", "7", "8", "9"}) == null);
        ok("a step with no sentence for him is refused", Template.documented("x", Template.HELP_CENTER,
                "com.whatsapp", "افتح", new String[]{"حالتي"}, new String[]{""}) == null);

        // --- fresh from the document: a proposal, and a proposal never acts
        Template t = whatsapp();
        ok("the template has three steps", t != null && t.size() == 3);
        ok("nothing is confirmed yet", t.confirmedCount() == 0 && !t.whole());
        ok("a fresh template has no plan", t.plan() == null);
        ok("and nothing to store", !t.storable());
        ok("and it never acts, even with his press", !t.mayAct(true));
        ok("it sits at PROPOSED", t.state() == RouteState.PROPOSED);
        ok("and it says so in his words", t.said().length() > 0);
        ok("a fresh template taps nothing", tapsFrom(t, new FakeUi()) == 0);

        // --- a confirmation without evidence is not a confirmation
        ok("empty evidence is refused", !t.confirmed(0, ""));
        ok("a blank evidence is refused", !t.confirmed(0, "   "));
        ok("and the step is still unconfirmed", t.confirmedCount() == 0 && t.step(0).state() == Template.UNWALKED);

        // --- steps are confirmed in order: the third step of a template nobody walked is a claim about a
        //     screen nobody looked at
        ok("a later step cannot be confirmed first", !t.confirmed(2, "id/x"));
        ok("an index that is not a step is refused", !t.confirmed(9, "id/x") && !t.confirmed(-1, "id/x"));

        // --- half walked: two of three
        t.confirmed(0, "id/حالتي");
        t.confirmed(1, "id/نص");
        ok("two steps are confirmed", t.confirmedCount() == 2);
        ok("a half walked template is not whole", !t.whole());
        ok("a half walked template has no plan", t.plan() == null);
        ok("a half walked template is not stored", !t.storable());
        ok("a half walked template never acts, even with his press", !t.mayAct(true));
        ok("and it still taps nothing", tapsFrom(t, new FakeUi()) == 0);
        ok("the next step to walk is the third", t.nextToWalk() == 2);

        // --- the same template walked whole is a route, and the counter proves the harness sees taps
        Template whole = whatsapp();
        FakeScreen screen = new FakeScreen();
        screen.there.add("حالتي");
        screen.there.add("نص");
        screen.there.add("إرسال المنشور");
        TemplateWalk.Out walked = TemplateWalk.walk(whole, screen);
        ok("the walk confirmed every step", walked.whole && walked.stoppedAt == 0 && walked.learnable);
        ok("it pressed three times", screen.presses == 3);
        ok("the template is whole", whole.whole() && whole.storable());
        ok("it sits at OBSERVED", whole.state() == RouteState.OBSERVED);
        ok("a whole template still needs his press", !whole.mayAct(false));
        ok("and acts only with it", whole.mayAct(true));
        RoutePlan plan = whole.plan();
        ok("a whole template has a plan", plan != null && plan.steps.size() == 3);
        ok("the plan names controls, not view ids",
                plan != null && plan.steps.get(0).target().equals("حالتي") && plan.steps.get(0).tapId.length() == 0);
        FakeUi ui = new FakeUi();
        ok("the executor runs it", RouteExec.run(plan, ui).ok && ui.taps == 3);

        // --- the executor is not a rubber stamp: a screen that never moves stops the first step
        FakeUi still = new FakeUi();
        still.moves = false;
        ai.ingobia.voice.RouteRun.Out stillOut = RouteExec.run(plan, still);
        ok("a screen that does not move stops the run", !stillOut.ok && stillOut.stoppedAt == 1);
        ok("and it stopped after one tap", still.taps == 1);

        // --- a step the phone cannot find throws the template away whole
        Template missing = whatsapp();
        FakeScreen half = new FakeScreen();
        half.there.add("حالتي");
        half.there.add("نص");
        TemplateWalk.Out stopped = TemplateWalk.walk(missing, half);
        ok("the walk stopped at the third step", !stopped.whole && stopped.stoppedAt == 3);
        ok("nothing was learned from it", !stopped.learnable);
        ok("the template is thrown away", missing.discarded());
        ok("it is not whole", !missing.whole());
        ok("it has no plan", missing.plan() == null);
        ok("it is not stored", !missing.storable());
        ok("it never acts", !missing.mayAct(true));
        ok("it taps nothing", tapsFrom(missing, new FakeUi()) == 0);
        ok("the two steps it did confirm are not a route either", missing.confirmedCount() == 2);
        ok("a thrown away template cannot be confirmed afterwards", !missing.confirmed(2, "id/إرسال المنشور"));
        ok("and it stays without a plan", missing.plan() == null);
        ok("walking it again does not revive it", !TemplateWalk.walk(missing, screen).whole);

        // --- a press he did not make is a stop, not a retry
        Template unpressed = whatsapp();
        FakeScreen refuses = new FakeScreen();
        refuses.there.add("حالتي");
        refuses.there.add("نص");
        refuses.there.add("إرسال المنشور");
        refuses.refuseAfter = 0;
        TemplateWalk.Out noPress = TemplateWalk.walk(unpressed, refuses);
        ok("no press is a stop at the first step", !noPress.whole && noPress.stoppedAt == 1);
        ok("and the template is thrown away", unpressed.discarded() && unpressed.plan() == null);

        // --- a press that moved nothing is a stop: a step nobody can see land is not confirmed
        Template unmoved = whatsapp();
        FakeScreen frozen = new FakeScreen();
        frozen.there.add("حالتي");
        frozen.there.add("نص");
        frozen.there.add("إرسال المنشور");
        frozen.moves = false;
        TemplateWalk.Out noMove = TemplateWalk.walk(unmoved, frozen);
        ok("a screen that does not move stops the walk", !noMove.whole && noMove.stoppedAt == 1);
        ok("and nothing is confirmed from it", unmoved.confirmedCount() == 0 && !unmoved.storable());

        // --- a tutorial for another version: a hypothesis with no walk behind it, and no plan
        Template video = Template.documented("https://www.youtube.com/watch?v=example", Template.TUTORIAL_VIDEO,
                "com.whatsapp", "ابعت رسالة", new String[]{"دردشة", "إرسال"},
                new String[]{"افتح الدردشة", "ابعت"});
        ok("a video is a template like any other", video != null && !video.whole());
        ok("and it has no plan either", video.plan() == null && tapsFrom(video, new FakeUi()) == 0);

        // --- the walk's sentence names the step in his words, in Arabic digits
        ok("the stop names the step", stopped.said.indexOf(Calc.toArabicDigits("3")) >= 0);

        System.out.println("TemplateTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) {
            System.out.println("FAILED " + fail);
            System.exit(1);
        }
    }
}
