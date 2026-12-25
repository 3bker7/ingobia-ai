import ai.ingobia.voice.ArabicText;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * Every app name he says, with every verb: 60 sentences, and 14 names the recogniser mangles.
 *
 * <p>Swept on 20 December. Two classes were wrong. A name of two words was cut to its first one, so «اقفل الالة الحاسبة»
 * took him home and told him «الاله» was still open, and «اقفل تيك توك» was not a close at all. And a request to install
 * a program was answered «مفهمتش», or with silence at all. The test holds both: no sentence ends in silence, a close
 * names the program he said, and an install is refused out loud.
 */
public class AppVerbSweepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    /**
     * The name the app says it acted on, and whether that name is the one he said.
     *
     * <p>main, 25 December: «أي مِرور بيقلّد نص المسار هو مِرور بيكذب». This test used to ask whether the detail
     * <em>contained</em> the wanted name, folded with ة→ه only. Two ways that lies: a substring is not a name
     * («يوتيوب» is inside «يوتيوب ميوزك», so closing the music app would pass as closing YouTube), and a fold written
     * by hand is not the reader's fold. The name is now read out of the detail and compared with the app's own fold,
     * as a whole name.
     */
    static String named(String d) {
        String s = d == null ? "" : d;
        if (s.startsWith("home=")) s = s.substring(5);
        else if (s.startsWith("app=")) s = s.substring(4);
        int k = s.indexOf(" say=");
        if (k >= 0) s = s.substring(0, k);
        return s.trim();
    }

    /** Whether the detail names this program - the whole name, folded the way the app folds. */
    static boolean names(String d, String app) {
        return ArabicText.normText(named(d)).equals(ArabicText.normText(app));
    }

    static final String[] VERBS = {"افتح ", "شغل ", "اقفل ", "نزل ", "شيل "};
    static final String[] APPS = {"يوتيوب", "واتساب", "فيسبوك", "تيك توك", "انستجرام", "تليجرام", "سي شارب",
            "جيميل", "خرايط", "الكاميرا", "الالة الحاسبة", "برنامج مش موجود خالص"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        int n = 0, silent = 0, cut = 0;
        for (int v = 0; v < VERBS.length; v++) {
            for (int i = 0; i < APPS.length; i++) {
                String said = VERBS[v] + APPS[i];
                n++;
                String got = ShippedPath.act(said, true, true, new String[1]);
                if ("NOTHING".equals(got) || got.length() == 0) { silent++; System.out.println("BAD  silence: «" + said + "»"); continue; }
                if (!"HOME".equals(got)) continue;
                String d = ShippedPath.detail(said);
                // a close names the program he said, not the first word of its name
                if (!names(d, APPS[i])) { cut++; System.out.println("BAD  names another program: «" + said + "» " + d); }
            }
        }
        t(silent == 0, "none of the " + n + " ends in silence (" + silent + " did)");
        t(cut == 0, "a close names the program he said (" + cut + " named something else)");

        String d1 = ShippedPath.detail("اقفل الالة الحاسبة");
        t(names(d1, "الالة الحاسبة"), "«اقفل الالة الحاسبة» names both words: " + d1);
        // the trap the old comparison could not see: a name inside a longer name is not that name
        String yt = ShippedPath.detail("اقفل يوتيوب ميوزك");
        t(names(yt, "يوتيوب ميوزك"), "«اقفل يوتيوب ميوزك» names the program he said: " + yt);
        t(!names(yt, "يوتيوب"), "closing «يوتيوب ميوزك» is not closing «يوتيوب»: " + yt);
        t("HOME".equals(ShippedPath.act("اقفل تيك توك", true, true, new String[1])), "«اقفل تيك توك» is a close, not a question");

        // an install is refused out loud, never asked about and never silent
        int inst = 0, instOk = 0, unknownAsked = 0;
        for (int i = 0; i < APPS.length; i++) {
            String said = "نزل " + APPS[i];
            inst++;
            String got = ShippedPath.act(said, true, true, new String[1]);
            String d = ShippedPath.detail(said);
            if ("CANNOT".equals(got) && d.indexOf("مش بعرف أنزّل برامج") >= 0) { instOk++; continue; }
            // a name the app has never heard of («سي شارب») is not a program it can name, and asking is not silence:
            // it is counted apart, not as a refusal it should have made
            if ("ASK".equals(got) && !KnownApps.names(APPS[i])) { unknownAsked++; continue; }
            System.out.println("BAD  install not refused out loud: «" + said + "» " + got + " " + d);
        }
        t(instOk + unknownAsked == inst, "every install request is refused out loud, or asked about when the name is "
                + "one the app has never heard of (" + instOk + " refused, " + unknownAsked + " asked, of " + inst + ")");
        t(!"CANNOT".equals(ShippedPath.act("نزل السوق", true, true, new String[1])),
                "«نزل السوق» is not an install: " + ShippedPath.act("نزل السوق", true, true, new String[1]));

        System.out.println("AppVerbSweepTest: " + n + " sentences, " + silent + " silent, " + cut
                + " named another program, " + instOk + " of " + inst + " installs refused, " + unknownAsked + " unknown names asked");
        System.out.println(bad == 0 ? "AppVerbSweepTest: PASS" : "AppVerbSweepTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
