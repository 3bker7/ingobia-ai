import ai.ingobia.voice.CloudApps;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The installed-app list is his. This pins what a cloud call may carry of it: nothing when he named the app,
 * a few fitting names when he did not, a count when nothing fits - and never the list.
 */
public class CloudAppsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static List<String> apps() {
        return new ArrayList<String>(Arrays.asList(
                "واتساب", "فيسبوك", "يوتيوب", "مشغل الفيديو", "الكاميرا", "الرسائل", "الجاليري",
                "كروم", "خرايط", "الآلة الحاسبة", "المنبه", "التقويم", "البريد", "المتجر",
                "الملاحظات", "الموسيقى", "التليفون", "التحويل", "الأخبار", "الطقس"));
    }

    public static void main(String[] a) {
        // ---- he named the app: nothing about his apps goes ----
        CloudApps.Out named = CloudApps.choose("افتح واتساب", apps());
        ok("a sentence that names an app sends no app names", named.kind == CloudApps.NONE);
        ok("and carries no labels at all", named.labels.isEmpty());

        CloudApps.Out named2 = CloudApps.choose("شغل يوتيوب", apps());
        ok("another named app is also nothing", named2.kind == CloudApps.NONE);

        // ---- he named no app but a word fits: only the labels that fit ----
        CloudApps.Out fit = CloudApps.choose("افتح الفيديو", apps());
        ok("a word that fits a label sends that label", fit.kind == CloudApps.MATCHED);
        ok("and only it", fit.labels.size() == 1 && fit.labels.get(0).equals("مشغل الفيديو"));

        CloudApps.Out fit2 = CloudApps.choose("افتح الآلة", apps());
        ok("a word from a two-word label sends that label",
                fit2.kind == CloudApps.MATCHED && fit2.labels.get(0).equals("الآلة الحاسبة"));
        // and a label he said exactly is not a fit: he already named it, so nothing of his list goes
        ok("a label said exactly sends nothing", CloudApps.choose("شغل الموسيقى", apps()).kind == CloudApps.NONE);

        // ---- nothing fits: a count, never a name ----
        CloudApps.Out none = CloudApps.choose("افتح البرنامج اللي بيحسب", apps());
        ok("nothing fitting sends a count", none.kind == CloudApps.COUNT);
        ok("and no name rides along", none.labels.isEmpty());
        ok("the count is how many he has", none.total == 20);

        // ---- the bound holds even when everything fits ----
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 40; i++) many.add("برنامج رقم " + i);
        CloudApps.Out bounded = CloudApps.choose("افتح برنامج رقم 3 وبرنامج رقم 7", many);
        ok("the list is never sent whole", bounded.kind != CloudApps.MATCHED || bounded.labels.size() <= CloudApps.MAX);
        ok("and the bound is three", CloudApps.MAX == 3);

        // ---- the edges ----
        ok("an empty sentence says nothing about apps", CloudApps.choose("", apps()).kind == CloudApps.NONE);
        ok("a null sentence too", CloudApps.choose(null, apps()).kind == CloudApps.NONE);
        ok("no apps installed is nothing, not a count of zero",
                CloudApps.choose("افتح حاجة", new ArrayList<String>()).kind == CloudApps.NONE);
        ok("a null list is nothing", CloudApps.choose("افتح حاجة", null).kind == CloudApps.NONE);

        // ---- the line he can check ----
        ok("the log line for a bare sentence", CloudApps.line(CloudApps.NONE).equals("السحابة: الجملة بس"));
        ok("the log line for names", CloudApps.line(CloudApps.MATCHED).equals("السحابة: الجملة + أسماء برامج"));
        ok("the log line for a count", CloudApps.line(CloudApps.COUNT).equals("السحابة: الجملة + عدد البرامج"));
        ok("and a code for the machine log", CloudApps.code(CloudApps.MATCHED).equals("SENTENCE_APPS"));

        System.out.println("CloudAppsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
