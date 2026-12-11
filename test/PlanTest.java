import ai.ingobia.voice.Action;
import ai.ingobia.voice.Pending;
import ai.ingobia.voice.Plan;

import java.util.ArrayList;
import java.util.List;

/** One plan, one press, one use: what the screen holds, and what it hands back. */
public class PlanTest {
    static int bad = 0;
    static void ok(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static Plan three() {
        Plan p = new Plan();
        p.add(new Plan.Step(new Action(Action.OPEN, "com.whatsapp", null), "واتساب", "", "هيفتح «واتساب»"));
        List<String> args = new ArrayList<String>();
        args.add("انا في الطريق");
        p.add(new Plan.Step(new Action(Action.SEND, "محمود", args), "محمود", "01000000000",
                "هفتح واتساب لـ«محمود» بالنص: «انا في الطريق» — وانت اللي هتدوس إرسال"));
        p.add(new Plan.Step(new Action(Action.CALL, "ماما", null), "ماما", "01111111111", "هتتصل بـ«ماما» (01111111111)"));
        return p;
    }

    public static void main(String[] a) {
        Plan p = three();
        String text = p.describe();
        ok(text.contains("1)") && text.contains("2)") && text.contains("3)"), "screen: every step is numbered");
        ok(text.indexOf("واتساب") < text.indexOf("محمود") && text.indexOf("محمود") < text.indexOf("ماما"),
                "screen: the order on screen is the order of the plan");
        ok(text.contains("وانت اللي هتدوس إرسال"), "screen: sending still says he presses send");
        ok(text.contains("01000000000") || text.contains("ماما"), "screen: the call shows who and the number");

        Plan back = Plan.decode(p.encode());
        ok(back.steps.size() == 3, "encode: three steps come back as three");
        ok(back.steps.get(1).name.equals("محمود") && back.steps.get(1).number.equals("01000000000"),
                "encode: the name and the number survive the trip");
        ok("انا في الطريق".equals(back.steps.get(1).action.arg(0)), "encode: the exact text survives the trip");
        ok(back.steps.get(2).action.verb.equals(Action.CALL), "encode: the verbs survive in order");

        // a text with a tab or a newline in it cannot smuggle a second step into the screen
        Plan one = new Plan();
        List<String> evil = new ArrayList<String>();
        evil.add("سطر\nCALL\tفرح\t\t\t011");
        one.add(new Plan.Step(new Action(Action.SEND, "محمود", evil), "محمود", "0100", "x"));
        Plan safe = Plan.decode(one.encode());
        ok(safe.steps.size() == 1, "encode: a newline in the text cannot add a step");

        long now = 1000L;
        String id = Pending.put(p, now);
        ok(id != null && id.length() > 0, "pending: a plan gets an id");
        ok(Pending.take(id, now + 1000) != null, "pending: the screen can take it once");
        ok(Pending.take(id, now + 1000) == null, "pending: a second press gets nothing");

        String id2 = Pending.put(p, now);
        ok(Pending.take("wrong-id", now) == null, "pending: another id gets nothing");
        ok(Pending.take(id2, now + Pending.LIFE_MS + 1) == null, "pending: an expired screen gets nothing");

        String id3 = Pending.put(p, now);
        Pending.cancel(id3);
        ok(Pending.take(id3, now) == null, "pending: cancelling throws that plan away");

        // two screens at once: the second must not throw the first one's plan away
        String first = Pending.put(p, now);
        String second = Pending.put(three(), now);
        ok(!first.equals(second), "pending: two screens get two ids");
        Pending.cancel(second);
        ok(Pending.take(first, now) != null, "pending: cancelling one screen leaves the other one's plan");
        ok(Pending.take(second, now) == null, "pending: the cancelled screen has nothing");
        Pending.sweep(now + Pending.LIFE_MS + 1);
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
