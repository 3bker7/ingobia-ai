import ai.ingobia.voice.AppIndex;
public class AppMatch {
    static int bad = 0;
    static void m(String installed, String said, boolean want) {
        boolean got = AppIndex.matches(installed, said);
        if (got != want) bad++;
        System.out.println((got == want ? "OK   " : "BAD  ") + "matches(" + installed + ", " + said + ")=" + got);
    }
    public static void main(String[] a) {
        m("انستجرام", "انستجرام", true);
        m("انستجرام", "انستا", false);
        m("فيسبوك", "فيس", true);
        m("فيسبوك", "فيس بوك", true);
        m("كروم", "كرم", false);
        m("يوتيوب", "يوتوب", true);
        m("x", "y", false);
        m("نوت", "نت", false);
        m("واتساب", "واتس", true);
        m("ماسنجر", "ماسنج", true);
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
    }
}
