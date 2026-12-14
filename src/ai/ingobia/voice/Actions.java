package ai.ingobia.voice;

/**
 * One Action in, one existing path out. Nothing new is executed here: a confirmed call goes to the
 * same ConfirmCall screen, a status to the same ConfirmStatus, a message to the same WhatsApp path,
 * and an app launch to the same AppIndex. The model never gets its own way of doing things.
 */
public final class Actions {

    private Actions() { }

    /** The Command the rest of the app already knows how to run, or null when this action has none. */
    public static Command toCommand(Action a, String resolvedTarget, String number) {
        if (a == null) return null;
        Command c = new Command();
        c.raw = a.line();
        if (Action.CALL.equals(a.verb)) {
            c.type = Command.CALL;
            c.target = resolvedTarget == null ? "" : resolvedTarget;
            c.text = number == null ? "" : number;
            return c;
        }
        if (Action.PUBLISH_POST.equals(a.verb)) {
            // what the app can do today is open the app it would post in; the post itself is his press
            c.type = Command.OPEN_APP;
            c.target = resolvedTarget == null ? a.target : resolvedTarget;
            c.text = a.arg(0);
            return c;
        }
        if (Action.OPEN.equals(a.verb)) {
            c.type = Command.OPEN_APP;
            c.target = resolvedTarget == null ? a.target : resolvedTarget;
            return c;
        }
        if (Action.STATUS.equals(a.verb)) {
            c.type = Command.WA_STATUS;
            c.target = a.arg(0);
            c.text = a.arg(0);
            return c;
        }
        if (Action.SEND.equals(a.verb)) {
            c.type = Command.WA_MESSAGE;
            c.target = resolvedTarget == null ? "" : resolvedTarget;
            c.text = a.arg(0);
            return c;
        }
        if (Action.SEARCH.equals(a.verb)) {
            c.type = Command.SEARCH_IN;
            c.target = resolvedTarget == null ? a.target : resolvedTarget;
            c.text = a.arg(0);
            return c;
        }
        return null;
    }

    /** What the owner reads on the confirmation screen: exactly what will happen, in Arabic. */
    /**
     * The words that stand in for the thing instead of naming it: «افتح البرنامج», «كلم حد», «ابعت رسالة».
     * A person says these when he cannot remember the name, and answering with «مش لاقي برنامج «البرنامج»» is the
     * app being clever at his expense. They are not app names and not people.
     */
    static final String[] GENERIC_TARGETS = {"برنامج", "البرنامج", "تطبيق", "التطبيق", "ابليكيشن",
            "حاجة", "حاجه", "شيء", "شئ", "رسالة", "رساله", "رقم", "اسم", "حد", "واحد"};

    /**
     * The question to ask when the sentence named the action and not the thing, whether because the target is
     * empty or because it is one of the words that stands in for a name. Empty when there is nothing to ask.
     */
    public static String askForMissing(String verb, String target) {
        if (target == null || target.trim().length() == 0) return askFor(verb);
        String t = NameSlot.norm(Normalize.of(target)).trim();
        for (int i = 0; i < GENERIC_TARGETS.length; i++) {
            if (t.equals(NameSlot.norm(Normalize.of(GENERIC_TARGETS[i])).trim())) return askFor(verb);
        }
        return "";
    }

    /**
     * The question to ask when the sentence named the action and not the thing it acts on: «افتح البرنامج»,
     * «ابحث عن», «كلم». Saying «مش لاقي «»» instead is the app talking to itself, and the corpus calls this
     * shape ASK for a reason (row 33). Empty when the verb needs nothing.
     */
    public static String askFor(String verb) {
        if (Action.CALL.equals(verb)) return "تكلم مين؟";
        if (Action.SEND.equals(verb)) return "أبعت لمين؟";
        if (Action.OPEN.equals(verb)) return "أفتح إيه؟";
        if (Action.SEARCH.equals(verb)) return "أدور على إيه؟";
        return "";
    }

    public static String describe(Action a, String resolvedName, String number) {
        if (a == null) return "مفيش حاجة هتتنفذ";
        if (Action.CALL.equals(a.verb)) {
            String who = resolvedName == null || resolvedName.length() == 0 ? a.target : resolvedName;
            return "هتتصل بـ«" + who + "»" + (number == null || number.length() == 0 ? "" : " (" + number + ")");
        }
        if (Action.OPEN.equals(a.verb)) {
            String who = resolvedName == null || resolvedName.length() == 0 ? a.target : resolvedName;
            return "هيفتح «" + who + "»";
        }
        if (Action.STATUS.equals(a.verb)) return "هتنشر حالة واتساب بالنص: «" + a.arg(0) + "»";
        if (Action.PUBLISH_POST.equals(a.verb)) {
            String where = resolvedName == null || resolvedName.length() == 0 ? a.target : resolvedName;
            String body = a.arg(0);
            return "هفتح «" + where + "»" + (body.length() == 0 ? "" : " بالنص: «" + body + "»")
                    + " — والبوست نفسه مش هينشر من غير ضغطتك";
        }
        if (Action.SEND.equals(a.verb)) {
            String who = resolvedName == null || resolvedName.length() == 0 ? a.target : resolvedName;
            String body = a.arg(0);
            // the app opens WhatsApp with the words in the box; the sending is still his
            return "هفتح واتساب لـ«" + who + "» بالنص" + (body.length() == 0 ? "" : ": «" + body + "»")
                    + " — وانت اللي هتدوس إرسال";
        }
        if (Action.SEARCH.equals(a.verb)) {
            return "هيدور على «" + a.arg(0) + "» جوه «" + a.target + "»";
        }
        return a.line();
    }
}
