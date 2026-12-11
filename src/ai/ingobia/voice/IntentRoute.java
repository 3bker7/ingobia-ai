package ai.ingobia.voice;

/**
 * Where the local intent model sits: after CommandParser, never before it. The parser is exact and keeps
 * its authority; the model is only asked when the parser says it does not understand. What it returns is an
 * ordinary Command, so it goes through the same confirmation gate, the same contact resolution and the same
 * executor as anything else. It can propose an intent; it cannot authorise an action.
 */
public final class IntentRoute {

    private IntentRoute() { }

    /** The command the model's intent implies for this sentence, or null when it implies nothing safe. */
    public static Command from(String intent, String said) {
        if (intent == null || said == null) return null;
        Command c = new Command();
        c.raw = said;
        if ("TORCH".equals(intent)) {
            String cap = Utilities.capability(said);
            if (cap.length() == 0) return null;
            c.type = Command.OPEN_APP;
            c.target = cap;             // a capability, handled by Utilities at execution time
            return c;
        }
        if ("OPEN".equals(intent)) {
            String cap = Utilities.capability(said);
            if (cap.length() > 0) { c.type = Command.OPEN_APP; c.target = cap; return c; }
            c.type = Command.OPEN_APP;
            c.target = said.trim();
            return c;
        }
        if ("STATUS".equals(intent)) { c.type = Command.WA_STATUS; c.text = said.trim(); return c; }
        // the resolver wants the name, not the whole sentence: the parser already knows how to pull it out
        if ("CALL".equals(intent)) { c.type = Command.CALL; c.target = name(said); return c; }
        if ("SEND".equals(intent)) { c.type = Command.WA_MESSAGE; c.target = name(said); c.text = ""; return c; }
        if ("SEARCH".equals(intent)) { c.type = Command.SEARCH_IN; c.target = said.trim(); c.text = ""; return c; }
        // CALC, ALARM, TIMER, REMIND, NOTE and CALENDAR are answered by Assist, not by a Command type.
        return null;
    }

    /** The name inside the sentence: what the parser extracts when it can, else the cleaned sentence. */
    static String name(String said) {
        try {
            Command parsed = CommandParser.parse(said);
            if ((parsed.type == Command.CALL || parsed.type == Command.WA_MESSAGE
                    || parsed.type == Command.DIAL) && parsed.target != null && parsed.target.trim().length() > 0) {
                return parsed.target.trim();
            }
        } catch (Throwable ignored) { }
        return NameSlot.clean(said);
    }

    /** The model's own name for a command that just worked, so learning speaks one language. */
    public static String intentFor(Command c) {
        if (c == null) return "";
        switch (c.type) {
            case Command.CALL:
            case Command.DIAL: return "CALL";
            case Command.OPEN_APP: return "OPEN";
            case Command.WA_STATUS: return "STATUS";
            case Command.WA_MESSAGE: return "SEND";
            case Command.SEARCH_IN: return "SEARCH";
            default: return "";
        }
    }

    /** True when the model's intent is one this route can turn into a command today. */
    public static boolean routable(String intent) {
        return from(intent, "اتصل على محمود") != null;
    }
}
