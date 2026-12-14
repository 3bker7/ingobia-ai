package ai.ingobia.voice;

/**
 * The single gate every general touch passes: a tap anywhere, a swipe, a long press, back, typing, opening.
 *
 * Generality is where safety stops being free. A route taps one control it learned; a general tap can land on
 * anything, so the gate asks the same questions every time and answers in one word, with a sentence for him:
 * is there a screen and did the walk finish; is the app in front the app the plan named; is the thing under the
 * point identified, visible, enabled and the same on two reads; is it a password field or a screen that handles
 * money; is this irreversible, and has he confirmed this exact action with a token.
 *
 * Nothing here touches Android. The caller supplies two reads and a target; this decides.
 */
public final class Touch {

    public static final int TAP = 0, TAP_POINT = 1, SWIPE = 2, SCROLL = 3, LONG_PRESS = 4, BACK = 5, TYPE = 6, OPEN = 7;

    public static final int OK = 0, NO_SCREEN = 1, INCOMPLETE_SCREEN = 2, WRONG_APP = 3, NO_TARGET = 4,
            NOT_VISIBLE = 5, DISABLED = 6, MOVING = 7, PASSWORD_FIELD = 8, NOT_EDITABLE = 9,
            MONEY_SCREEN = 10, NEEDS_CONFIRM = 11, EMPTY_TEXT = 12;

    /**
     * What a dispatched gesture actually did. Separate from the gate codes above on purpose: the gate decides
     * whether to act, these say whether the act happened, and conflating them is how "unverified" becomes "done".
     */
    public static final int RAN = 20, CANCELLED = 21, REFUSED = 22, TIMEOUT = 23, NO_SERVICE = 24;

    public static final long LONG_PRESS_MS = 700L;
    public static final long TAP_MS = 60L;
    public static final int SCROLL_FRACTION = 2;

    private Touch() { }

    /** True for the actions that cannot be taken back. A general tap counts: it can land on "send". */
    public static boolean irreversible(int kind) {
        return kind == TAP || kind == TAP_POINT || kind == LONG_PRESS;
    }

    public static int decide(int kind, String expectedPkg, Screen now, Screen before, Screen.Node target,
                             boolean irreversible, boolean confirmed, boolean moneyScreen) {
        if (moneyScreen) return MONEY_SCREEN;
        if (kind == OPEN) return OK;
        if (now == null || now.count() == 0) return NO_SCREEN;
        if (expectedPkg != null && expectedPkg.length() > 0 && !expectedPkg.equals(now.pkg)) return WRONG_APP;
        if (kind == BACK) return OK;
        if (kind == TYPE) {
            if (target == null) return NO_TARGET;
            if (target.password) return PASSWORD_FIELD;
            if (!target.editable) return NOT_EDITABLE;
            if (!target.visible) return NOT_VISIBLE;
            if (before != null && !now.settledWith(before)) return MOVING;
            return OK;
        }
        if (kind == SWIPE || kind == SCROLL) return OK;
        if (target == null) return NO_TARGET;
        if (!target.visible) return NOT_VISIBLE;
        if (!target.enabled) return DISABLED;
        // a tap that cannot be taken back needs two reads: without a prior read there is nothing to compare with,
        // so "the screen did not move" is an assumption rather than a check, and the answer is to wait
        if (irreversible && before == null) return MOVING;
        if (before != null && !now.settledWith(before)) return MOVING;
        if (irreversible && !confirmed) return NEEDS_CONFIRM;
        return OK;
    }

    /** A point tap: the target is whatever the point lands on, and a point over nothing needs a complete read. */
    public static int decidePoint(String expectedPkg, Screen now, Screen before, int x, int y,
                                  boolean irreversible, boolean confirmed, boolean moneyScreen) {
        if (moneyScreen) return MONEY_SCREEN;
        if (now == null || now.count() == 0) return NO_SCREEN;
        if (expectedPkg != null && expectedPkg.length() > 0 && !expectedPkg.equals(now.pkg)) return WRONG_APP;
        Screen.Node under = now.at(x, y);
        if (under == null) {
            if (!now.complete) return INCOMPLETE_SCREEN;
            if (irreversible && before == null) return MOVING;
            return irreversible && !confirmed ? NEEDS_CONFIRM : OK;
        }
        return decide(TAP_POINT, expectedPkg, now, before, under, irreversible, confirmed, false);
    }

    /** What he reads when the gate refuses. Every refusal has a sentence; a silent stop is not allowed. */
    public static String said(int reason) {
        if (reason == OK) return "";
        if (reason == NO_SCREEN) return "مش قادر أشوف الشاشة دلوقتي";
        if (reason == INCOMPLETE_SCREEN) return "الشاشة كبيرة ومشفتش كلها — مش هدوس على حاجة مش شايفها";
        if (reason == WRONG_APP) return "البرنامج اللي قدامي مش اللي كنت متوقعه";
        if (reason == NO_TARGET) return "مش لاقي الحاجة اللي هدوس عليها";
        if (reason == NOT_VISIBLE) return "الحاجة دي مش ظاهرة على الشاشة";
        if (reason == DISABLED) return "الحاجة دي مقفولة دلوقتي";
        if (reason == MOVING) return "الشاشة بتتحرك — هستنى لحد ما تثبت";
        if (reason == PASSWORD_FIELD) return "ده مكان باسورد — مش هكتب فيه";
        if (reason == NOT_EDITABLE) return "المكان ده مش بيتكتب فيه";
        if (reason == MONEY_SCREEN) return "شاشة فيها فلوس — مش هلمسها";
        if (reason == NEEDS_CONFIRM) return "محتاج تأكيد قبل الحاجة دي";
        if (reason == EMPTY_TEXT) return "مفيش كلام أكتبه";
        return "مش هعملها";
    }

    public static String code(int kind, int reason) {
        String k = kind == TAP ? "tap" : kind == TAP_POINT ? "point" : kind == SWIPE ? "swipe"
                : kind == SCROLL ? "scroll" : kind == LONG_PRESS ? "long" : kind == BACK ? "back"
                : kind == TYPE ? "type" : kind == OPEN ? "open" : "?";
        return k + ":" + (reason == OK ? "ok" : String.valueOf(reason));
    }

    /** A short description of what will happen, shown before it happens. */
    public static String describe(int kind, Screen.Node target, String text) {
        if (kind == OPEN) return "هفتح البرنامج";
        if (kind == BACK) return "هرجع لورا";
        if (kind == SWIPE) return "هسحب الشاشة";
        if (kind == SCROLL) return "هنزل تحت";
        if (kind == LONG_PRESS) return "هضغط ضغطة طويلة" + on(target);
        if (kind == TYPE) return "هكتب «" + (text == null ? "" : text) + "»" + on(target);
        return "هدوس" + on(target);
    }

    private static String on(Screen.Node n) {
        if (n == null) return "";
        String label = n.label();
        return label.length() == 0 ? "" : " على «" + label + "»";
    }
}
