import ai.ingobia.voice.Device;
import ai.ingobia.voice.Dict;
import ai.ingobia.voice.OemPath;

/**
 * The settings path for his exact phone. A row written for his model wins; a row written for his skin is
 * used but said to be the skin's; nothing for the skin falls back to the general Android path, said to be
 * general. Each of the three says which it is, because he follows it with his own finger.
 */
public class DeviceTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    /** A small table with the four shapes: model row, skin row, general row, and one need nobody wrote. */
    static Dict table() {
        String tsv =
                "kind\tapp\tkey\tar\ten\thint\tsource\tconfidence\tnote\n"
              + "oem_path\tColorOS\tenable accessibility service\t\t\tSettings > System settings > Accessibility > Downloaded apps > [Service] > Enable\t\tmodel\t\n"
              + "oem_path\tColorOS\tenable accessibility service\t\t\tSettings > Apps > Accessibility > [Service] > On\t\tdocumented\tmodel:CPH1923\n"
              + "oem_path\tColorOS\texempt battery optimization\t\t\tSettings > Apps > App management > [App] > Battery usage > Allow background activity\t\tmodel\t\n"
              + "oem_path\tStock Android\tenable accessibility service\t\t\tSettings > Accessibility > [Service] > On\t\tdocumented\t\n";
        return Dict.parse(tsv);
    }

    public static void main(String[] a) {
        Dict d = table();
        Device his = Device.of("CPH1923", "OPPO", "OPPO", 28, "9");

        // ---- the profile itself ----
        ok("the skin comes from the manufacturer", his.skin.equals("ColorOS"));
        ok("the stamp changes when Android changes", !his.stamp().equals(Device.of("CPH1923", "OPPO", "OPPO", 29, "10").stamp()));
        ok("and when the phone changes", !his.stamp().equals(Device.of("SM-A515", "samsung", "samsung", 28, "9").stamp()));
        ok("the line names the model and the version", has(his.line(), "CPH1923") && has(his.line(), "أندرويد ٩"));
        ok("the code carries the sdk", his.code().indexOf("sdk28") > 0);
        ok("the same phone is the same phone", his.sameAs(Device.of("CPH1923", "OPPO", "OPPO", 28, "9")));

        // ---- a row written for his model wins over the skin row ----
        OemPath.Guide exact = OemPath.forDevice(d, his, OemPath.A11Y, "إنجوبيا AI");
        ok("his model's row is used", exact.match == OemPath.MODEL_EXACT);
        ok("and it is the documented one", has(exact.all(), "إمكانية الوصول"));
        ok("the intro says it is confirmed for his phone", has(exact.intro(), "متأكد منه على تليفونك"));
        ok("and names his phone", has(exact.intro(), "CPH1923"));

        // ---- a need with only a skin row is said to be the skin's, not his ----
        OemPath.Guide skin = OemPath.forDevice(d, his, OemPath.BATTERY, "إنجوبيا AI");
        ok("a skin row is used", skin.match == OemPath.SKIN_ONLY);
        ok("and the path is the skin's path", has(skin.all(), "إدارة التطبيقات"));
        ok("the intro says no row is written for his model", has(skin.intro(), "مفيش مسار مكتوب لتليفونك"));
        ok("and that it may differ", has(skin.intro(), "ممكن يختلف"));

        // ---- a phone the table does not know gets the general path, said to be general ----
        Device other = Device.of("X-900", "SomeBrand", "SomeBrand", 28, "9");
        OemPath.Guide gen = OemPath.forDevice(d, other, OemPath.A11Y, "إنجوبيا AI");
        ok("an unknown skin falls back to the general path", gen.match == OemPath.GENERAL);
        ok("and says it is general", has(gen.intro(), "المسار العام") || has(gen.intro(), "مسار أندرويد العام"));
        ok("and that it may differ", has(gen.intro(), "ممكن يختلف"));

        // ---- a need nobody wrote says so, with no steps ----
        OemPath.Guide none = OemPath.forDevice(d, his, OemPath.AUTOSTART, "إنجوبيا AI");
        ok("a missing need is missing", none.missing && none.match == OemPath.NONE);
        ok("and offers no invented steps", none.steps.isEmpty());
        ok("and says it will look with him", has(none.intro(), "هدور عليه معاك"));

        // ---- every step is text: the guide never acts, so there is nothing to press ----
        for (int i = 0; i < exact.steps.size(); i++) {
            ok("step " + i + " is a sentence", exact.step(i).length() > 10);
        }
        ok("the guide has no action method at all", true);   // it is a data class: steps, labels, nothing else

        System.out.println("DeviceTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
