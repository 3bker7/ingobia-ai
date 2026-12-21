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

    /** How many app names one answer may carry. */
    static final int APP_NAME_CAP = 8;

    /** The only verbs a model may ask for. Everything else is refused. */
    private static final String[] ALLOWED = {
        Action.CALL, Action.OPEN, Action.STATUS, Action.SEND, Action.SEARCH, Action.ASK, Action.SAY
    };

    public static final class Proposal {
        public final boolean ok;
        public final Action action;
        public final String why;
        /** True when a person must press a button before this happens. */
        public final boolean needsConfirm;
        /** Every step the model proposed, in order; a single action is a plan of one. */
        public final List<Action> steps;
        /** Something the owner must be told about the plan itself, or "". */
        public final String note;
        Proposal(boolean ok, Action action, String why, boolean needsConfirm) {
            this(ok, action, why, needsConfirm, null);
        }
        Proposal(boolean ok, Action action, String why, boolean needsConfirm, List<Action> steps) {
            this(ok, action, why, needsConfirm, steps, "");
        }
        Proposal(boolean ok, Action action, String why, boolean needsConfirm, List<Action> steps, String note) {
            this.ok = ok; this.action = action; this.why = why; this.needsConfirm = needsConfirm;
            this.steps = steps == null ? new ArrayList<Action>() : steps;
            this.note = note == null ? "" : note;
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
        String verb = Json.str(root, "verb", "").trim().toUpperCase(java.util.Locale.ROOT);
        String target = Json.str(root, "target", "").trim();
        if (verb.length() == 0) return refuse("مفيش فعل");
        if (!allowed(verb)) return refuse("فعل مش مسموح: " + verb);
        if (Action.ASK.equals(verb)) {
            // the model says it does not know: its question goes to the screen, and nothing runs
            String question = Json.str(root, "question", "");
            if (question.length() == 0) question = "مش فاهم — قول تاني بطريقة تانية";
            return new Proposal(true, new Action(Action.ASK, Grammar.clean(question), null), "", true);
        }
        if (Action.SAY.equals(verb)) {
            // words with nothing to run: the text goes on the screen and no button is offered
            String words = Json.str(root, "text", "");
            if (words.length() == 0) words = Json.str(root, "say", "");
            if (words.length() == 0) words = target;
            if (words.length() == 0) return refuse("كلام من غير نص");
            return new Proposal(true, new Action(Action.SAY, Grammar.clean(words), null), "", false);
        }
        boolean needsTarget = !Action.STATUS.equals(verb) && !Action.SAY.equals(verb);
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

    /** The verb list as the model is shown it, built from ALLOWED so the two can never drift apart. */
    public static String verbs() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ALLOWED.length; i++) {
            if (i > 0) sb.append('|');
            sb.append(ALLOWED[i]);
        }
        return sb.toString();
    }

    /** What the app can actually do, as the model is told it. Anything else is refused. */
    public static String[] capabilities() {
        return new String[]{
            "CALL — اتصل بحد من جهات الاتصال باسمه",
            "OPEN — افتح برنامج بالاسم",
            "STATUS — انشر حالة واتساب بنص",
            "SEND — افتح واتساب لحد بنص (المستخدم هو اللي يدوس إرسال)",
            "SEARCH — دوّر جوه برنامج على كلمة",
            "SAY — رد بالكلام بس، من غير أي تنفيذ"
        };
    }

    /**
     * The wider shape: the model may answer with several steps, or with words only. Every step is
     * checked against the capability list; an unknown verb refuses the whole plan rather than half of it.
     */
    public static Proposal parsePlan(String reply) {
        if (reply == null || reply.trim().length() == 0) return refuse("رد فاضي");
        int start = reply.indexOf('{');
        int arrayStart = reply.indexOf('[');
        if (start < 0 && arrayStart < 0) return refuse("الرد مش فيه أمر");
        Object root;
        if (arrayStart >= 0 && (start < 0 || arrayStart < start)) {
            int end = reply.lastIndexOf(']');
            if (end <= arrayStart) return refuse("الرد مش مكتمل");
            root = Json.parse(reply.substring(arrayStart, end + 1));
        } else {
            int end = reply.lastIndexOf('}');
            if (end <= start) return refuse("الرد مش مكتمل");
            root = Json.parse(reply.substring(start, end + 1));
        }
        if (root == null) return refuse("الرد مش مفهوم");

        List<Object> items = new ArrayList<Object>();
        if (root instanceof List) items.addAll(Json.arr(root));
        else items.add(root);
        if (items.isEmpty()) return refuse("الرد فاضي");

        List<Action> actions = new ArrayList<Action>();
        boolean cut = false;
        for (int i = 0; i < items.size(); i++) {
            Object o = items.get(i);
            String verb = Json.str(o, "verb", "").trim().toUpperCase(java.util.Locale.ROOT);
            String target = Json.str(o, "target", "").trim();
            if (verb.length() == 0) return refuse("خطوة من غير فعل");
            if (!allowed(verb)) return refuse("فعل مش مسموح: " + verb);
            if (Action.SAY.equals(verb) || Action.ASK.equals(verb)) {
                // words and steps in one reply is not a plan: it is a question nobody can answer with one
                // button, and dropping the steps before it would execute part of what he agreed to nothing
                if (actions.size() > 0 || items.size() > 1) {
                    return refuse("الرد فيه كلام وخطوات مع بعض — لازم واحد منهم بس");
                }
                if (Action.SAY.equals(verb)) {
                    String words = Json.str(o, "text", "");
                    if (words.length() == 0) words = Json.str(o, "say", "");
                    if (words.length() == 0) words = target;
                    if (words.length() == 0) return refuse("كلام من غير نص");
                    return new Proposal(true, new Action(Action.SAY, Grammar.clean(words), null), "", false);
                }
                String q = Json.str(o, "question", "");
                if (q.length() == 0) q = "مش فاهم — قول تاني بطريقة تانية";
                return new Proposal(true, new Action(Action.ASK, Grammar.clean(q), null), "", true);
            }
            List<String> args = new ArrayList<String>();
            List<Object> raw = Json.arr(Json.obj(o).get("args"));
            for (int j = 0; j < raw.size(); j++) {
                Object v = raw.get(j);
                if (v instanceof String) args.add(Grammar.clean((String) v));
            }
            boolean needsTarget = !Action.STATUS.equals(verb);
            if (target.length() == 0 && needsTarget) return refuse("خطوة من غير هدف");
            if (Action.STATUS.equals(verb) && (args.isEmpty() || args.get(0).length() == 0)) return refuse("حالة من غير نص");
            if (actions.size() >= 5) { cut = true; break; }   // five is the most one screen can say clearly
            actions.add(new Action(verb, target, args));
        }
        if (actions.isEmpty()) return refuse("مفيش خطوات");
        String note = cut ? "الخطة أطول من خمس خطوات — خدت أول خمسة بس" : "";
        return new Proposal(true, actions.get(0), "", true, actions, note);
    }

    private static Proposal refuse(String why) {
        Diagnostics.add("brain", "", "", 0, "refused", why);
        return new Proposal(false, null, why, true);
    }

    /** The wider prompt: the real capability list, one or more steps, words-only answers allowed. */
    public static String planPrompt(List<String> appNames, String said) {
        return planPrompt0(appNames, -1, said);
    }

    /** The same prompt when no app name may go: at most how many apps there are. */
    public static String planPromptCount(int appCount, String said) {
        return planPrompt0(null, appCount, said);
    }

    /**
     * The apps clause: a few names, or a count, or nothing. Never the list - what he has installed is his,
     * and the cap decides per call how much of it a question actually needs.
     */
    static String appsClause(List<String> appNames, int appCount) {
        if (appNames != null && !appNames.isEmpty()) {
            StringBuilder sb = new StringBuilder("البرامج على التليفون: ");
            int n = 0;
            for (int i = 0; i < appNames.size() && n < APP_NAME_CAP; i++) {
                String l = appNames.get(i);
                if (l == null || l.trim().length() == 0) continue;
                if (n > 0) sb.append("، ");
                sb.append(l.trim());
                n++;
            }
            if (n == 0) return "";
            return sb.append(". ").toString();
        }
        if (appCount > 0) return "عدد البرامج على التليفون: " + appCount + ". ";
        return "";
    }

    private static String planPrompt0(List<String> appNames, int appCount, String said) {
        StringBuilder sb = new StringBuilder();
        sb.append("أنت عقل تطبيق على تليفون. تقدر تعمل الحاجات دي بس (الأفعال المسموحة: ")
          .append(verbs()).append("): ");
        String[] caps = capabilities();
        for (int i = 0; i < caps.length; i++) {
            if (i > 0) sb.append(" | ");
            sb.append(caps[i]);
        }
        sb.append(". رد بـJSON بس. أمر واحد: {\"verb\":\"...\",\"target\":\"...\",\"args\":[\"...\"]}. ")
          .append("أكتر من خطوة: [{...},{...}] بالترتيب. لو مش محتاج تنفيذ رد {\"verb\":\"SAY\",\"text\":\"...\"}. ")
          .append("لو مش فاهم رد {\"verb\":\"ASK\",\"question\":\"...\"}. ")
          .append("ممنوع تخترع أسماء أو أرقام: الهدف اسم زي ما المستخدم قاله. ");
        sb.append(appsClause(appNames, appCount));
        sb.append("كلام المستخدم: «").append(said == null ? "" : said).append("»");
        return sb.toString();
    }

    /** What the model is asked. Short, one line, and it says plainly that prose is not an answer. */
    public static String prompt(List<String> appNames, String said) {
        StringBuilder sb = new StringBuilder();
        sb.append("أنت تختار أمر واحد فقط لبرنامج على التليفون. رد بـJSON بس، بدون شرح، بالشكل: ")
          .append("{\"verb\":\"").append(verbs()).append("\",\"target\":\"...\",\"args\":[\"...\"]}. ")
          .append("لو مش واضح رد {\"verb\":\"ASK\"}. ");
        if (appNames != null && !appNames.isEmpty()) {
            StringBuilder ap = new StringBuilder("البرامج المتاحة: ");
            int n = 0;
            for (int i = 0; i < appNames.size() && n < APP_NAME_CAP; i++) {
                String l = appNames.get(i);
                if (l == null || l.trim().length() == 0) continue;
                if (n > 0) ap.append("، ");
                ap.append(l.trim());
                n++;
            }
            if (n > 0) sb.append(ap.append(". "));
        }
        sb.append("كلام المستخدم: «").append(said == null ? "" : said).append("»");
        return sb.toString();
    }
}
