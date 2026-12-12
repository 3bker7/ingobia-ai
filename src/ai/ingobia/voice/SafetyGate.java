package ai.ingobia.voice;

/**
 * The one question that decides whether the explorer may touch a node: is this a safe, reversible move?
 *
 * This gate is deliberately independent of the intent classifier and of the destination scoring. Nothing
 * else in the app can widen it, and no score can talk it into a yes: the classifier may only choose among
 * the nodes the gate has already allowed.
 *
 * It reduces risk. It does not prove that an unknown control is harmless, and the code says so here so
 * nobody later reads a `true` as a guarantee.
 */
public final class SafetyGate {

    /** Read-only, reversible navigation, uncertain side effect, destructive or externally visible. */
    public static final int R0 = 0, R1 = 1, R2 = 2, R3 = 3;

    /** The navigation score a node must reach before it may be pressed. A starting constant, not evidence. */
    public static final int NAV_MIN = 85;

    private SafetyGate() { }

    /** One candidate node, as the accessibility tree describes it. */
    public static final class Node {
        public String id = "";
        public String label = "";
        public String desc = "";
        public String cls = "";
        public boolean visible = true;
        public boolean enabled = true;
        public boolean clickable;
        public boolean editable;
        public boolean checkable;
        public boolean dismissable;      // a dialog's own button: pressing it answers something
        public boolean inForm;           // an ancestor is a form
        public boolean inConfirm;        // an ancestor or a sibling says this is a confirmation
        public boolean destructiveContext;// an ancestor or sibling is destructive
        public int navScore;
        public int groupIndex = -1;      // position inside a repeated bottom group, -1 when not in one

        public Node clickable(String id, String label, String desc) {
            this.clickable = true;
            this.id = id == null ? "" : id;
            this.label = label == null ? "" : label;
            this.desc = desc == null ? "" : desc;
            return this;
        }
    }

    /** The safety class of a node. R2 and R3 are never tapped, whatever any score says. */
    public static int risk(Node n) {
        if (n == null) return R3;
        String words = NameSlot.norm(Normalize.of((n.label + " " + n.desc + " " + n.id).toLowerCase(java.util.Locale.ROOT)));
        if (n.dismissable || n.inConfirm) return R3;
        if (Explore.forbidden(words)) return R3;
        if (n.editable || n.checkable || n.inForm) return R2;
        if (words.length() == 0 && (n.id == null || n.id.length() == 0)) return R2;   // an unidentified control
        if (n.destructiveContext) return R2;
        if (!n.clickable) return R0;
        return Explore.mayPress("CLICK", n.label) ? R1 : R2;
    }

    /**
     * The pre-tap gate: one boolean, every condition required. Returns "" when the press may happen, and
     * a stable English code when it may not, so a refusal is explainable in the log.
     */
    public static String refuse(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n) {
        return refuse(expectedPkg, foregroundPkg, systemWindow, n, true);
    }

    /**
     * The same gate for a tap a person has already approved on a confirmation screen. The risk class still
     * decides everything it decided before; the navigation score does not, because that score is how the
     * explorer chooses a destination for itself, and a route does not choose: he did.
     */
    public static String refuseConfirmed(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n) {
        return refuse(expectedPkg, foregroundPkg, systemWindow, n, false);
    }

    /**
     * The safety class of a node a route wants to press. The closed vocabulary of the explorer is not
     * applied here: that vocabulary exists because the explorer picks by itself. A route is held to what
     * must never be pressed by anyone - a destructive, confirming, editing, switching or unidentified
     * control - and to nothing narrower.
     */
    public static int riskConfirmed(Node n) {
        if (n == null) return R3;
        String words = NameSlot.norm(Normalize.of((n.label + " " + n.desc + " " + n.id).toLowerCase(java.util.Locale.ROOT)));
        if (n.dismissable || n.inConfirm) return R3;
        if (Explore.forbidden(words)) return R3;
        if (n.editable || n.checkable || n.inForm) return R2;
        if (words.length() == 0 && (n.id == null || n.id.length() == 0)) return R2;
        if (n.destructiveContext) return R2;
        if (!n.clickable) return R0;
        return R1;
    }

    private static String refuse(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n, boolean needNav) {
        if (expectedPkg == null || foregroundPkg == null || !expectedPkg.equals(foregroundPkg)) return "WRONG_PACKAGE";
        if (systemWindow) return "SYSTEM_WINDOW";
        if (n == null) return "NO_NODE";
        if (!n.visible) return "NOT_VISIBLE";
        if (!n.enabled) return "NOT_ENABLED";
        if (!n.clickable) return "NOT_CLICKABLE";
        if (n.editable) return "EDITABLE";
        if (n.checkable) return "CHECKABLE";
        if (n.dismissable) return "DISMISSABLE";
        if (n.inForm) return "IN_FORM";
        if (n.inConfirm) return "IN_CONFIRMATION";
        if (n.destructiveContext) return "DESTRUCTIVE_CONTEXT";
        int risk = needNav ? risk(n) : riskConfirmed(n);
        if (risk >= R2) return risk == R3 ? "RISK_R3" : "RISK_R2";
        if (needNav && n.navScore < NAV_MIN) return "LOW_NAV_SCORE";
        return "";
    }

    /** The whole gate as one boolean. */
    public static boolean mayPress(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n) {
        return refuse(expectedPkg, foregroundPkg, systemWindow, n).length() == 0;
    }
}
