package ai.ingobia.voice;

/**
 * A command of the phone itself: the torch, the volume, the mute, the radios, the camera.
 *
 * <p>Owner finding, 17 December: the app understood «شغل الكشاف» and then went looking for a program with that
 * name, because a capability id is not a package name. «شغل الكشاف» ended at «مش لاقي تطبيق اسمه TORCH_ON», and
 * no line anywhere in the app switched the torch on - not in this version and not in any earlier one. The same
 * was true of the volume, the mute and the radios.
 *
 * <p>Two rules come out of that, both the owner's, and they are the whole of this class:
 * <ul>
 *   <li><b>one gate</b> - {@link #handles(String)} is read at the one place that looks a program up, so a
 *       capability id never reaches the app table; and an id nobody can run answers «مش بعرف أنفذها», never a
 *       program name it will not find;</li>
 *   <li><b>no id without a handler</b> - every id in {@link Utilities}'s table has a kind here, and
 *       {@code CapabilityTest} walks the table so a command added later without a handler fails the suite
 *       instead of shipping a press that does nothing.</li>
 * </ul>
 *
 * <p>This class holds the decision and the words; {@link CapabilityRun} holds the Android calls.
 */
public final class Capability {

    private Capability() { }

    /** No handler: the answer is «مش بعرف أنفذها», not a program lookup. */
    public static final String NONE = "";
    /** Switch it on or off: the torch. */
    public static final String TORCH = "TORCH";
    /** Answer what it is now: the torch's own state. */
    public static final String TORCH_STATE = "TORCH_STATE";
    /** The silent mode, and the question about it. */
    public static final String MUTE = "MUTE";
    public static final String MUTE_STATE = "MUTE_STATE";
    /** Change it: the volume up or down, and the mute. */
    public static final String VOLUME = "VOLUME";
    /** Open the panel: Android will not let an app toggle a radio on its own. */
    public static final String PANEL = "PANEL";
    /** The phone's camera app. */
    public static final String CAMERA = "CAMERA";
    /** The phone's own program behind the id: the alarm, the timer, the calculator. */
    public static final String APP = "APP";

    /** What runs this id, or {@link #NONE}. */
    public static String kind(String id) {
        if (id == null) return NONE;
        String v = id.trim();
        if (v.length() == 0) return NONE;
        if (Utilities.TORCH_ON.equals(v) || Utilities.TORCH_OFF.equals(v)) return TORCH;
        if (Utilities.TORCH_STATE.equals(v)) return TORCH_STATE;
        if (Utilities.VOLUME_UP.equals(v) || Utilities.VOLUME_DOWN.equals(v)) return VOLUME;
        if (Utilities.MUTE.equals(v) || Utilities.MUTE_OFF.equals(v)) return MUTE;
        if (Utilities.MUTE_STATE.equals(v)) return MUTE_STATE;
        if (Utilities.WIFI_ON.equals(v) || Utilities.WIFI_OFF.equals(v)) return PANEL;
        if (Utilities.BLUETOOTH_ON.equals(v) || Utilities.BLUETOOTH_OFF.equals(v)) return PANEL;
        if (Utilities.AIRPLANE_ON.equals(v) || Utilities.AIRPLANE_OFF.equals(v)) return PANEL;
        if (Utilities.DATA_ON.equals(v) || Utilities.DATA_OFF.equals(v)) return PANEL;
        if (Utilities.CAMERA.equals(v)) return CAMERA;
        if (Utilities.ALARM.equals(v) || Utilities.TIMER.equals(v) || Utilities.CALCULATOR.equals(v)
                || Utilities.CALENDAR.equals(v) || Utilities.SETTINGS.equals(v)) return APP;
        return NONE;
    }

    /** The gate: true when this is a command of the phone, which no program lookup may touch. */
    public static boolean handles(String id) {
        return !NONE.equals(kind(id));
    }

    /**
     * The phone's own program behind the id, in the words he uses: «المنبه» for the alarm.
     *
     * <p>Empty for an id that is not the phone's own program, so a caller can tell the two apart: an app is
     * opened by its name, and everything else is run here.
     */
    public static String appWord(String id) {
        if (!APP.equals(kind(id))) return "";
        return Utilities.word(id);
    }

    /**
     * What he hears after it happened.
     *
     * <p>The line says what was done, not that it was attempted: «ولّعت الكشاف» is said only when the phone
     * took the switch. A panel is not a change and never says one: the sentence says the app opened the panel
     * and that the press is his.
     */
    public static String said(String id) {
        String v = id == null ? "" : id.trim();
        if (Utilities.TORCH_ON.equals(v)) return "ولّعت الكشاف";
        if (Utilities.TORCH_OFF.equals(v)) return "طفيت الكشاف";
        if (Utilities.VOLUME_UP.equals(v)) return "عليت الصوت";
        if (Utilities.VOLUME_DOWN.equals(v)) return "وطيت الصوت";
        if (Utilities.MUTE.equals(v)) return "خليت الموبايل صامت";
        if (Utilities.MUTE_OFF.equals(v)) return "رجعت الصوت";
        if (Utilities.CAMERA.equals(v)) return "فتحت الكاميرا";
        String panel = Utilities.panelInstead(v);
        if (panel.length() > 0) return panel;
        return missing(v);
    }

    /** The honest answer when nothing can run this id: not a program name he will never find. */
    public static String missing(String id) {
        return "مش بعرف أنفذها";
    }

    /**
     * The class this id answers with, for the measurement: a switch is the thing itself, a question is an
     * answer, and a radio is refused because the app cannot do it alone.
     */
    public static String intent(String id) {
        String k = kind(id);
        if (TORCH.equals(k)) return "TORCH";
        if (VOLUME.equals(k) || MUTE.equals(k)) return "VOLUME";
        if (CAMERA.equals(k) || APP.equals(k)) return "OPEN";
        if (TORCH_STATE.equals(k) || MUTE_STATE.equals(k)) return "STATE";
        if (PANEL.equals(k)) return "CANNOT";
        return "";
    }
}
