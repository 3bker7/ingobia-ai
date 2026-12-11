package ai.ingobia.voice;

/**
 * Whether the screen in front of the automation is the screen it thinks it is. Pure, so the rule that
 * decides "right package, right screen, field belongs to that screen" can be tested without a phone.
 * The accessibility service only obeys the verdict; it never decides for itself.
 */
public final class ScreenCheck {

    private ScreenCheck() { }

    public static final int ALLOW = 0;   // go ahead: every check passed
    public static final int WAIT = 1;    // not there yet: keep looking, say nothing to him
    public static final int REFUSE = 2;  // wrong place: stop, and say why in Arabic

    public static final String CHAT = "chat";
    public static final String STATUS = "status";

    /** The answer, with the Arabic sentence to say when the verdict is REFUSE. */
    public static final class Verdict {
        public final int code;
        public final String why;
        Verdict(int code, String why) { this.code = code; this.why = why; }
        public boolean allow() { return code == ALLOW; }
        public boolean refuse() { return code == REFUSE; }
        public String toString() { return code == ALLOW ? "ALLOW" : (code == WAIT ? "WAIT" : "REFUSE: " + why); }
    }

    /**
     * @param expectedPackage  «com.whatsapp» (or «com.whatsapp.w4b»)
     * @param actualPackage    what the window in front reports, may be null
     * @param wanted           CHAT or STATUS: which screen the flow needs
     * @param fieldFound       a text field is on screen
     * @param fieldIsChatBox   that field carries a chat hint («رسالة» / «message»)
     */
    public static Verdict check(String expectedPackage, String actualPackage, String wanted,
                                boolean fieldFound, boolean fieldIsChatBox) {
        String pkg = actualPackage == null ? "" : actualPackage;
        if (pkg.length() == 0) return new Verdict(WAIT, "");
        if (!pkg.startsWith("com.whatsapp")) {
            // the app is not even in front: open it, but never type into whatever is
            return new Verdict(WAIT, "");
        }
        if (!fieldFound) return new Verdict(WAIT, "");
        boolean chat = CHAT.equals(wanted);
        if (chat && !fieldIsChatBox) {
            return new Verdict(REFUSE, "دي مش شاشة شات — مفيش حاجة اتبعتت");
        }
        if (!chat && fieldIsChatBox) {
            return new Verdict(REFUSE, "دي شاشة شات مش حالة — مفيش حاجة اتنشرت");
        }
        return new Verdict(ALLOW, "");
    }

    /** True when the package is one of the WhatsApp packages the app is allowed to act in. */
    public static boolean isWhatsApp(String pkg) {
        return pkg != null && (pkg.startsWith("com.whatsapp"));
    }
}
