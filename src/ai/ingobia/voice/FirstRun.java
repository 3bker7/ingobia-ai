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
        if ("a11y".equals(key)) {
            OemPath.Guide g = OemPath.forNeed(dict, skin, OemPath.A11Y, app);
            return g.missing ? "" : g.all();
        }
        if ("battery".equals(key)) {
            OemPath.Guide g = OemPath.forNeed(dict, skin, OemPath.BATTERY, app);
            return g.missing ? "" : g.all();
        }
        return "";   // the microphone is a permission dialog, not a settings path
    }
}
