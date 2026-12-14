package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the parts of one spoken sentence into a single plan, so «اتصل على محمود وانشر حالة …» is one
 * screen with two steps in order, not two screens stacked on each other. Only parts the local parser
 * already understands become steps; if any part is not a command the app knows, the sentence stays
 * whole and is handled as one command, exactly as before.
 */
public final class SplitPlan {

    private SplitPlan() { }

    /** One parsed command as a plan step, or null when that command is not something a plan can carry. */
    public static Action action(Command c) {
        if (c == null) return null;
        switch (c.type) {
            case Command.CALL: return one(Action.CALL, c.target, "");
            case Command.OPEN_APP: return one(Action.OPEN, c.target, "");
            case Command.POST: return one(Action.PUBLISH_POST, c.target, c.text == null ? "" : c.text);
            case Command.WA_STATUS: return one(Action.STATUS, "", c.text);
            case Command.WA_MESSAGE: return one(Action.SEND, c.target, c.text);
            case Command.SEARCH_IN: return one(Action.SEARCH, c.target, c.text);
            default: return null; // dial, last call, missed calls, unknown: not steps of a plan
        }
    }

    private static Action one(String verb, String target, String arg) {
        List<String> args = new ArrayList<String>();
        if (arg != null && arg.length() > 0) args.add(arg);
        return new Action(verb, target == null ? "" : target, args);
    }

    /**
     * A plan for every part, or null when the sentence is not a clean split: fewer than two parts, a part
     * the parser does not understand, or a part whose shape a plan cannot carry. Null means the caller
     * handles the sentence as one command, which is the old behaviour and never worse.
     */
    public static Brain.Proposal proposal(List<String> parts) { return proposal(parts, Split.PARSER); }

    public static Brain.Proposal proposal(List<String> parts, Split.Read read) {
        if (parts == null || parts.size() < 2) return null;
        List<Action> steps = new ArrayList<Action>();
        for (int i = 0; i < parts.size(); i++) {
            String part = parts.get(i);
            if (part == null || part.trim().length() == 0) return null;
            Command c = read == null ? CommandParser.parse(part) : read.of(part);
            if (c == null || c.type == Command.UNKNOWN) return null;
            Action a = action(c);
            if (a == null) return null;
            steps.add(a);
        }
        if (steps.size() < 2) return null;
        return new Brain.Proposal(true, steps.get(0), "", true, steps, "");
    }
}
