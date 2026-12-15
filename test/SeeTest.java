import ai.ingobia.voice.Command;
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.KnownApps;

/**
 * «شوف» plus an app opens it; «شوف» plus a subject searches it.
 *
 * <p>Mo's cycle 08, with Ahmed's correction of 15 December: «شوف الواتساب» means open WhatsApp - he had said the
 * opposite and corrected himself. The app list decides, and it is the shipped one (assets/apps.tsv). Measured through
 * the corrector first, because that is the order the app runs: 11 right / 7 wrong / 0 asked -> 18 / 0 / 0.
 */
public class SeeTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String kind(Command c) {
        if (c == null) return "ask";
        if (c.type == Command.OPEN_APP) return "open";
        if (c.type == Command.SEARCH_IN || c.type == Command.BROWSE) return "search";
        return "other";
    }

    public static void main(String[] a) throws Exception {
        KnownApps.load("assets/apps.tsv");
        Corrector cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");

        String[] apps = {"شوف الواتساب", "شوف الفيسبوك", "شوف الانستجرام", "شوف يوتيوب",
                "شوف الواتساب بتاع الشغل", "شوف التليجرام", "شوف الواتساب ده"};
        for (int i = 0; i < apps.length; i++) {
            String heard = cor.correct(apps[i]);
            String h = heard == null ? apps[i] : heard;
            Command c = IntentRoute.from("OPEN", h);
            t("open".equals(kind(c)), "an app is opened: «" + apps[i] + "» -> " + kind(c)
                    + (c != null && c.target != null ? " «" + c.target + "»" : ""));
        }

        String[] subjects = {"شوف أخبار الأهلي", "شوف أخبار النهاردة", "شوف نتايج الماتش", "شوف أسعار الدولار",
                "شوف الطقس بكرة", "شوف مباراة الأهلي", "شوف الجو عامل إيه"};
        for (int i = 0; i < subjects.length; i++) {
            String heard = cor.correct(subjects[i]);
            String h = heard == null ? subjects[i] : heard;
            Command c = IntentRoute.from("OPEN", h);
            t("search".equals(kind(c)), "a subject is searched: «" + subjects[i] + "» -> " + kind(c));
        }

        String[] plain = {"افتح الواتساب", "افتح الفيسبوك", "افتح الكاميرا", "شغل الكشاف"};
        for (int i = 0; i < plain.length; i++) {
            Command c = IntentRoute.from("OPEN", plain[i]);
            t("open".equals(kind(c)), "still opens: «" + plain[i] + "» -> " + kind(c));
        }

        // what is searched is what he said: the corrector may fix the order so the intent is understood, and the
        // search still carries his own words (Ahmed's rule, 15 December). Before this, none of the seven searches
        // carried them - «الطقس» had become «القسم» and «الماتش» had become «التاتش».
        for (int i = 0; i < subjects.length; i++) {
            String heard = cor.correct(subjects[i]);
            String h = heard == null ? subjects[i] : heard;
            Command c = IntentRoute.from("OPEN", h, subjects[i]);
            String want = subjects[i].substring(subjects[i].indexOf(' ') + 1).trim();
            t(c != null && want.equals(c.target), "searched as he said it: «" + subjects[i] + "» -> «"
                    + (c == null ? "" : c.target) + "»");
        }

        KnownApps.reset();
        Command before = IntentRoute.from("OPEN", "شوف الواتساب");
        t(before != null && before.type == Command.OPEN_APP, "with no list loaded it does not become a search");

        System.out.println(bad == 0 ? "PASS SeeTest" : "FAIL SeeTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
