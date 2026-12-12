import ai.ingobia.voice.Expect;
import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.RouteRun;
import ai.ingobia.voice.Skel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A step the phone plans itself.
 *
 * His rule says the hands are the same whichever brain answers. The local brain has no model to name a view id
 * ahead of time, so its step carries the control the way the screen names it, and the only promise it can make
 * is that the tap moved the phone somewhere. That promise is checked against the screen before the tap as well
 * as after it, which is why the walk now carries the screen it started on.
 *
 * This is the first piece of the local-brain slice: the promise and the format that can carry it. The walk loop
 * that resolves the label through Navigate.next is the next piece, and row 74 says so.
 */
public class LocalPlanTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Skel screen(String id) {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        raws.add(new Skel.Raw("Button", id, 900, 1700, 120, 120, true, false, false, "", "زر"));
        raws.add(new Skel.Raw("Text", "com.example:id/title", 40, 100, 600, 90, false, false, false, "عنوان", ""));
        return Skel.of(raws, 1080, 1920, 60);
    }

    /** One step, the way a local plan is written: index, no target, the promise, his sentence, the label. */
    static String encoded(String promise, String label, String why) {
        return "pkg=com.whatsapp\task=1\n1\t\t\t\t" + promise + "\t" + why + "\t" + label;
    }

    public static void main(String[] args) {
        // --- the promise itself
        Expect changed = Expect.changed();
        ok("a changed promise is checkable", changed.usable());
        ok("and says so in its own line", changed.encode().equals("changed"));
        ok("an empty expectation is still not checkable", !Expect.of("", "", "").usable());

        // --- the format carries it, with the label instead of a view id
        String why = "بندوس على الحالة";
        RoutePlan plan = RoutePlan.decode(encoded("changed", "status", why));
        ok("a label step decodes", plan != null);
        ok("with one step", plan != null && plan.steps.size() == 1);
        ok("the label is what to press", plan != null && plan.steps.get(0).target().equals("status"));
        ok("and it carries no view id", plan != null && plan.steps.get(0).tapId.length() == 0);
        ok("and the promise is the change", plan != null && plan.steps.get(0).expect.changed);
        ok("and his sentence is kept", plan != null && plan.steps.get(0).why.equals(why));

        // --- it survives the round trip the Intent makes
        RoutePlan again = plan == null ? null : RoutePlan.decode(plan.encode());
        ok("the plan survives encode and decode", again != null && again.steps.size() == 1);
        ok("with its label", again != null && again.steps.get(0).target().equals("status"));
        ok("and its promise", again != null && again.steps.get(0).expect.changed);

        // --- a label step cannot also claim an id promise: two answers to one question is refused whole
        ok("a label with an id promise is refused", RoutePlan.decode(encoded("id=com.x:id/a", "status", why)) == null);
        ok("a label with no promise is refused", RoutePlan.decode(encoded("", "status", why)) == null);
        ok("a label with a view id is refused", RoutePlan.decode("pkg=com.whatsapp\task=1\n1\tcom.x:id/a\t\t\tchanged\t" + why + "\tstatus") == null);
        ok("a label with no sentence is refused", RoutePlan.decode(encoded("changed", "status", "")) == null);

        // --- the old shape still reads, so a plan made by the model is untouched
        RoutePlan old = RoutePlan.decode("pkg=com.whatsapp\task=1\n1\tcom.whatsapp:id/send\t\t\tid=com.whatsapp:id/send\tابعت");
        ok("a plan with no label still decodes", old != null && old.steps.size() == 1);
        ok("and its target is the view id", old != null && old.steps.get(0).target().equals("com.whatsapp:id/send"));

        // --- the promise is checked against both screens
        Skel before = screen("com.example:id/a");
        Skel after = screen("com.example:id/b");
        ok("a tap that moved the phone lands", changed.check(before, after).ok);
        Expect.Result still = changed.check(before, screen("com.example:id/a"));
        ok("a tap that moved nothing is a miss", !still.ok);
        ok("and says exactly that, in his words", still.said(1).indexOf("الشاشة ما اتغيرتش") > 0);
        ok("without the screen before the tap it cannot be proved, so it is a miss",
                !changed.check(after).ok);

        // --- and the walk carries the screen it started on
        RouteRun.Out walked = RouteRun.walk(plan, before, Arrays.asList(after));
        ok("the walk accepts a plan whose step moved the phone", walked.ok);
        RouteRun.Out stuck = RouteRun.walk(plan, before, Arrays.asList(screen("com.example:id/a")));
        ok("and stops when the screen did not move", !stuck.ok);
        ok("and does not call that route learnable", !stuck.learnable);
        ok("the walk without the starting screen cannot prove a change",
                !RouteRun.walk(plan, Arrays.asList(after)).ok);

        System.out.println("LocalPlanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
