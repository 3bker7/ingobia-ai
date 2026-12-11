package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The self-explorer's brain, and the only thing in it that decides: given the screen in front, the
 * destination he asked for, and the budget left, say whether to press one node, wait, stop, or declare the
 * destination reached.
 *
 * It is breadth-first over a priority list of safe candidates, never random, and it can only ever name a
 * node that the safety gate has already allowed. A hard stop is a wrong package, a system window, an
 * unknown screen or a screen it has already been on; a soft stop is no safe candidate left. Every stop
 * carries the sentence he would hear, so nothing stops silently.
 */
public final class Explorer {

    public static final int WAIT = 0, PRESS = 1, STOP = 2, DONE = 3;

    /** One screen read, as the service hands it over. */
    public static final class Frame {
        public final String pkg;
        public final String signature;
        public final List<SafetyGate.Node> nodes;
        public Frame(String pkg, String signature, List<SafetyGate.Node> nodes) {
            this.pkg = pkg == null ? "" : pkg;
            this.signature = signature == null ? "" : signature;
            this.nodes = nodes == null ? new ArrayList<SafetyGate.Node>() : nodes;
        }
    }

    /** How far the walk has got. Kept by the caller so the whole decision stays pure. */
    public static final class State {
        public int taps;
        public int depth;
        public long startedAt;
        public final List<String> visited = new ArrayList<String>();
        public boolean sawDestination;

        public boolean been(String signature) {
            for (int i = 0; i < visited.size(); i++) if (visited.get(i).equals(signature)) return true;
            return false;
        }
    }

    public static final class Decision {
        public final int code;
        public final SafetyGate.Node node;
        public final String say;
        public final String code_en;
        Decision(int code, SafetyGate.Node node, String say, String codeEn) {
            this.code = code; this.node = node; this.say = say == null ? "" : say; this.code_en = codeEn;
        }
        public boolean pressing() { return code == PRESS; }
    }

    private Explorer() { }

    /** What it says the moment it starts, and how it says it finished. */
    public static String startLine(String appName) {
        return "بتعلم «" + (appName == null ? "" : appName) + "» — أول مرة بس";
    }

    public static String finishLine(int taps, boolean found) {
        String n = Calc.toArabicDigits(String.valueOf(taps));
        return found ? "خلصت التعلم: " + n + " ضغطة ووصلت" : "خلصت التعلم: " + n + " ضغطة ومش لاقي المكان";
    }

    /**
     * The one decision for this moment. expectedPkg is the app it opened itself; a different package in
     * front means he moved the phone, and the walk gives up rather than acting on a screen it did not open.
     */
    public static Decision next(State st, Frame here, String dest, String expectedPkg,
                                boolean systemWindow, long now) {
        if (st == null || here == null) return new Decision(STOP, null, "وقفت: مفيش شاشة أقراها", "NO_SCREEN");
        if (!expectedPkg.equals(here.pkg)) {
            return new Decision(STOP, null, "وقفت: البرنامج اللي قدامي اتغير", "WRONG_PACKAGE");
        }
        if (systemWindow) return new Decision(STOP, null, "وقفت: فيه نافذة من النظام", "SYSTEM_WINDOW");
        if (!Explore.mayTapMore(st.taps, st.depth, st.startedAt, now)) {
            return new Decision(STOP, null, Explore.stopReason(st.taps, st.depth, st.startedAt, now), "BUDGET");
        }
        if (st.been(here.signature) && st.taps > 0) {
            return new Decision(STOP, null, "وقفت: رجعت لنفس الشاشة", "REVISITED");
        }
        // the destination first: if the thing he asked for is already on the screen, that is the answer
        List<Dest.Cand> cands = new ArrayList<Dest.Cand>();
        for (int i = 0; i < here.nodes.size(); i++) {
            SafetyGate.Node n = here.nodes.get(i);
            cands.add(new Dest.Cand(n.id, n.label, n.desc, n.cls, "", n.clickable, n.groupIndex));
        }
        Dest.Pick pick = Dest.find(cands, dest);
        if (pick.ambiguous) return new Decision(STOP, null, pick.say, "AMBIGUOUS");
        if (pick.found()) {
            SafetyGate.Node n = nodeWithId(here.nodes, pick.node.id, pick.node.label);
            if (n != null && n.editable) {
                return new Decision(STOP, null, "لقيت مكان كتابة مش زرار تنقل — وقفت ومش هلمسه", "EDIT_NODE_REFUSED");
            }
            String why = n == null ? "NO_NODE" : SafetyGate.refuse(expectedPkg, here.pkg, false, n);
            if (why.length() == 0) return new Decision(PRESS, n, "", "PRESS_DESTINATION");
            // it looked right but the gate refuses it: that is a stop, not a second guess
            return new Decision(STOP, null, "وقفت: المكان اللي لقيته مش آمن أضغطه", "GATE_" + why);
        }
        // otherwise one safe step, in a fixed order so the same screen always walks the same way
        SafetyGate.Node chosen = null;
        for (int i = 0; i < here.nodes.size(); i++) {
            SafetyGate.Node n = here.nodes.get(i);
            if (SafetyGate.refuse(expectedPkg, here.pkg, false, n).length() > 0) continue;
            if (chosen == null || better(n, chosen)) chosen = n;
        }
        if (chosen == null) return new Decision(STOP, null, "وقفت: مفيش زرار آمن على الشاشة دي", "NO_SAFE_NODE");
        return new Decision(PRESS, chosen, "", "PRESS_STEP");
    }

    /** Bottom tabs first, then alphabetical: deterministic, so a repeat of the same screen repeats the walk. */
    static boolean better(SafetyGate.Node a, SafetyGate.Node b) {
        boolean ga = a.groupIndex >= 0, gb = b.groupIndex >= 0;
        if (ga != gb) return ga;
        if (ga && gb && a.groupIndex != b.groupIndex) return a.groupIndex < b.groupIndex;
        return a.label.compareTo(b.label) < 0;
    }

    private static SafetyGate.Node nodeWithId(List<SafetyGate.Node> nodes, String id, String label) {
        for (int i = 0; i < nodes.size(); i++) {
            SafetyGate.Node n = nodes.get(i);
            if (n.id.equals(id) && n.label.equals(label)) return n;
        }
        return null;
    }
}
