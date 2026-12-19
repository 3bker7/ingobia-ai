import ai.ingobia.voice.AppNames;

import java.io.FileInputStream;
import java.io.InputStream;

/**
 * What the phone's own app table resolves a name to, run against the file the app ships.
 *
 * These are the names he would say in the first minute: a browser, the file manager, Telegram, YouTube. Two of
 * them resolved to nothing and one resolved to the wrong app (YouTube Music) before 13 December 2026, because
 * the table had no row for the main app and the prefix rule took the only name that started the same way.
 */
public class AppResolveTest {

    static int pass = 0, fail = 0;
    static void ok(String what, boolean b) { if (b) { pass++; return; } fail++; System.out.println("FAIL " + what); }

    public static void main(String[] args) throws Exception {
        AppNames t;
        InputStream v = new FileInputStream("assets/apps.tsv");
        InputStream m = null;
        try { m = new FileInputStream("assets/app-ambiguous.tsv"); } catch (Throwable ignored) { }
        t = AppNames.load(v, m);
        ok("the table loaded", t.size() > 1000);

        ok("فيس بوك", "com.facebook.katana".equals(pkg(t, "فيس بوك")));
        ok("مسنجر", "com.facebook.orca".equals(pkg(t, "مسنجر")));
        ok("ريدت", "com.reddit.frontpage".equals(pkg(t, "ريدت")));
        ok("المتصفح", "com.android.chrome".equals(pkg(t, "المتصفح")));
        ok("الملفات", "com.google.android.documentsui".equals(pkg(t, "الملفات")));
        ok("التليجرام", "com.telegram.messenger".equals(pkg(t, "التليجرام")));
        ok("تلجرام", "com.telegram.messenger".equals(pkg(t, "تلجرام")));
        ok("يوتيوب is YouTube, not YouTube Music", "com.google.android.youtube".equals(pkg(t, "يوتيوب")));
        // 19 December, decision 156: he says «الايميل» and «جوجل اب» and the table had neither, so both were
        // «مفهمتش» while «جيميل» and «جوجل» opened. The two spellings are seed rows now, and this test reads
        // the shipped table the phone loads, not the seed file the generator reads.
        ok("الايميل is Gmail", "com.google.android.gm".equals(pkg(t, "الايميل")));
        ok("جوجل اب is the Google app", "com.google.android.googlequicksearchbox".equals(pkg(t, "جوجل اب")));
        ok("واتس is still WhatsApp by prefix", "com.whatsapp".equals(pkg(t, "واتس")));
        ok("every resolved name has a package", noEmptyPackages(t));

        System.out.println("AppResolveTest: " + pass + " passed, " + fail + " failed, table " + t.size() + " names");
        if (fail > 0) System.exit(1);
    }

    static String pkg(AppNames t, String said) {
        AppNames.Answer a = t.find(said);
        return a.found() ? a.app.pkg : (a.asking() ? "ASK" : "NONE");
    }

    /** A name that resolves to an empty package is a name with nothing to open: the defect that shipped. */
    static boolean noEmptyPackages(AppNames t) {
        String[] names = {"يوتيوب", "تليجرام", "التليجرام", "فيس بوك", "واتساب", "انستجرام", "المتصفح", "الملفات"};
        for (String n : names) {
            String p = pkg(t, n);
            if ("NONE".equals(p) || "ASK".equals(p) || p.length() == 0) return false;
        }
        return true;
    }
}
