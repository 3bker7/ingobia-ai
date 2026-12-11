package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What the model proposed, as a short list of steps with the words the owner will read for each.
 * One plan, one confirmation screen, and the executor walks it in order. Plain data, encoded as text
 * so it can travel through an Intent without the app needing a serialisable Action.
 */
public final class Plan {

    public static final class Step {
        public final Action action;
        public final String name;     // the contact or app name from his phone
        public final String number;   // the number, when it is a call
        public final String line;     // the Arabic sentence shown on the confirmation screen
        public Step(Action a, String name, String number, String line) {
            this.action = a; this.name = name; this.number = number; this.line = line;
        }
    }

    public final List<Step> steps = new ArrayList<Step>();

    public Plan add(Step s) { if (s != null) steps.add(s); return this; }

    public boolean empty() { return steps.isEmpty(); }

    /** «1) هيفتح «واتساب»\n2) هتتصل بـ«محمود» (01…)» — every step, in order, in Arabic. */
    public String describe() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            if (i > 0) sb.append('\n');
            if (steps.size() > 1) sb.append(i + 1).append(") ");
            sb.append(steps.get(i).line);
        }
        return sb.toString();
    }

    /** One step per line: verb \t target \t arg \t name \t number. Tabs inside a field are removed. */
    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            if (i > 0) sb.append('\n');
            sb.append(s.action.verb).append('\t').append(fix(s.action.target)).append('\t')
              .append(fix(s.action.arg(0))).append('\t').append(fix(s.name)).append('\t')
              .append(fix(s.number));
        }
        return sb.toString();
    }

    public static Plan decode(String text) {
        Plan p = new Plan();
        if (text == null) return p;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            if (f.length < 5) continue;
            List<String> args = new ArrayList<String>();
            if (f[2].length() > 0) args.add(f[2]);
            p.add(new Step(new Action(f[0], f[1], args), f[3], f[4], f[3].length() > 0 ? f[3] : f[1]));
        }
        return p;
    }

    private static String fix(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').trim();
    }
}
