import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every name in the app table is a name the app can actually read.
 *
 * <p>MAIN INSTRUCTION, 25 December, after 465: «كل اسم في الجدول بيتقرا فعلًا — صف لكل واحد، وأي اسم في الجدول مابيتقراش =
 * فشل.» A name in the table that the app cannot read is worse than a missing name: he says the word people say, the app
 * answers «مش لاقي برنامج», and nothing tells him the table had the app all along with a different spelling.
 *
 * <p>The row for each name is the same sentence he would say - «افتح <الاسم>» - read through the shipped path, and the
 * app it names is the app the table gives it. Spelling is compared the way the app compares it (ة/ه, ى/ي), because the
 * name is read and said back in the app's own spelling; a different APP is the failure.
 */
public final class AppTableTest {

    static int pass = 0, fail = 0;

    /** The app's own spelling comparison, in the letters that differ: ة/ه and ى/ي, and the hamza forms of alef. */
    static String norm(String s) {
        if (s == null) return "";
        return s.replace('\u0629', '\u0647').replace('\u0649', '\u064a')
                .replace('\u0623', '\u0627').replace('\u0625', '\u0627').replace('\u0622', '\u0627')
                .replace('\u0640', ' ').replaceAll("\\s+", " ").trim();
    }

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        ShippedPath.fixNow(1797685200000L);

        Map<String, String> names = new LinkedHashMap<String, String>();
        for (String line : Files.readAllLines(Paths.get("assets/apps.tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String ar = f[1].trim();
            if (ar.length() > 0 && !names.containsKey(ar)) names.put(ar, f[2].trim());
        }
        ok(names.size() >= 80, "the table has the names: " + names.size());

        List<String> missing = new ArrayList<String>();
        for (Map.Entry<String, String> e : names.entrySet()) {
            String said = "افتح " + e.getKey();
            String d = ShippedPath.detail(said);
            String got = "";
            int at = d.indexOf("app=");
            if (at >= 0) got = d.substring(at + 4).trim();
            int place = got.indexOf(" place=");
            if (place >= 0) got = got.substring(0, place).trim();
            boolean read = got.length() > 0 && norm(got).equals(norm(e.getKey()));
            if (!read) missing.add(e.getKey() + " -> «" + d + "»");
        }
        ok(missing.isEmpty(), "every name in the table is read (" + missing.size() + " are not): " + missing);

        // the names main named on 25 December, one by one, so the row that failed is the row that is named
        String[][] wanted = {
                {"يوتيوب ميت", "يوتيوب ميت"}, {"يوتيوب ميوزك", "يوتيوب ميوزك"}, {"فيسبوك ماسنجر", "فيسبوك ماسنجر"},
                {"مسنجر", "مسنجر"}, {"واتساب بزنس", "واتساب بزنس"}, {"انستا", "انستا"},
                {"تيك توك", "تيك توك"}, {"كاب كات", "كاب كات"}, {"فودافون كاش", "فودافون كاش"}};
        for (int i = 0; i < wanted.length; i++) {
            String d = ShippedPath.detail("افتح " + wanted[i][0]);
            ok(d.indexOf("app=") >= 0 && norm(d).indexOf(norm(wanted[i][1])) >= 0,
                    "«افتح " + wanted[i][0] + "» opens " + wanted[i][1] + ": «" + d + "»");
        }

        System.out.println("AppTableTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
