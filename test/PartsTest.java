import ai.ingobia.voice.Action;
import ai.ingobia.voice.Brain;
import ai.ingobia.voice.LogMask;
import ai.ingobia.voice.Split;
import ai.ingobia.voice.SplitPlan;

import java.util.ArrayList;
import java.util.List;

/** A compound sentence becomes one plan with one confirmation, and the copied log loses the body. */
public class PartsTest {
    static int bad = 0;
    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }
    public static void main(String[] a) {
        String two = "اتصل على محمود وانشر حالة صلي على النبي";
        List<String> parts = Split.parts(two);
        t(parts.size() == 2, "plan: two commands in one sentence -> " + parts);
        Brain.Proposal p = SplitPlan.proposal(parts);
        t(p != null, "plan: a proposal exists for two known commands");
        t(p != null && p.steps.size() == 2, "plan: one step per command, not two screens");
        t(p != null && Action.CALL.equals(p.steps.get(0).verb), "plan: the first step is the call, in order");
        t(p != null && Action.STATUS.equals(p.steps.get(1).verb), "plan: the second step is the status, after it");

        List<String> one = new ArrayList<String>();
        one.add("اتصل على محمود");
        t(SplitPlan.proposal(one) == null, "plan: one part is not a plan, it stays one command");

        List<String> junk = new ArrayList<String>();
        junk.add("اتصل على محمود");
        junk.add("ادخل على صفحتي الشخصية");
        t(SplitPlan.proposal(junk) == null, "plan: a part the app cannot do never becomes a step");

        // the log he forwards keeps the shape and loses the words he dictated
        String heard = "الصوت سمع: افتح واتساب وابعت رسالة لمحمود بتقول فيها صلي على النبي";
        String masked = LogMask.mask(heard);
        t(!masked.contains("صلي على النبي"), "log: the dictated body is not in the copied log -> " + masked);
        t(masked.contains("ابعت") && masked.endsWith("…"), "log: the command shape survives -> " + masked);
        t(!masked.contains("محمود"), "log: the person is not named in the copied log either -> " + masked);
        t(LogMask.mask("الصوت سمع: افتح واتساب").equals("الصوت سمع: افتح واتساب"),
                "log: a command with no body is copied as it is");
        t(LogMask.mask("النتيجة بعد 300 مللي").equals("النتيجة بعد 300 مللي"),
                "log: a result line is untouched");
        t(LogMask.maskAll("سمعت: انشر حالة صلي على النبي\nتم").indexOf("صلي على النبي") < 0,
                "log: maskAll covers a whole log, not one line");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
