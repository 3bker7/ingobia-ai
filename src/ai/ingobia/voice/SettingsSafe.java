package ai.ingobia.voice;

/**
 * Row 13: what the app may change inside the phone's own settings, written down, and everything else refused.
 *
 * <p>He asked for this on 11 December (11:21): the app should go into the phone's settings and change things for
 * him. Settings is a different surface from inside an app, and the risks are different: the wifi, the bluetooth,
 * the accounts. So the list comes before the code that walks the screens, and it is a closed list: what is not on
 * it is refused, not attempted.
 *
 * <p>Three rules, and they are the whole of this class:
 * <ul>
 *   <li><b>closed</b> - an id that is not in {@link #ALLOWED} is refused, including one this app never heard of;</li>
 *   <li><b>said before it happens</b> - every allowed change has a sentence that names what will change, and it is
 *       shown and confirmed first; there is no silent change;</li>
 *   <li><b>never these</b> - accounts, a reset or an erase, developer options, an app's permissions, and the lock
 *       screen are refused with their own reason even if a phrase points at them.</li>
 * </ul>
 *
 * <p>The radios are the same ids {@link Utilities} already acts on, so a capability and a settings change cannot
 * drift apart into two names for one thing.
 */
public final class SettingsSafe {

    private SettingsSafe() { }

    /** The changes that are allowed, with the sentence he is shown before each one. Closed: nothing else. */
    public static final String[][] ALLOWED = {
            {Utilities.WIFI_ON, "هشغّل الواي فاي"},
            {Utilities.WIFI_OFF, "هقفل الواي فاي"},
            {Utilities.BLUETOOTH_ON, "هشغّل البلوتوث"},
            {Utilities.BLUETOOTH_OFF, "هقفل البلوتوث"},
            {Utilities.AIRPLANE_ON, "هشغّل وضع الطيران — مكالماتك هتقف"},
            {Utilities.AIRPLANE_OFF, "هقفل وضع الطيران"},
            {Utilities.DATA_ON, "هشغّل بيانات الموبايل"},
            {Utilities.DATA_OFF, "هقفل بيانات الموبايل"},
            {Utilities.VOLUME_UP, "هعلّي الصوت"},
            {Utilities.VOLUME_DOWN, "هوطّي الصوت"},
            {Utilities.MUTE, "هكتم الصوت"}
    };

    /** What is refused by name, with the reason, because a phrase could otherwise point at it. */
    public static final String[][] REFUSED = {
            {"ACCOUNTS", "الحسابات مش هلمسها — دي حاجة تخصك انت"},
            {"RESET", "مسح البيانات أو إعادة الضبط مش هعملها"},
            {"DEVELOPER", "خيارات المطور مش هلمسها"},
            {"PERMISSIONS", "أذونات التطبيقات تتغير من إيدك انت"},
            {"LOCK", "قفل الشاشة والبصمة مش هلمسهم"}
    };

    /** Whether this change may be made at all. */
    public static boolean allowed(String id) {
        return label(id).length() > 0;
    }

    /** The sentence shown before the change. Empty when the change is not allowed. */
    public static String confirmLine(String id) {
        return label(id);
    }

    /** Why it is refused, in his words. Empty when the change is allowed. */
    public static String refusal(String id) {
        if (id == null || id.length() == 0) return "مش فاهم تغيير إيه — مش هعمل حاجة";
        if (allowed(id)) return "";
        for (int i = 0; i < REFUSED.length; i++) {
            if (REFUSED[i][0].equals(id)) return REFUSED[i][1];
        }
        return "التغيير ده مش في الليستة اللي مسموح بيها — مش هعمله";
    }

    /** Every allowed change needs his press. There is no exception, so this is not a parameter anywhere. */
    public static boolean needsConfirm() { return true; }

    private static String label(String id) {
        if (id == null) return "";
        for (int i = 0; i < ALLOWED.length; i++) {
            if (ALLOWED[i][0].equals(id)) return ALLOWED[i][1];
        }
        return "";
    }
}
