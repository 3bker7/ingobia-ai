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
        if ("CALL".equals(intent)) { c.type = Command.CALL; c.target = NameSlot.clean(said); return c; }
        if ("SEND".equals(intent)) { c.type = Command.WA_MESSAGE; c.target = NameSlot.clean(said); c.text = ""; return c; }
        if ("SEARCH".equals(intent)) { c.type = Command.SEARCH_IN; c.target = said.trim(); c.text = ""; return c; }
        // CALC, ALARM, TIMER, REMIND, NOTE and CALENDAR are answered by their own pure handlers, not by a
        // Command type, so they are deliberately not routed here yet rather than half-wired.
        return null;
    }

    /** True when the model's intent is one this route can turn into a command today. */
    public static boolean routable(String intent) {
        return from(intent, "اتصل على محمود") != null;
    }
}
