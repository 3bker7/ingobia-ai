package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The first two minutes on his phone, in the order that matters: the accessibility service, the microphone,
 * and the battery exemption.
 *
 * Two rules make this worth having. Each item says done or not done from what the app can actually see — the
 * service being connected, the permission being granted, the battery exemption being reported by the system —
 * never from a button he pressed. And where the app cannot be sure, it says what it sees rather than guessing:
 * a service that is not connected is «مش شغالة دلوقتي», which is true, and not «مقفولة», which may not be.
 */
public final class FirstRun {

    public static final int DONE = 0, NOT_DONE = 1, UNSURE = 2;

    public static final class Item {
        public final String key;
        public final String name;
        public final int state;
        public final String line;
        Item(String key, String name, int state, String line) {
            this.key = key; this.name = name; this.state = state; this.line = line;
        }
        public boolean done() { return state == DONE; }
    }

    private FirstRun() { }

    /**
     * @param serviceConnected the accessibility service is connected right now
     * @param micGranted       the microphone permission is granted
     * @param batteryExempt    the system says this app is exempt from battery optimisation
     */
    public static List<Item> items(boolean serviceConnected, boolean micGranted, boolean batteryExempt) {
        List<Item> out = new ArrayList<Item>();
        out.add(new Item("a11y", "خدمة الوصول",
                serviceConnected ? DONE : NOT_DONE,
                serviceConnected ? "شغالة — أقدر أقرا الشاشة وأنشر الحالة"
                        : "مش شغالة دلوقتي — من غيرها مفيش نشر حالة ومفيش قراية شاشة"));
        out.add(new Item("mic", "المايك",
                micGranted ? DONE : NOT_DONE,
                micGranted ? "مسموح — بسمعك" : "مقفول — من غير إذنه مش هسمع حاجة"));
        out.add(new Item("battery", "إعفاء البطارية",
                batteryExempt ? DONE : NOT_DONE,
                batteryExempt ? "متعمل — النظام مش هيقفل الخدمة"
                        : "مش متعمل — النظام ممكن يقفل الخدمة لما الشاشة تقفل"));
        return out;
    }

    public static final int PACK_NONE = 0;      // nothing to say about the pack on this card
    public static final int PACK_DOWNLOAD = 1;  // the download comes first
    public static final int PACK_CANNOT = 2;    // the pack cannot work on this phone: say so, no button

    /**
     * What the first-run card says about the pack. A phone too old to report an on-device Arabic
     * recogniser (Speech.PACK_UNKNOWN) is the one state where the app cannot say it hears Arabic offline,
     * and the pack is the only certain way there. The download comes first only when the engine in this
     * app can actually load: offering the download to a phone that cannot run it spends his data on nothing.
     */
    public static int packBlock(int speechKind, boolean packReady, boolean engineFits) {
        if (packReady) return PACK_NONE;
        if (!engineFits) return speechKind == Speech.PACK_UNKNOWN ? PACK_CANNOT : PACK_NONE;
        return speechKind == Speech.PACK_UNKNOWN ? PACK_DOWNLOAD : PACK_NONE;
    }

    /** True when the download is the first thing on the card. */
    public static boolean packFirst(int speechKind, boolean packReady, boolean engineFits) {
        return packBlock(speechKind, packReady, engineFits) == PACK_DOWNLOAD;
    }

    /** The headline of that block, size included, because the size is the question he will ask. */
    public static final String PACK_TITLE = "نزّل حزمة العربي — " + PackRules.MB_LINE;

    /** How big, that it is one time, and what changes after it. Empty when the block must not show. */
    public static String packLine(int speechKind, boolean packReady) {
        return packLine(speechKind, packReady, true);
    }

    /** The same, for a caller that knows whether this phone's engine can load the pack at all. */
    public static String packLine(int speechKind, boolean packReady, boolean engineFits) {
        if (!packFirst(speechKind, packReady, engineFits)) return "";
        // the measured numbers, because the first sentence he reads must not be wrong: the parts are 104.4 MB,
        // they take 302 MB on the phone once unpacked, and the install needs about 510 MB free while it runs
        return "بتنزّل " + PackRules.MB_LINE + " مرة واحدة بس، وبتاخد " + PackRules.ON_PHONE_LINE
                + " على تليفونك بعد ما تتفك، ومحتاجة حوالي " + PackRules.NEEDS_FREE_LINE
                + " فاضية وقت التنزيل. بعد كده البرنامج بيسمعك من غير نت، والفهم بيشتغل ونت مقفول —"
                + " ومن غيرها السماع على تليفونك مش مضمون.";
    }

    /** The one thing that must be done before anything else works, or "" when it is done. */
    public static String blockedLine(List<Item> items) {
        if (items == null) return "";
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if ("a11y".equals(it.key) && !it.done()) {
                return "لحد ما خدمة الوصول تشتغل: مفيش نشر حالة، ومفيش قراية شاشة، ومفيش تعلم من البرامج";
            }
        }
        return "";
    }

    /** How many of the three are done, for the one-line summary and for the report. */
    public static int doneCount(List<Item> items) {
        int n = 0;
        if (items == null) return 0;
        for (int i = 0; i < items.size(); i++) if (items.get(i).done()) n++;
        return n;
    }

    /** The line at the top of the checklist: what is left, or that it is all done. */
    public static String summary(List<Item> items) {
        int done = doneCount(items);
        int total = items == null ? 0 : items.size();
        if (done == total) return "كله تمام — التلاتة شغالين";
        return Calc.toArabicDigits("" + (total - done)) + " من " + Calc.toArabicDigits("" + total) + " لسه";
    }

    /** For the report: which of the three are on, as one code. */
    public static String code(List<Item> items) {
        StringBuilder sb = new StringBuilder("FIRST");
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                Item it = items.get(i);
                sb.append('_').append(it.done() ? "1" : "0");
            }
        }
        return sb.toString();
    }

    /** The settings path for an item, from the dictionary where a row exists, and never invented. */
    public static String path(Dict dict, String skin, String key, String app) {
        return path(dict, Device.of("", "", skin == null ? "" : skin, 0, ""), key, app);
    }

    /** The same, for the phone the app is actually on: a row written for his model wins, then his skin. */
    public static String path(Dict dict, Device device, String key, String app) {
        if ("a11y".equals(key)) {
            OemPath.Guide g = OemPath.forDevice(dict, device, OemPath.A11Y, app);
            return g.missing ? "" : g.all();
        }
        if ("battery".equals(key)) {
            OemPath.Guide g = OemPath.forDevice(dict, device, OemPath.BATTERY, app);
            return g.missing ? "" : g.all();
        }
        return "";   // the microphone is a permission dialog, not a settings path
    }
}
