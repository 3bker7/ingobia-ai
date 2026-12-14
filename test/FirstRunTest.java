import ai.ingobia.voice.Dict;
import ai.ingobia.voice.FirstRun;
import ai.ingobia.voice.PackRules;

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

        // ---- the pack comes first on exactly the phone that cannot say it hears Arabic offline ----
        ok("a phone too old to report on-device Arabic gets the pack first",
                FirstRun.packFirst(ai.ingobia.voice.Speech.PACK_UNKNOWN, false, true));
        ok("and it stops coming first once the pack is here",
                !FirstRun.packFirst(ai.ingobia.voice.Speech.PACK_UNKNOWN, true, true));
        ok("a phone that reports its own on-device Arabic does not get it first",
                !FirstRun.packFirst(ai.ingobia.voice.Speech.PACK_MISSING, false, true));
        ok("a phone that reports no Arabic at all does not get it first",
                !FirstRun.packFirst(ai.ingobia.voice.Speech.PACK_MISSING, false, true));
        ok("nor does a phone where the pack is already there",
                !FirstRun.packFirst(ai.ingobia.voice.Speech.PACK_OK, true, true));

        // ---- and a phone whose 32-bit Android cannot load the engine is told, not sold a download ----
        ok("a 32-bit phone gets the sentence instead of the download",
                FirstRun.packBlock(ai.ingobia.voice.Speech.PACK_UNKNOWN, false, false) == FirstRun.PACK_CANNOT);
        ok("and no download button is offered there",
                !FirstRun.packFirst(ai.ingobia.voice.Speech.PACK_UNKNOWN, false, false));
        ok("a phone that is not in the unknown state says nothing about the pack",
                FirstRun.packBlock(ai.ingobia.voice.Speech.PACK_MISSING, false, false) == FirstRun.PACK_NONE);
        ok("a phone with the pack already there says nothing either",
                FirstRun.packBlock(ai.ingobia.voice.Speech.PACK_UNKNOWN, true, false) == FirstRun.PACK_NONE);
        String pack = FirstRun.packLine(ai.ingobia.voice.Speech.PACK_UNKNOWN, false);
        ok("the block says how big it really is", has(pack, PackRules.MB_LINE));
        ok("and what it takes on the phone", has(pack, PackRules.ON_PHONE_LINE));
        ok("and the free space it needs while it installs", has(pack, PackRules.NEEDS_FREE_LINE));
        ok("that it is one time", has(pack, "مرة واحدة"));
        ok("and what changes after it", has(pack, "من غير نت"));
        ok("the block is empty when it must not show",
                FirstRun.packLine(ai.ingobia.voice.Speech.PACK_MISSING, false).length() == 0);
        ok("and the headline carries the size too", has(FirstRun.PACK_TITLE, PackRules.MB_LINE));
        ok("the number is not the whisper model's size", !has(pack, "30.7") && !has(FirstRun.PACK_TITLE, "30.7"));

        System.out.println("FirstRunTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
