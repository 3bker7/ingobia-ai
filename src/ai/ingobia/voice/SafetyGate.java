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


    // ---------------------------------------------------------------------------------------------------
    // The context a single node cannot tell you about itself. Four rules in risk() depend on where the node
    // sits: a dialog's own button answers something, a field in a form is not navigation, a confirmation is
    // not a screen to walk through, and a row that deletes something is not a row to press. Until now these
    // four flags were declared and never assigned, so those four rules never fired. They are filled here,
    // from the text and the classes of the ancestors and the siblings, in plain Java that a test can drive.
    // ---------------------------------------------------------------------------------------------------

    /** Words that make the screen around a node a question rather than a place. */
    public static final String[] CONFIRM_WORDS = {"تأكيد", "تاكيد", "متأكد", "متاكد", "هل انت", "أكيد"};

    /** Words that say pressing this row would destroy something. Short on purpose: a false yes stops a walk. */
    public static final String[] DESTRUCTIVE_WORDS = {"حذف", "امسح", "مسح", "إزالة", "ازالة", "حظر",
            "delete", "remove", "block", "erase"};

    /** The classes that make the screen around a node a form. */
    public static final String[] FORM_CLASSES = {"EditText", "TextInputLayout", "AutoCompleteTextView",
            "SearchView", "Form"};

    /** The short answers a dialog's own button carries. */
    public static final String[] DIALOG_ANSWERS = {"موافق", "إلغاء", "الغاء", "نعم", "لا", "تمام", "تم", "أوكي",
            "اوكي", "ok", "cancel", "yes", "no", "done", "allow", "deny"};

    /**
     * Fill the four context flags from what the tree says around the node. Pure: strings in, flags out, so a
     * test can hand it the text of a real screen and hold the gate to it.
     *
     * Conservative on purpose: every flag it sets stops a press, and a wrong flag costs a walk that stops
     * with a sentence, so it only fires on a word it knows.
     */
    public static void context(Node n, String ancestorText, String siblingText, String ancestorClasses) {
        if (n == null) return;
        String around = NameSlot.norm(Normalize.of(((ancestorText == null ? "" : ancestorText) + " "
                + (siblingText == null ? "" : siblingText)).toLowerCase(java.util.Locale.ROOT)));
        String classes = ancestorClasses == null ? "" : ancestorClasses;
        String own = NameSlot.norm(Normalize.of((n.label + " " + n.desc).toLowerCase(java.util.Locale.ROOT)));

        boolean dialog = classes.indexOf("Dialog") >= 0 || classes.indexOf("Popup") >= 0;
        boolean form = false;
        for (int i = 0; i < FORM_CLASSES.length; i++) {
            if (classes.indexOf(FORM_CLASSES[i]) >= 0) { form = true; break; }
        }
        n.inForm = form;
        if (dialog) {
            // inside a dialog, a clickable short answer is that dialog's own button, and a dialog that asks a
            // question is a confirmation: neither is a step of a walk
            n.dismissable = n.clickable && isOne(own, DIALOG_ANSWERS);
            for (int i = 0; i < CONFIRM_WORDS.length; i++) {
                if (around.indexOf(NameSlot.norm(Normalize.of(CONFIRM_WORDS[i]))) >= 0) { n.inConfirm = true; break; }
            }
        }
        for (int i = 0; i < DESTRUCTIVE_WORDS.length; i++) {
            String w = NameSlot.norm(Normalize.of(DESTRUCTIVE_WORDS[i]));
            if (around.indexOf(w) >= 0 || own.indexOf(w) >= 0) { n.destructiveContext = true; break; }
        }
    }

    /** True when the whole of the text is one of these words, not a piece of a longer one. */
    static boolean isOne(String text, String[] words) {
        if (text == null) return false;
        String t = text.trim();
        for (int i = 0; i < words.length; i++) {
            if (t.equals(NameSlot.norm(Normalize.of(words[i].toLowerCase(java.util.Locale.ROOT))))) return true;
        }
        return false;
    }

    /** Whether one field of a node, on its own, says danger. */
    static boolean dangerous(String field) {
        if (field == null || field.length() == 0) return false;
        return Explore.forbidden(NameSlot.norm(Normalize.of(field.toLowerCase(java.util.Locale.ROOT))));
    }

    /**
     * The packages that are browsers, for the navigation-link type and nothing else.
     *
     * A link inside a page is how a person moves; the same shape inside an app's own screen can be a submit.
     */
    /** The name the computer's reading layer reports. Not an Android package: it is how {@link WebHand} says "this
     *  is a page I fetched". His rule, 14 December 22:06, is one loop on both machines, so the gate has to know both
     *  kinds of page or the desktop hand can never press a link. */
    public static final String DESKTOP = "web";

    static final String[] BROWSERS = {"com.android.chrome", "org.chromium.chrome", "org.mozilla.firefox",
            "com.sec.android.app.sbrowser", "com.opera.browser", "com.opera.mini.native",
            "com.microsoft.emmx", "com.brave.browser", "com.vivaldi.browser",
            "com.duckduckgo.mobile.android", "com.google.android.googlequicksearchbox"};

    /** Whether the app in front is a browser. The gate's own question, not the caller's. */
    public static boolean browserPackage(String pkg) {
        if (pkg == null) return false;
        String p = pkg.trim().toLowerCase(java.util.Locale.ROOT);
        if (DESKTOP.equals(p)) return true;
        for (int i = 0; i < BROWSERS.length; i++) if (BROWSERS[i].equals(p)) return true;
        return false;
    }

    /**
     * A navigation link: a link in a browser page, and nothing else.
     *
     * <p>Approved by the parent on 14 December, with four conditions, and this method is where three of them
     * live: the gate derives the type itself from the element's own class and the package in front (so a caller
     * cannot declare something a link and turn the type into a permission), it exists only in a browser page,
     * and every one it allows is logged - an R1 with no record is a permission nobody can audit.
     *
     * <p>A link that is dangerous by the ordinary rules is still dangerous: the flow words («متابعة», «استمرار»,
     * «حسناً») are on the confirm-alone list, so a navigation step can never be the last press of a destructive
     * flow.
     */
    public static boolean navLink(Node n, String pkg) {
        if (n == null || !browserPackage(pkg)) return false;
        if (!n.visible || !n.clickable || n.editable || n.checkable) return false;
        if (n.inConfirm || n.dismissable || n.destructiveContext) return false;
        String cls = n.cls == null ? "" : n.cls.toLowerCase(java.util.Locale.ROOT);
        boolean linkish = cls.contains("link") || cls.contains("webitem") || cls.contains("spannable")
                || cls.contains("textview") && cls.contains("web");
        if (!linkish) return false;
        if (dangerous(n.label) || dangerous(n.desc) || dangerous(n.id)) return false;
        SafeLog.add("GATE", "NAVLINK", n.label.length() > 0 ? "LINK" : "ID");
        return true;
    }

    /** The safety class of a node. R2 and R3 are never tapped, whatever any score says. */
    public static int risk(Node n) {
        return risk(n, "");
    }

    /** The same, knowing which app is in front: that is what makes a link in a browser page a navigation. */
    public static int risk(Node n, String pkg) {
        if (n == null) return R3;
        String words = NameSlot.norm(Normalize.of((n.label + " " + n.desc + " " + n.id).toLowerCase(java.util.Locale.ROOT)));
        // Three separate reads, not one glued string. Gluing them made «حذف» look like «حذف com.app:id/delete»
        // and broke the bare-word rule; dropping the id lost the case that matters most - a button that says
        // «تم» and carries an id of delete_account. Each is judged by the same three rules on its own, and any
        // one of them saying danger is enough.
        if (n.dismissable || n.inConfirm) return R3;
        if (dangerous(n.label) || dangerous(n.desc) || dangerous(n.id)) return R3;
        if (n.editable || n.checkable || n.inForm) return R2;
        if (words.length() == 0 && (n.id == null || n.id.length() == 0)) return R2;   // an unidentified control
        if (n.destructiveContext) return R2;
        if (!n.clickable) return R0;
        if (Explore.mayPress("CLICK", n.label)) return R1;
        return navLink(n, pkg) ? R1 : R2;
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
        if (dangerous(n.label) || dangerous(n.desc) || dangerous(n.id)) return R3;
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
        // the package in front is what makes a link in a browser page a navigation rather than an unknown press;
        // calling risk(n) without it left that rule unreachable (review of 16 December, item 9)
        int risk = needNav ? risk(n, foregroundPkg) : riskConfirmed(n);
        if (risk >= R2) return risk == R3 ? "RISK_R3" : "RISK_R2";
        if (needNav && n.navScore < NAV_MIN) return "LOW_NAV_SCORE";
        return "";
    }

    /** The whole gate as one boolean. */
    public static boolean mayPress(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n) {
        return refuse(expectedPkg, foregroundPkg, systemWindow, n).length() == 0;
    }
}
