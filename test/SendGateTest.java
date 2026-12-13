import ai.ingobia.voice.Action;
import ai.ingobia.voice.Actions;
import ai.ingobia.voice.Plan;
import ai.ingobia.voice.SendGate;

import java.util.Collections;

/**
 * Row 8: the same request must pass the same gate however many people answered to the name.
 *
 * The defect was that a name that fitted one person went to the confirmation screen, and a name that fitted
 * several opened WhatsApp from the list of names, with no screen in between. So the assertions that matter are
 * that a choice and a single match produce the same plan, and that there is no route to a send that is not the
 * confirmation route.
 *
 * What this cannot prove, and does not pretend to: that the activity really opens on a phone. That needs a
 * device. What it proves is the rule the two paths now share, which is the part that was wrong.
 */
public class SendGateTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** The plan the single match path built before this change, kept here as the shape to match. */
    static Plan singleMatch(String name, String number, String text) {
        Plan plan = new Plan();
        Action a = new Action(Action.SEND, number, Collections.singletonList(text));
        plan.add(new Plan.Step(a, name, number, Actions.describe(a, name, number)));
        return plan;
    }

    public static void main(String[] a) {
        String words = "أنا جاي بكره الصبح";
        String name = "محمود عبد الرحمن";
        String number = "+201000000000";

        // ---- the three routes, and only three ----------------------------------------------------------
        ok("words to send go to the confirmation, not to WhatsApp",
                SendGate.route(true, words) == SendGate.CONFIRM);
        ok("nothing to say opens the chat instead, because there is nothing to confirm",
                SendGate.route(true, "") == SendGate.OPEN_CHAT);
        ok("a missing text is the same as empty", SendGate.route(true, null) == SendGate.OPEN_CHAT);
        ok("spaces are not words", SendGate.route(true, "   ") == SendGate.OPEN_CHAT);
        ok("no WhatsApp means nothing happens at all", SendGate.route(false, words) == SendGate.NOTHING);
        ok("no WhatsApp with no words still does nothing", SendGate.route(false, "") == SendGate.NOTHING);
        ok("the three answers are three different answers",
                SendGate.NOTHING != SendGate.OPEN_CHAT && SendGate.OPEN_CHAT != SendGate.CONFIRM
                        && SendGate.NOTHING != SendGate.CONFIRM);

        // ---- a choice ends on the same screen a single match ends on ------------------------------------
        Plan chosen = SendGate.plan(name, number, words);
        Plan direct = singleMatch(name, number, words);
        ok("picking a name and fitting one person build the same plan", chosen.encode().equals(direct.encode()));
        ok("and that plan is one step", chosen.steps.size() == 1 && direct.steps.size() == 1);
        ok("the step is a send", Action.SEND.equals(chosen.steps.get(0).action.verb));
        ok("to the number he picked", number.equals(chosen.steps.get(0).action.target));
        ok("with the words he said", words.equals(chosen.steps.get(0).action.arg(0)));
        ok("naming the person the confirmation screen shows", name.equals(chosen.steps.get(0).name));
        ok("and the sentence on that screen names him too", chosen.steps.get(0).line.indexOf(name) >= 0);
        ok("the sentence carries the words, so he sees what will be sent",
                chosen.steps.get(0).line.indexOf(words) >= 0);

        // a different person is a different plan: the choice is what the screen is about
        Plan other = SendGate.plan("سارة", "+201111111111", words);
        ok("a different contact is a different plan", !other.encode().equals(chosen.encode()));

        // ---- there is no fourth answer ------------------------------------------------------------------
        String[] samples = {words, "تمام", "1234", "أ", "سطر\nجديد", "ب\tتاب", "   ابدأ   "};
        boolean alwaysConfirm = true;
        for (int i = 0; i < samples.length; i++) {
            if (SendGate.route(true, samples[i]) != SendGate.CONFIRM) alwaysConfirm = false;
        }
        ok("every text with words in it takes the confirmation route", alwaysConfirm);

        // the plan survives the round trip the screen uses, so what is confirmed is what runs
        Plan decoded = Plan.decode(chosen.encode());
        ok("the confirmed plan decodes to the same one step", decoded.steps.size() == 1
                && Action.SEND.equals(decoded.steps.get(0).action.verb)
                && number.equals(decoded.steps.get(0).action.target)
                && words.equals(decoded.steps.get(0).action.arg(0))
                && name.equals(decoded.steps.get(0).name));

        // a tab or a newline in what he said must not turn one step into two
        Plan tricky = SendGate.plan(name, number, "سطر\nجديد\tبتاب");
        ok("a newline or a tab in the words does not split the step", tricky.encode().indexOf('\n') < 0);
        ok("and the plan still decodes to one step", Plan.decode(tricky.encode()).steps.size() == 1);

        System.out.println("SendGateTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
