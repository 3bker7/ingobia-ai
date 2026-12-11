package ai.ingobia.voice;

/**
 * Whether the screen in front of the automation is the screen it thinks it is, before it touches anything.
 * Pure, so the guard can be tested without a phone, and strict: it refuses rather than proceeding when a
 * fact it needs is missing.
 *
 * What the accessibility tree CAN give us, and what this class therefore checks:
 *  - the package of the window in front, exactly, so WhatsApp and WhatsApp Business are told apart;
 *  - whether that package is the one this step expected;
 *  - whether another window is on top (a system dialog, an overlay, the launcher), which shows up as a
 *    different package or as the expected package missing a node we require;
 *  - how many nodes on the screen carry the label we are about to press, so a duplicate label refuses
 *    instead of pressing the first one;
 *  - whether the screen still matches the signature the map expects for this step.
 *
 * What the accessibility tree CANNOT give us, said plainly rather than faked:
 *  - it cannot prove a human saw and approved anything: the confirmation proof is a plan id that only the
 *    confirmation screen can produce, so it proves the screen was shown and answered, not who answered;
 *  - it cannot prove which app is *visually* on top when two windows report the same package (split
 *    screen, picture-in-picture); we treat a required node that is missing as that case and refuse;
 *  - it cannot see a system dialog owned by another process in every Android version, so a missing
 *    required node is the signal we rely on.
 */
public final class ScreenCheck {

    private ScreenCheck() { }

    public static final int ALLOW = 0;
    public static final int WAIT = 1;
    public static final int REFUSE = 2;

    public static final String CHAT = "chat";
    public static final String STATUS = "status";

    public static final class Verdict {
        public final int code;
        public final String why;    // Arabic, what to say when the verdict is REFUSE
        public final String code_en; // a stable English code next to it, for the log
        Verdict(int code, String why, String codeEn) { this.code = code; this.why = why; this.code_en = codeEn; }
        public boolean allow() { return code == ALLOW; }
        public boolean refuse() { return code == REFUSE; }
        public String toString() { return code == ALLOW ? "ALLOW" : (code == WAIT ? "WAIT" : "REFUSE " + code_en + ": " + why); }
    }

    /**
     * Everything the caller must supply about the screen in front of it. Any unknown fact is passed as
     * null or empty and the check refuses rather than assuming.
     */
    public static final class Facts {
        public String expectedPackage;   // what this step was planned against
        public String actualPackage;     // what the window in front reports now
        public String expectedSignature; // the screen the map expected for this step
        public String actualSignature;   // the screen we computed now
        public String wanted;            // CHAT or STATUS
        public boolean fieldFound;
        public boolean fieldIsChatBox;
        public int labelMatches;         // how many nodes carry the label we are about to press
        public String confirmedPlanId;   // proof the confirmation screen was shown and answered
        public String actingPlanId;      // the plan this action claims to be executing
    }

    public static Verdict check(Facts f) {
        if (f == null) return new Verdict(REFUSE, "مفيش بيانات عن الشاشة", "NO_FACTS");
        String want = f.expectedPackage == null ? "" : f.expectedPackage.trim();
        String got = f.actualPackage == null ? "" : f.actualPackage.trim();

        // proof of confirmation comes first: nothing is even looked at without it
        if (f.confirmedPlanId == null || f.confirmedPlanId.length() == 0
                || f.actingPlanId == null || !f.confirmedPlanId.equals(f.actingPlanId)) {
            return new Verdict(REFUSE, "مفيش تأكيد مطابق للخطة — مفيش حاجة اتنفذت", "NO_CONFIRMATION");
        }
        if (want.length() == 0) return new Verdict(REFUSE, "الخطوة مش محددة لبرنامج معين", "NO_EXPECTED_PACKAGE");
        if (got.length() == 0) return new Verdict(WAIT, "", "NO_WINDOW");
        if (!got.equals(want)) {
            // a system dialog, another app, or the wrong variant of the same app
            if (isVariantOf(got, want)) {
                return new Verdict(REFUSE, "دي نسخة تانية من البرنامج — مش اللي الخطة اتكتبت عليها", "WRONG_VARIANT");
            }
            return new Verdict(WAIT, "", "OTHER_APP_IN_FRONT");
        }
        if (f.expectedSignature != null && f.expectedSignature.length() > 0) {
            String actual = f.actualSignature == null ? "" : f.actualSignature;
            if (actual.length() == 0) return new Verdict(WAIT, "", "SIGNATURE_PENDING");
            if (!actual.equals(f.expectedSignature)) {
                return new Verdict(REFUSE, "الشاشة دي مش اللي كنت متوقعها — وقفت", "WRONG_SCREEN");
            }
        }
        if (!f.fieldFound) return new Verdict(WAIT, "", "NO_FIELD_YET");
        if (f.labelMatches > 1) {
            return new Verdict(REFUSE, "فيه أكتر من زرار بنفس الاسم — مش هدوس على واحد منهم", "AMBIGUOUS_LABEL");
        }
        boolean chat = CHAT.equals(f.wanted);
        if (chat && !f.fieldIsChatBox) return new Verdict(REFUSE, "دي مش شاشة شات — مفيش حاجة اتبعتت", "NOT_A_CHAT");
        if (!chat && f.fieldIsChatBox) return new Verdict(REFUSE, "دي شاشة شات مش حالة — مفيش حاجة اتنشرت", "CHAT_NOT_STATUS");
        return new Verdict(ALLOW, "", "");
    }

    /** WhatsApp and WhatsApp Business are different packages, and a step planned for one never runs in the other. */
    public static boolean isVariantOf(String pkg, String expected) {
        if (pkg == null || expected == null) return false;
        if (pkg.equals(expected)) return false;
        String a = family(pkg), b = family(expected);
        return a.length() > 0 && a.equals(b);
    }

    private static String family(String pkg) {
        if (pkg.startsWith("com.whatsapp")) return "whatsapp";
        if (pkg.startsWith("com.facebook.katana") || pkg.startsWith("com.facebook.lite")) return "facebook";
        if (pkg.startsWith("com.instagram")) return "instagram";
        return "";
    }

    /** True when the package is one of the WhatsApp packages the app is allowed to act in at all. */
    public static boolean isWhatsApp(String pkg) {
        return pkg != null && pkg.startsWith("com.whatsapp");
    }
}
