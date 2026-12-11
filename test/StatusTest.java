import ai.ingobia.voice.Action;
import ai.ingobia.voice.Actions;
import ai.ingobia.voice.Brain;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

import java.util.ArrayList;
import java.util.List;

/** A status is a status and a message is a message: the two paths must never swap. */
public class StatusTest {
    static int bad = 0;
    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }
    public static void main(String[] a) {
        Command st = CommandParser.parse("انشر حالة صلي على النبي");
        t(st.type == Command.WA_STATUS, "parser: «انشر حالة …» is the status command, not a message");
        t("صلي على النبي".equals(st.text), "parser: the status text is kept whole -> " + st.text);
        t(CommandParser.parse("انشر ستوري صلي على النبي").type == Command.WA_STATUS, "parser: «انشر ستوري» is a status too");
        Command msg = CommandParser.parse("ابعت لمحمود صلي على النبي");
        t(msg.type == Command.WA_MESSAGE, "parser: «ابعت لـ…» stays a message");
        t(!"".equals(msg.target), "parser: a message always names a contact from his contacts");

        List<String> args = new ArrayList<String>();
        args.add("صلي على النبي");
        Command viaBrain = Actions.toCommand(new Action(Action.STATUS, "", args), "", "");
        t(viaBrain.type == Command.WA_STATUS, "brain: the STATUS action becomes the status command");
        List<String> m2 = new ArrayList<String>();
        m2.add("انا في الطريق");
        Command brainMsg = Actions.toCommand(new Action(Action.SEND, "محمود", m2), "محمود", "0100");
        t(brainMsg.type == Command.WA_MESSAGE, "brain: the SEND action becomes the message command");
        t(brainMsg.type != Command.WA_STATUS, "brain: a send never becomes a status");

        Brain.Proposal p = Brain.parsePlan("{\"verb\":\"STATUS\",\"args\":[\"\u0635\u0644\u064a \u0639\u0644\u0649 \u0627\u0644\u0646\u0628\u064a\"]}");
        t(p.ok && Action.STATUS.equals(p.action.verb), "brain: a STATUS proposal is accepted");
        // local-first: a complete local command needs no model, a free-text one does
        t(CommandParser.parse("اتصل على محمود").type == Command.CALL, "local first: a complete call is understood locally");
        t(CommandParser.parse("انشر حالة").type == Command.WA_STATUS, "local first: a status with no text parses as a status");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
