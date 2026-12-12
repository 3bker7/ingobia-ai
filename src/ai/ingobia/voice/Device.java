package ai.ingobia.voice;

/**
 * The phone this app is running on, as the app needs to know it: the model he would read off the box,
 * the skin, and the Android version.
 *
 * The settings paths in the dictionary are written per skin, and some of them can be written per model.
 * A path for the wrong phone is worse than no path, because he follows it with his own finger, so the
 * model is carried here and every guide says how sure it is that this path is his own.
 */
public final class Device {

    public final String model;
    public final String manufacturer;
    public final String brand;
    public final String skin;
    public final String release;
    public final int sdk;

    public Device(String model, String manufacturer, String brand, String release, int sdk) {
        this(model, manufacturer, brand, release, sdk, null);
    }

    private Device(String model, String manufacturer, String brand, String release, int sdk, String skin) {
        this.model = model == null ? "" : model.trim();
        this.manufacturer = manufacturer == null ? "" : manufacturer.trim();
        this.brand = brand == null ? "" : brand.trim();
        this.release = release == null ? "" : release.trim();
        this.sdk = sdk;
        this.skin = skin != null ? skin : OemPath.skin(this.manufacturer, this.brand);
    }

    /**
     * A phone known only by its skin, for the callers that hold a skin name and nothing else. It is a
     * weaker device on purpose: no model means every guide says its path is the skin's, not his own.
     */
    public static Device skinOnly(String skin) {
        return new Device("", "", "", "", 0, skin == null ? "" : skin);
    }

    /** Built from what the system reports, in one place, so the app and the tests agree on the shape. */
    public static Device of(String model, String manufacturer, String brand, int sdk, String release) {
        return new Device(model, manufacturer, brand, release, sdk);
    }

    /** Changes when anything that could change the answer changes: the phone, or Android on it. */
    public String stamp() {
        return model + "|" + skin + "|" + sdk + "|" + release;
    }

    /** What he is told about his own phone, in one line. */
    public String line() {
        String m = model.length() == 0 ? "تليفون مش معروف" : model;
        String s = skin.length() == 0 ? "سكين مش معروف" : skin;
        return m + " · " + s + " · أندرويد " + Calc.toArabicDigits(release.length() == 0 ? "?" : release);
    }

    /** The same in a code, for the report and the log. */
    public String code() {
        return "DEVICE " + (model.length() == 0 ? "?" : model) + " / " + (skin.length() == 0 ? "?" : skin)
                + " / sdk" + sdk;
    }

    /** True when this is the same phone and the same Android it was when it was written down. */
    public boolean sameAs(Device other) {
        return other != null && stamp().equals(other.stamp());
    }
}
