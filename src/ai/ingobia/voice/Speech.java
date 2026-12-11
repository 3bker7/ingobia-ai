package ai.ingobia.voice;

/**
 * Whether this phone can hear Arabic without the internet, said plainly and never assumed.
 *
 * The whole promise is that it works offline. That depends on one thing the app cannot install for him: a
 * recogniser that knows Arabic and lives on the phone. There are two ways to have one — the phone's own
 * on-device recogniser, which only newer Android versions report, or the app's own downloaded pack — and the
 * honest answer is sometimes «مش متأكد», which is better than a yes that turns out to be no on his phone.
 */
public final class Speech {

    public static final int PACK_OK = 0;        // the app's own pack is here
    public static final int PACK_DEVICE = 1;    // the phone reports its own on-device Arabic
    public static final int PACK_UNKNOWN = 2;   // too old to report it: we do not know
    public static final int PACK_MISSING = 3;   // reported, and it is not there

    public static final String MODE_OFFLINE = "السماع من غير نت";
    public static final String MODE_ONLINE = "السماع بالنت";
    public static final String MODE_UNKNOWN = "السماع مش متأكد منه";

    public static final class State {
        public final int kind;
        public final String sentence;   // what he is told, one sentence
        public final String mode;       // the mode the app is in
        public final String code;       // what the report carries
        State(int kind, String sentence, String mode, String code) {
            this.kind = kind; this.sentence = sentence; this.mode = mode; this.code = code;
        }
        public boolean offline() { return kind == PACK_OK || kind == PACK_DEVICE; }
    }

    private Speech() { }

    /**
     * @param packReady  the app's own Arabic pack is downloaded and unpacked
     * @param deviceSays the phone reports an on-device recogniser (only asked on versions that have the API)
     * @param sdk        the phone's Android version
     */
    public static State of(boolean packReady, boolean deviceSays, int sdk) {
        if (packReady) {
            return new State(PACK_OK, "السماع من غير نت — الحزمة العربية على تليفونك", MODE_OFFLINE, "PACK_APP");
        }
        if (sdk >= 33 && deviceSays) {
            return new State(PACK_DEVICE, "تليفونك بيعرف يسمع عربي من غير نت", MODE_OFFLINE, "PACK_DEVICE");
        }
        if (sdk < 33) {
            return new State(PACK_UNKNOWN,
                    "تليفونك أقدم من إنه يقولنا إذا كان فيه سماع عربي من غير نت — نزّل الحزمة من البرنامج وهيبقى مضمون",
                    MODE_UNKNOWN, "PACK_UNKNOWN");
        }
        return new State(PACK_MISSING,
                "مفيش سماع عربي من غير نت على تليفونك — يعني الفهم محتاج نت، ومن غيره هيقف ويقولك",
                MODE_ONLINE, "PACK_MISSING");
    }

    /**
     * The shortest real way to get the pack. There is exactly one that exists today: the app's own download
     * button. No settings path is invented for it, and the dictionary is not stretched to cover something it
     * has no row for.
     */
    public static String installPath(boolean packReady) {
        if (packReady) return "";
        return "أقصر طريق: زرار «نزّل حزمة العربي» في آخر الإعدادات — ٣٠.٧ ميجا، وبعدها السماع من غير نت";
    }

    /** What the app says about its mode in one line, for the log and the report. */
    public static String modeLine(State s) {
        if (s == null) return "";
        return s.mode + " (" + s.code + ")";
    }
}
