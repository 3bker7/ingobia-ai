package ai.ingobia.voice;

/**
 * Walking a captured path, one verified step at a time. Every decision here is pure: whether to wait for a
 * slow transition, whether to press, whether to retry a step that timed out, or whether to stop and offer him
 * the two real choices. Nothing stops silently, and nothing presses without a decision.
 */
public final class Walk {

    private Walk() { }

    /** After a press, give the app this long to change screen before judging it. */
    public static final long SETTLE_MS = 800;
    /** One step gets this long before it counts as stuck. */
    public static final long STEP_TIMEOUT_MS = 8000;
    /** How many times the same step may be retried before he is asked. */
    public static final int MAX_RETRIES = 2;

    public static final int WAIT = 0;      // the screen is still settling
    public static final int PRESS = 1;     // go ahead and press this node
    public static final int RETRY = 2;     // the step timed out: try it again
    public static final int ASK = 3;       // stop and offer him the choices
    public static final int DONE = 4;      // the destination screen is here

    public static final class Decision {
        public final int code;
        public final AppMap.Node node;   // set for PRESS
        public final String say;         // Arabic, what he hears
        public final String code_en;     // stable English code for the log
        Decision(int code, AppMap.Node node, String say, String codeEn) {
            this.code = code; this.node = node; this.say = say; this.code_en = codeEn;
        }
        public String toString() { return code_en + (say.length() > 0 ? " — " + say : ""); }
    }

    /** The two real choices, plus cancel, as one sentence each. */
    public static final String CHOICE_RETRY = "أعيد الخطوة";
    public static final String CHOICE_OPEN = "افتح البرنامج وأنا أكمّل";
    public static final String CHOICE_STOP = "بلاش الباقي";

    /**
     * @param wanted      the goal of the path (profile, search, url)
     * @param said        his words, so the app's own term can be resolved
     * @param pkg         the package in front now
     * @param signature   the screen we computed now
     * @param sincePress  ms since the last press, or -1 when nothing was pressed yet
     * @param stepElapsed ms spent on this step so far
     * @param retries     how many times this step was already retried
     */
    public static Decision decide(AppMap map, String wanted, String said, String pkg, String signature,
                                  long sincePress, long stepElapsed, int retries) {
        if (sincePress >= 0 && sincePress < SETTLE_MS) {
            return new Decision(WAIT, null, "", "SETTLING");
        }
        AppMap.Screen here = map.find(pkg, signature);
        if (here == null) {
            return new Decision(ASK, null,
                    "الشاشة دي مش معروفة عندي — " + CHOICE_OPEN + " ولا " + CHOICE_STOP + "؟", "UNKNOWN_SCREEN");
        }
        AppMap.Node node = map.nodeFor(here, AppMap.term(pkg, said == null || said.length() == 0 ? wanted : said));
        if (node == null) node = map.nodeFor(here, wanted);
        if (node == null) {
            return new Decision(ASK, null,
                    "مش لاقي «" + wanted + "» هنا — " + CHOICE_OPEN + " ولا " + CHOICE_STOP + "؟", "NODE_NOT_FOUND");
        }
        // an EDIT node is never a navigation action: it is not focused, its keyboard is not opened, and
        // it is never handed back to the executor. One rule, in one place, for the whole walker.
        if ("EDIT".equals(node.kind)) {
            return new Decision(ASK, null, "لقيت مكان كتابة مش زرار تنقل — وقفت ومش هلمسه", "EDIT_NODE_REFUSED");
        }
        if (!"CLICK".equals(node.kind)) {
            return new Decision(ASK, null, "نوع العنصر مش معروف — وقفت ومش هخمن", "UNKNOWN_NODE_KIND");
        }
        if (stepElapsed > STEP_TIMEOUT_MS) {
            if (retries < MAX_RETRIES) {
                return new Decision(RETRY, null, "الخطوة اتأخرت — هجربها تاني", "STEP_TIMEOUT");
            }
            return new Decision(ASK, null,
                    "الخطوة اتأخرت مرتين — " + CHOICE_RETRY + " ولا " + CHOICE_OPEN + "؟", "STEP_STUCK");
        }
        // a reading walk presses what opens and closes only: anything with an effect, a field, or a name it does
        // not know is where it stops - and a stop is the rule working, not a failure
        if (!Cover.mayPress(node.label, node.kind)) {
            return new Decision(ASK, null, Cover.stopLine(node.label, node.kind), "COVER_STOP_" + Cover.verdict(node.label, node.kind));
        }
        return new Decision(PRESS, node, "", "PRESS");
    }

    /** The destination reached: the map knows a screen for the goal and it is the one in front. */
    public static boolean arrived(AppMap map, String pkg, String signature, String goalSignature) {
        if (goalSignature == null || goalSignature.length() == 0) return false;
        return goalSignature.equals(signature) && map.find(pkg, signature) != null;
    }
}
