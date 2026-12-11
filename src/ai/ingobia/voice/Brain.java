package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The model as a brain, kept on a short leash: it may only ever answer with one of the actions the app
 * already knows how to perform, and this class turns its answer into data or throws it away. Nothing
 * here runs anything. A proposal that names an unknown verb, or a call with no name, is refused with a
 * reason instead of being guessed at. Plain Java, tested off the device.
 *
 * The answer shape asked of the model is one JSON object:
 *   {"verb":"CALL","target":"محمود","args":[""]}
 * Anything else, including prose around it, is treated as "no proposal".
 */
public final class Brain {

    /** The only verbs a model may ask for. Everything else is refused. */
    private static final String[] ALLOWED = {
        Action.CALL, Action.OPEN, Action.STATUS, Action.SEND, Action.PUBLISH_POST, Action.SEARCH, Action.ASK
    };

    public static final class Proposal {
        public final boolean ok;
        public final Action action;
        public final String why;
        /** True when a person must press a button before this happens. */
        public final boolean needsConfirm;
        Proposal(boolean ok, Action action, String why, boolean needsConfirm) {
            this.ok = ok; this.action = action; this.why = why; this.needsConfirm = needsConfirm;
        }
    }

    private Brain() { }

    public static boolean allowed(String verb) {
        for (int i = 0; i < ALLOWED.length; i++) if (ALLOWED[i].equals(verb)) return true;
        return false;
    }

    /** Calls, messages and anything published or sent always wait for a button. Opening an app does not. */
    public static boolean needsConfirm(String verb) {
        // only opening an app runs on its own; everything else, including "I don't know", asks first
        return !Action.OPEN.equals(verb);
    }

    /** Reads the model's answer. A refusal is data too: it carries the reason in plain words. */
    public static Proposal parse(String reply) {
        if (reply == null || reply.trim().length() == 0) return refuse("رد فاضي");
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end <= start) return refuse("الرد مش فيه أمر");
        Object root = Json.parse(reply.substring(start, end + 1));
        // one utterance, one action: if the model answers with a list, the first is taken and the rest dropped
        if (root instanceof List) {
            List<Object> list = Json.arr(root);
            if (list.isEmpty()) return refuse("الرد قايمة فاضية");
            Diagnostics.add("brain", "", "", 0, "first-of", list.size() + " actions");
            root = list.get(0);
        }
        if (root == null) return refuse("الرد مش مفهوم");
        String verb = Json.str(root, "verb", "").trim().toUpperCase();
        String target = Json.str(root, "target", "").trim();
        if (verb.length() == 0) return refuse("مفيش فعل");
        if (!allowed(verb)) return refuse("فعل مش مسموح: " + verb);
        boolean needsTarget = !Action.STATUS.equals(verb) && !Action.ASK.equals(verb);
        if (target.length() == 0 && needsTarget) return refuse("مفيش هدف");
        List<String> args = new ArrayList<String>();
        List<Object> raw = Json.arr(Json.obj(root).get("args"));
        for (int i = 0; i < raw.size(); i++) {
            Object o = raw.get(i);
            if (o instanceof String) args.add(Grammar.clean((String) o));
        }
        if (Action.STATUS.equals(verb) && (args.isEmpty() || args.get(0).length() == 0)) {
            return refuse("حالة من غير نص");
        }
        return new Proposal(true, new Action(verb, target, args), "", needsConfirm(verb));
    }

    private static Proposal refuse(String why) {
        Diagnostics.add("brain", "", "", 0, "refused", why);
        return new Proposal(false, null, why, true);
    }

    /** What the model is asked. Short, one line, and it says plainly that prose is not an answer. */
    public static String prompt(List<String> appNames, String said) {
        StringBuilder sb = new StringBuilder();
        sb.append("أنت تختار أمر واحد فقط لبرنامج على التليفون. رد بـJSON بس، بدون شرح، بالشكل: ")
          .append("{\"verb\":\"CALL|OPEN|STATUS|SEND|PUBLISH_POST|SEARCH\",\"target\":\"...\",\"args\":[\"...\"]}. ")
          .append("لو مش واضح رد {\"verb\":\"ASK\"}. ");
        if (appNames != null && !appNames.isEmpty()) {
            sb.append("البرامج المتاحة: ");
            for (int i = 0; i < appNames.size() && i < 40; i++) {
                if (i > 0) sb.append("، ");
                sb.append(appNames.get(i));
            }
            sb.append(". ");
        }
        sb.append("كلام المستخدم: «").append(said == null ? "" : said).append("»");
        return sb.toString();
    }
}
