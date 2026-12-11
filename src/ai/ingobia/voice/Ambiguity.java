package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Two ways of hearing the same sentence that would do two different things. When the recogniser offers
 * alternatives, they are compared as commands, not as text: if two of them mean a different recipient or a
 * different verb, that is something to ask about, never a reason to trust the top one.
 *
 * With a single hypothesis (the local engine today) this degrades to exactly the old path: nothing to
 * compare, nothing to ask.
 */
public final class Ambiguity {

    public static final String SAY = "سمعت الجملة دي بأكتر من طريقة، ومش هختار لوحدي — قولها تاني لو سمحت";

    private Ambiguity() { }

    /** The distinct things these commands would do: verb plus who or what they act on. */
    public static List<String> shapes(List<Command> commands) {
        List<String> out = new ArrayList<String>();
        if (commands == null) return out;
        for (int i = 0; i < commands.size(); i++) {
            Command c = commands.get(i);
            if (c == null || c.type == Command.UNKNOWN) continue;
            String shape = c.typeName() + "|" + NameSlot.norm(c.target == null ? "" : c.target);
            if (!out.contains(shape)) out.add(shape);
        }
        return out;
    }

    /** True when the alternatives would do different things, so the app must ask. */
    public static boolean conflicts(List<Command> commands) {
        return shapes(commands).size() > 1;
    }

    /** The two things it heard, for the log, so a conflict is visible afterwards. */
    public static String describe(List<Command> commands) {
        List<String> shapes = shapes(commands);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < shapes.size(); i++) {
            if (sb.length() > 0) sb.append(" / ");
            sb.append(shapes.get(i));
        }
        return sb.toString();
    }
}
