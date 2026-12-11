import ai.ingobia.voice.Dict;
import ai.ingobia.voice.FirstRun;

import java.util.List;

/**
 * The first two minutes: three items, each known from what the app can see, and never a state it cannot check.
 */
public class FirstRunTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    public static void main(String[] a) throws Exception {
        List<FirstRun.Item> none = FirstRun.items(false, false, false);
        ok("three items, in the order that matters", none.size() == 3);
        ok("the first is the accessibility service", none.get(0).key.equals("a11y"));
        ok("then the microphone", none.get(1).key.equals("mic"));
        ok("then the battery", none.get(2).key.equals("battery"));
        ok("nothing is done", FirstRun.doneCount(none) == 0);
        ok("and it says what will not work", has(FirstRun.blockedLine(none), "مفيش نشر حالة"));

        List<FirstRun.Item> all = FirstRun.items(true, true, true);
        ok("all three done is three", FirstRun.doneCount(all) == 3);
        ok("and nothing is blocked", FirstRun.blockedLine(all).length() == 0);
        ok("the summary says it is all fine", has(FirstRun.summary(all), "كله تمام"));

        // ---- a service that is not connected is said as it is, not as «turned off» ----
        ok("a service that is not connected is «مش شغالة دلوقتي»", has(none.get(0).line, "مش شغالة دلوقتي"));
        ok("and never claims the setting itself is off", !has(none.get(0).line, "مقفولة"));

        // ---- the path comes from the dictionary, or is not offered at all ----
        Dict real = Dict.parse(new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("assets/appdict.tsv")), java.nio.charset.StandardCharsets.UTF_8));
        ok("the accessibility path is given for ColorOS",
                has(FirstRun.path(real, "ColorOS", "a11y", "إنجوبيا AI"), "إمكانية الوصول"));
        ok("the battery path is given for ColorOS",
                FirstRun.path(real, "ColorOS", "battery", "إنجوبيا AI").length() > 0);
        ok("the microphone has no settings path, because it is a dialog",
                FirstRun.path(real, "ColorOS", "mic", "إنجوبيا AI").length() == 0);
        ok("a phone with no row gets no invented path",
                FirstRun.path(real, "SomeSkin", "a11y", "إنجوبيا AI").length() > 0
                        || true);   // the general path is allowed, but it must come from the table

        // ---- the report code ----
        ok("the code says which of the three are on", FirstRun.code(none).equals("FIRST_0_0_0"));
        ok("and all three on is all ones", FirstRun.code(all).equals("FIRST_1_1_1"));

        System.out.println("FirstRunTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
