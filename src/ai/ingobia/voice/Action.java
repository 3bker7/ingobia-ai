package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One thing the owner asked for, as data: the verb, what it acts on, its arguments, and the steps
 * that carry it out. Nothing here touches a phone, so the same object can come from one spoken
 * command today and from a plan of several actions later without rewriting the executor.
 */
public final class Action {

    public static final String CALL = "CALL";
    public static final String OPEN = "OPEN";
    public static final String STATUS = "STATUS";
    public static final String SEND = "SEND";
    public static final String PUBLISH_POST = "PUBLISH_POST";
    public static final String SEARCH = "SEARCH";
    public static final String ASK = "ASK";
    public static final String SAY = "SAY";

    public final String verb;
    public final String target;
    public final List<String> args;
    public final List<String> steps;

    public Action(String verb, String target, List<String> args) {
        this(verb, target, args, null);
    }

    private Action(String verb, String target, List<String> args, List<String> steps) {
        this.verb = verb == null ? "" : verb;
        this.target = target == null ? "" : target;
        this.args = args == null ? new ArrayList<String>() : Collections.unmodifiableList(new ArrayList<String>(args));
        this.steps = steps == null ? new ArrayList<String>() : Collections.unmodifiableList(new ArrayList<String>(steps));
    }

    public String arg(int i) { return i >= 0 && i < args.size() ? args.get(i) : ""; }

    /** The same action with one more step written down, so a failure can name where it stopped. */
    public Action withStep(String step) {
        List<String> next = new ArrayList<String>(steps);
        next.add(step == null ? "?" : step);
        return new Action(verb, target, args, next);
    }

    /** «CALL target=mahmoud args=[] steps=2» for the log. */
    public String line() {
        StringBuilder sb = new StringBuilder();
        sb.append(verb.length() == 0 ? "?" : verb);
        sb.append(" target=").append(target.length() == 0 ? "-" : target);
        sb.append(" args=[");
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(args.get(i));
        }
        sb.append("] steps=").append(steps.size());
        return sb.toString();
    }

    /** The key the learned steps are remembered under: the verb and what it acted on. */
    public String key() { return verb + "|" + target; }
}
