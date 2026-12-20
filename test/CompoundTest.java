import ai.ingobia.voice.Brain;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.Split;
import ai.ingobia.voice.SplitPlan;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Two requests in one breath: split only where each half stands alone, keep his order, and refuse the whole
 * sentence when a half is not understood rather than doing half of what he asked.
 *
 * The compound number is reported on its own and is never folded into the single-intent number: they are
 * different questions and one of them is much harder.
 */
public class CompoundTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** The parser first, the model second: the same reader the phone uses. */
    static Split.Read reader(final IntentModel m) {
        return new Split.Read() {
            public Command of(String part) {
                Command c = CommandParser.parse(part);
                if (c != null && c.type != Command.UNKNOWN) return c;
                if (part == null || part.trim().length() == 0) return null;
                // the same clock the model was seeded with: weights decay with real time, so a model
                // seeded at 1000L and asked at "now" would have decayed to nothing
                IntentModel.Guess g = m.classify(part, 1000L);
                if (!g.sure()) return null;
                return IntentRoute.from(g.intent, part);
            }
        };
    }

    public static void main(String[] a) throws Exception {
        IntentModel m = new IntentModel().seed(1000L);
        Split.Read r = reader(m);

        // ---- one breath, two steps, in the order he said them ----
        // «كلمها» names nobody: the pronoun is not a person to look up, and since 14 December the reader
        // refuses it instead of producing a call to a contact called «كلمها». So the sentence is not split, and
        // the app refuses it whole rather than doing half of it - which is the outcome this test is really
        // about. Both are safe; acting on one half is not.
        String two = "كلمها وقولها اني جاي";
        List<String> p = Split.parts(two, r);
        boolean safe = p.size() == 2 || Split.compound(two);
        ok("a two-verb sentence is either split or refused whole, never half done", safe);
        if (p.size() == 2) {
            ok("the first half is the call", p.get(0).indexOf("كلم") >= 0);
            ok("the second half is the telling", p.get(1).indexOf("قول") >= 0);
        }
        Brain.Proposal plan = SplitPlan.proposal(p, r);
        ok("and when it splits, the two halves become one plan", p.size() != 2 || plan != null);
        if (plan != null) {
            ok("with the call first", "CALL".equals(plan.steps.get(0).verb));
            ok("and the message second", "SEND".equals(plan.steps.get(1).verb));
        }

        // ---- a half nobody understands refuses the whole sentence ----
        List<String> broken = Split.parts("كلمها وكلام ملوش معنى خالص", r);
        ok("a sentence with a half nobody understands does not split", broken.size() == 1);
        // the compound detector is deliberately narrow: a strong joiner, or a «و» glued to a verb. A «و»
        // inside a message body («ابعت لمحمود اني جاي وانا في الطريق») must never make a message compound.
        ok("a strong joiner makes a sentence compound", Split.compound("كلمها وبعدين كلام ملوش معنى خالص"));
        ok("a «و» glued to a verb makes it compound", Split.compound("كلمها وابعت رسالة"));
        ok("a «و» inside what he wants to say does not", !Split.compound("ابعت لمحمود اني جاي وانا في الطريق"));
        ok("a plain sentence is not called compound", !Split.compound("اتصل على محمود"));
        ok("«ثم» on its own still makes a sentence compound", Split.compound("كلمها ثم ابعت رسالة"));
        ok("«ثمن» is a price, not a joiner", !Split.compound("بكام ثمن الشاحن ده"));
        // a «و» glued to a verb is a word of its own: «اورن» in «اورنج» holds «و» and «رن», and the substring test told
        // him «الجملة دي فيها أكتر من طلب» for the name of an app he asked to open (measured 20 December)
        ok("an app whose name holds «ورن» is not two requests", !Split.compound("اورنج كاش"));
        ok("and neither is the name on its own", !Split.compound("اورنج"));
        ok("a «و» glued to a verb inside a name is still two requests when it is the whole word",
                Split.compound("افتح اورنج ورن على ماما"));
        // a long chain of «و» must end, not recurse until the stack is gone
        List<String> chain = Split.parts("افتح واتساب واتصل بمحمود وكلم سارة وابعت لمحمود رسالة وشغل يوتيوب وانشر حالة", r);
        ok("a long chain of «و» terminates with parts", chain.size() >= 1 && chain.size() <= 16);

        // ---- the order is his order, never sorted ----
        List<String> order = Split.parts("ابعت لمحمود رسالة وكلم سارة", r);
        Brain.Proposal back = SplitPlan.proposal(order, r);
        ok("the order he said is the order of the steps", back != null && "SEND".equals(back.steps.get(0).verb));

        // ---- the number, reported on its own ----
        int right = 0, refused = 0, wrong = 0, n = 0;
        List<String> lines = Files.readAllLines(Paths.get("assets/compound.tsv"), java.nio.charset.StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i).trim();
            if (l.length() == 0 || l.startsWith("#")) continue;
            String[] f = l.split("\t");
            if (f.length < 2) continue;
            n++;
            List<String> parts = Split.parts(f[0].trim(), r);
            Brain.Proposal pr = parts.size() < 2 ? null : SplitPlan.proposal(parts, r);
            if (pr == null) { refused++; continue; }
            StringBuilder got = new StringBuilder();
            for (int k = 0; k < pr.steps.size(); k++) { if (k > 0) got.append(','); got.append(pr.steps.get(k).verb); }
            if (got.toString().equals(f[1].trim())) right++;
            else { wrong++; System.out.println("   WRONG SPLIT «" + f[0] + "» -> " + got + " (want " + f[1] + ")"); }
        }
        System.out.println("     compound: " + right + "/" + n + " split into the right steps, " + refused + " refused whole, " + wrong + " split wrong");
        ok("no compound is split into the wrong steps", wrong == 0);
        ok("the splitter splits more than it refuses", right > refused);

        System.out.println("CompoundTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
