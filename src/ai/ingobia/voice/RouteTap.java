package ai.ingobia.voice;

/**
 * The gate a route's tap passes at the moment it happens, in one pure place so it can be tested without a
 * phone.
 *
 * The explorer chooses what to press by itself, so it is limited to a closed vocabulary of navigation words.
 * A route is different: he has already approved the exact target, and the confirmation screen prints it. So
 * the rule here is not "is this a word I know" but "is this the app the plan was approved for, and is this a
 * control that navigates rather than one that decides, edits, switches, cancels or destroys".
 *
 * This is a reduction of risk, not a proof: it cannot know what an unknown app's button does.
 */
public final class RouteTap {

    /** The roles a route may press. A field, a switch, a dialog's own button and an unknown icon are not here. */
    static final String[] NAV_ROLES = {"button", "text", "list", "image", "group", "scroll"};

    /** Words that mean the tap would answer something or back out of it: never a navigation step. */
    static final String[] DENY = {"الغاء", "cancel", "dismiss", "close", "اقفل"};

    private RouteTap() { }

    /** "" when the tap may happen; otherwise a short code, which refused() turns into his sentence. */
    public static String decide(String expectedPkg, String foregroundPkg, String role, SafetyGate.Node n) {
        return decide(expectedPkg, foregroundPkg, role, n, false);
    }

    /**
     * The same gate, with the screen's own movement as an input.
     *
     * <p>{@code moving} is true when the screen changed since the step before. A tap is planned against the screen the
     * plan was approved on, so a screen that moved means the element that was approved is not the element that would
     * be pressed. The live path had no such check at all (plan row 120): the reference rule had it, and the rule that
     * runs did not.
     */
    public static String decide(String expectedPkg, String foregroundPkg, String role, SafetyGate.Node n,
                                boolean moving) {
        if (expectedPkg == null || expectedPkg.trim().length() == 0) return "NO_PACKAGE";
        String fg = foregroundPkg == null ? "" : foregroundPkg.trim();
        // an app that cannot be read is not the app the plan named: refusing is the only honest answer
        if (fg.length() == 0) return "NO_PACKAGE";
        if (!fg.equalsIgnoreCase(expectedPkg.trim())) return "WRONG_APP";
        // a screen that holds money is not a place a route tap belongs, whoever it is addressed to: the live path had
        // no money rule at all, only the floating button and the spoken sentence did (plan row 120)
        if (Sensitive.is(fg)) return "MONEY_APP";
        if (moving) return "MOVING_SCREEN";
        if (n == null) return "NO_NODE";
        String r = role == null ? "" : role.trim();
        boolean nav = false;
        for (int i = 0; i < NAV_ROLES.length; i++) if (NAV_ROLES[i].equals(r)) nav = true;
        if (!nav) return "NOT_NAVIGATION";
        String words = NameSlot.norm(Normalize.of((n.label + " " + n.desc + " " + n.id).toLowerCase(java.util.Locale.ROOT)));
        for (int i = 0; i < DENY.length; i++) {
            String d = NameSlot.norm(Normalize.of(DENY[i])).toLowerCase(java.util.Locale.ROOT);
            if (d.length() > 0 && words.contains(d)) return "NOT_NAVIGATION";
        }
        String why = SafetyGate.refuseConfirmed(expectedPkg.trim(), fg, false, n);
        return why.length() == 0 ? "" : why;
    }

    /** What he is told when a route's tap was refused. A stop, never a silent skip. */
    public static String refused(String code) {
        // nothing was refused is not a refusal: a caller passing the empty code must not hear "وقفت"
        if (code == null || code.length() == 0) return "";
        if ("MONEY_APP".equals(code)) return "البرنامج اللي قدامي فيه فلوس — مش هدوس فيه";
        if ("MOVING_SCREEN".equals(code)) return "الشاشة بتتحرك — هستنى لحد ما تثبت وبعدين أدوس";
        if ("WRONG_APP".equals(code)) return "البرنامج اللي قدامي اتغير — وقفت";
        if ("NOT_NAVIGATION".equals(code)) return "الخطة عايزة تدوس على حاجة مش تنقّل — وقفت";
        if ("NO_PACKAGE".equals(code)) return "مش قادر أتأكد من البرنامج اللي قدامي — وقفت";
        return "وقفت قبل ما أدوس: الحاجة دي مش حاجة آمنة للخطة";
    }
}
