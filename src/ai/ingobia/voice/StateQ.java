package ai.ingobia.voice;

/**
 * The questions about the phone's own connections, and what the answer says.
 *
 * <p>Owner order (Muse's state table, 17 December): the wifi, the bluetooth, the data and the battery were in no
 * family at all, so «الواي فاي مش بيوصل» came back as «مش فاهم» and «البطارية بتخلص بسرعة» as a search. A question
 * about the phone is answered from the phone, and a description of a state is a question: a man saying the wifi
 * will not connect is asking why, and «مش فاهم» is the worst answer the app has.
 *
 * <p>This class decides which state the sentence is about and what to say. The reading is in
 * {@link CapabilityRun} (ConnectivityManager and BatteryManager), so the words can be tested without a phone.
 */
public final class StateQ {

    private StateQ() { }

    public static final String WIFI = "WIFI";
    public static final String BT = "BT";
    public static final String DATA = "DATA";
    public static final String BATTERY = "BATTERY";
    public static final String CHARGING = "CHARGING";
    /** The alarms already set on the phone: a question about them is not a new alarm. */
    public static final String ALARM = "ALARM";

    static final String[] WIFI_WORDS = {"الواي فاي", "الوايفاي", "واي فاي", "الوايفاى", "wifi"};
    static final String[] BT_WORDS = {"البلوتوث", "بلوتوث", "bluetooth"};
    static final String[] DATA_WORDS = {"النت", "نت", "الداتا", "داتا", "البيانات", "بيانات", "الانترنت"};
    static final String[] BATTERY_WORDS = {"البطارية", "بطارية", "الشحن", "الشاحن", "البطاريه"};
    static final String[] ALARM_WORDS = {"المنبه", "منبه", "المنبهات", "منبهات", "المنبهين"};
    /** A verb that sets an alarm makes it a request, not a question about the ones already set. */
    static final String[] SETTING = {"نبهني", "نبهنى", "صحيلي", "صحيني", "صحينى", "حط", "ضيف", "اعمل", "ظبط", "اضبط"};
    /** The words that make it a question or a complaint, not a request to switch something. */
    static final String[] ASKING = {"مش", "مش_بيوصل", "واقع", "بيقطع", "ضعيف", "بطيء", "بيخلص", "بتخلص",
            "كام", "قد", "فاضل", "بیشحن", "بيشحن", "شغال", "مقفول", "مفتوح", "ولا", "لأ", "ليه", "ازاي", "إزاي",
            "حالة", "فيه"};
    /** A verb that asks for a change keeps the request a request. */
    static final String[] CHANGING = {"شغل", "اقفل", "اطفي", "طفي", "وصل", "افصل", "علي", "وطي", "زود"};

    /** Which state the sentence is about, or empty when it is about none of them. */
    public static String which(String said) {
        String[] w = words(said);
        if (w.length == 0) return "";
        for (int i = 0; i < CHANGING.length; i++) {
            if (w[0].equals(NameSlot.norm(Normalize.of(CHANGING[i])))) return "";
        }
        boolean asking = false;
        for (int i = 0; i < w.length; i++) {
            for (int k = 0; k < ASKING.length; k++) {
                if (w[i].equals(NameSlot.norm(Normalize.of(ASKING[k])))) { asking = true; break; }
            }
            if (asking) break;
        }
        for (int i = 0; i < w.length; i++) {
            for (int k = 0; k < SETTING.length; k++) {
                if (w[i].equals(NameSlot.norm(Normalize.of(SETTING[k])))) return "";
            }
        }
        // «المنبه بتاع ٧ الصبح شغال» is a question about the alarm he set, and the app set another one (17 December)
        if (has(w, ALARM_WORDS) && asking) return ALARM;
        boolean battery = has(w, BATTERY_WORDS);
        if (battery && (has(w, new String[]{"الشاحن", "بيشحن", "بیشحن", "بشحن"}))) return CHARGING;
        if (battery && asking) return BATTERY;
        if (has(w, WIFI_WORDS) && asking) return WIFI;
        if (has(w, BT_WORDS) && asking) return BT;
        if (has(w, DATA_WORDS) && asking) return DATA;
        return "";
    }

    /** The answer, from what the phone reports. */
    public static String line(String which, boolean wifiOn, boolean btOn, boolean dataOn, int battery, boolean charging) {
        if (WIFI.equals(which)) {
            return wifiOn ? "الواي فاي شغال — لو مش بيوصل، جرب تقفله وتشغله تاني"
                    : "الواي فاي مقفول — تشغله من اللوحة";
        }
        if (BT.equals(which)) return btOn ? "البلوتوث شغال" : "البلوتوث مقفول";
        if (DATA.equals(which)) return dataOn ? "النت شغال على التليفون" : "النت مقفول";
        if (BATTERY.equals(which)) return battery < 0 ? "مش عارف أقرا البطارية" : "البطارية على " + battery + " في المية";
        if (CHARGING.equals(which)) {
            if (charging) return "التليفون بيشحن دلوقتي";
            return "التليفون مش بيشحن — شوف الشاحن والكابل";
        }
        return "";
    }

    static String[] words(String said) {
        if (said == null) return new String[0];
        String t = NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", "").trim();
        return t.length() == 0 ? new String[0] : t.split("\\s+");
    }

    static boolean has(String[] w, String[] list) {
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < w.length; i++) { if (i > 0) joined.append(' '); joined.append(w[i]); }
        String whole = joined.toString();
        for (int k = 0; k < list.length; k++) {
            String t = NameSlot.norm(Normalize.of(list[k]));
            // a name of two words («الواي فاي») is compared as words, not as one token: comparing token by token
            // never matched it, so the wifi was in no family at all (17 December)
            if (t.indexOf(' ') >= 0) {
                if ((" " + whole + " ").indexOf(" " + t + " ") >= 0) return true;
                continue;
            }
            for (int i = 0; i < w.length; i++) if (w[i].equals(t)) return true;
        }
        return false;
    }
}
