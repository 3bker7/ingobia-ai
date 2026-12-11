import ai.ingobia.voice.Action;
import ai.ingobia.voice.Brain;
import ai.ingobia.voice.Diagnostics;

import java.util.ArrayList;
import java.util.List;

/** The model's answer as data: what is accepted, what is refused, and what always waits for a button. */
public class BrainTest {
    static int bad = 0;
    static void ok(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        Diagnostics.clear();
        Brain.Proposal call = Brain.parse("{\"verb\":\"CALL\",\"target\":\"محمود\",\"args\":[]}");
        ok(call.ok && Action.CALL.equals(call.action.verb), "parse: a call proposal is accepted");
        ok("محمود".equals(call.action.target), "parse: the name is kept");
        ok(call.needsConfirm, "confirm: a call always waits for the button");

        Brain.Proposal open = Brain.parse("{\"verb\":\"open\",\"target\":\"فيسبوك لايت\",\"args\":[]}");
        ok(open.ok && Action.OPEN.equals(open.action.verb), "parse: lowercase verb accepted and upper-cased");
        ok(!open.needsConfirm, "confirm: opening an app needs no button");

        Brain.Proposal status = Brain.parse("{\"verb\":\"STATUS\",\"target\":\"whatsapp\",\"args\":[\"صلي على النبي\"]}");
        ok(status.ok && "صلي على النبي".equals(status.action.arg(0)), "parse: status text kept");
        ok(status.needsConfirm, "confirm: posting a status waits for the button");

        Brain.Proposal send = Brain.parse("{\"verb\":\"SEND\",\"target\":\"ماما\",\"args\":[\"جاي\"]}");
        ok(send.ok && send.needsConfirm, "confirm: sending a message waits for the button");

        // no execution path exists for a post yet, so the verb is not accepted at all
        Brain.Proposal post = Brain.parse("{\"verb\":\"PUBLISH_POST\",\"target\":\"facebook\",\"args\":[\"بوست\"]}");
        ok(!post.ok, "refuse: a post is refused until it has a path -> " + post.why);

        Brain.Proposal bad1 = Brain.parse("{\"verb\":\"DELETE_ALL\",\"target\":\"x\"}");
        ok(!bad1.ok && bad1.why.length() > 0, "refuse: an unknown verb is refused with a reason -> " + bad1.why);
        Brain.Proposal bad2 = Brain.parse("{\"verb\":\"OPEN\"}");
        ok(!bad2.ok, "refuse: opening with no target");
        Brain.Proposal bad3 = Brain.parse("{\"verb\":\"STATUS\",\"target\":\"whatsapp\"}");
        ok(!bad3.ok, "refuse: a status with no words");
        Brain.Proposal bad4 = Brain.parse("سأفتح واتساب");
        ok(!bad4.ok, "refuse: prose instead of JSON");
        Brain.Proposal bad5 = Brain.parse("");
        ok(!bad5.ok, "refuse: an empty answer");
        Brain.Proposal ask = Brain.parse("{\"verb\":\"ASK\",\"question\":\"تقصد مين؟\"}");
        ok(ask.ok && Action.ASK.equals(ask.action.verb) && ask.needsConfirm, "ask: the model may say it does not know");
        ok("تقصد مين؟".equals(ask.action.target), "ask: its question is kept for the screen -> " + ask.action.target);

        // prose around the object is tolerated, because small models like to explain themselves
        Brain.Proposal wrapped = Brain.parse("تمام، الأمر: {\"verb\":\"CALL\",\"target\":\"سارة\"} شكرًا");
        ok(wrapped.ok && "سارة".equals(wrapped.action.target), "parse: an object inside prose is still read");

        ok(!Brain.allowed("CALL") == false, "allowed: CALL is allowed");
        ok(!Brain.allowed("TRANSFER_MONEY"), "allowed: anything else is not");

        List<String> apps = new ArrayList<String>();
        apps.add("واتساب");
        apps.add("فيسبوك");
        String prompt = Brain.prompt(apps, "افتح واتساب");
        ok(prompt.contains("JSON") && prompt.contains("واتساب") && prompt.contains("افتح واتساب"), "prompt: asks for JSON, lists apps, keeps his words");

        // one utterance, one action: a list keeps the first and drops the rest
        Brain.Proposal list = Brain.parse("[{\"verb\":\"CALL\",\"target\":\"محمود\"},{\"verb\":\"OPEN\",\"target\":\"فيسبوك\"}]");
        ok(list.ok && Action.CALL.equals(list.action.verb), "list: the first action is taken and the rest dropped");

        // what the confirmation screen says, in Arabic, with the exact name and text
        List<String> args = new ArrayList<String>();
        args.add("صلي على النبي");
        ok(ai.ingobia.voice.Actions.describe(new Action(Action.STATUS, "whatsapp", args), "", "").contains("صلي على النبي"),
                "screen: a status shows the exact words");
        ok(ai.ingobia.voice.Actions.describe(new Action(Action.CALL, "محمود", null), "محمود", "0100").contains("0100"),
                "screen: a call shows the name and number");
        ok(ai.ingobia.voice.Actions.describe(new Action(Action.OPEN, "com.facebook.lite", null), "فيسبوك لايت", "").contains("فيسبوك لايت"),
                "screen: an app shows its own name");
        String sendLine = ai.ingobia.voice.Actions.describe(new Action(Action.SEND, "ماما", args), "ماما", "");
        ok(sendLine.contains("هفتح واتساب") && sendLine.contains("وانت اللي هتدوس إرسال"),
                "screen: sending says it opens WhatsApp and he still sends -> " + sendLine);
        ok(ai.ingobia.voice.Actions.toCommand(new Action(Action.CALL, "محمود", null), "محمود", "0100").type == 1,
                "command: a call becomes the call command the app already runs");

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
