import ai.ingobia.voice.Dict;
import ai.ingobia.voice.OemPath;

import java.util.ArrayList;
import java.util.List;

/**
 * The oem_path walkthrough: the right path for the phone he holds, in Arabic, with the honest bit about
 * which rows are guesses, and no pressing anywhere.
 */
public class OemPathTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, Object got, Object want) {
        ok(what + " (got " + got + ", want " + want + ")", got == null ? want == null : got.equals(want));
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    public static void main(String[] a) throws Exception {
        Dict real = Dict.parse(new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("assets/appdict.tsv")), java.nio.charset.StandardCharsets.UTF_8));

        // ---- the skin is the phone's own, from what the system reports ----
        eq("Oppo is ColorOS", OemPath.skin("OPPO", "OPPO"), "ColorOS");
        eq("realme is ColorOS", OemPath.skin("realme", "realme"), "ColorOS");
        eq("Xiaomi is MIUI", OemPath.skin("Xiaomi", "Redmi"), "MIUI");
        eq("Samsung is One UI", OemPath.skin("samsung", "samsung"), "One UI");
        eq("an unnamed phone is not given someone else's skin", OemPath.skin("Huawei", "HONOR"), "");
        eq("nothing reported is stock Android", OemPath.skin("", ""), "Stock Android");

        // ---- the accessibility path on his own phone's skin ----
        OemPath.Guide a11y = OemPath.forNeed(real, "ColorOS", OemPath.A11Y, "إنجوبيا AI");
        ok("ColorOS has an accessibility path", !a11y.missing);
        ok("the path has more than three steps", a11y.steps.size() >= 4);
        eq("the first step is Settings in Arabic", a11y.steps.get(0).say(), "الإعدادات");
        ok("accessibility is in the path in Arabic", has(a11y.all(), "إمكانية الوصول"));
        ok("the app's own name replaces [Service]", has(a11y.all(), "إنجوبيا AI"));
        ok("the path never shows a bracket placeholder", !has(a11y.all(), "["));
        ok("a model-written path is said to be unconfirmed", a11y.unconfirmed);
        ok("and the intro says so out loud", has(a11y.intro(), "مش متأكد"));
        ok("the intro names the skin", has(a11y.intro(), "ColorOS"));
        ok("the step line is numbered", has(a11y.step(1), "الخطوة"));
        ok("the numbering is in Arabic digits", has(a11y.step(1), "٢"));

        // ---- confidence: a documented row beats a guessed one ----
        OemPath.Guide miui = OemPath.forNeed(real, "MIUI", OemPath.A11Y, "إنجوبيا AI");
        ok("MIUI accessibility is documented, so it is not marked unconfirmed", !miui.unconfirmed);
        ok("and it says nothing about being unsure", !has(miui.intro(), "مش متأكد"));

        OemPath.Guide battery = OemPath.forNeed(real, "ColorOS", OemPath.BATTERY, "إنجوبيا AI");
        ok("ColorOS battery comes from the community row, not the guess", !battery.unconfirmed);
        eq("the community battery row is the one used", battery.confidence, "community");
        ok("it keeps its source so a wrong path can be traced", battery.source.length() > 0);
        // the table holds two rows for this need on this phone and they disagree. Only his screen can say
        // which one is there, so both are shown instead of one of them sounding certain.
        ok("the other ColorOS battery path is shown too", battery.also.length() > 0);
        ok("and the intro says there is a second one", has(battery.intro(), "مسار تاني"));

        // ---- no path at all is said plainly, never shown as an empty walkthrough ----
        OemPath.Guide none = OemPath.forNeed(real, "One UI", OemPath.AUTOSTART, "إنجوبيا AI");
        ok("One UI has no autostart path in the table", none.missing);
        ok("and it says that in words", has(none.intro(), "مش عندي مسار"));
        eq("a missing path has no steps", none.steps.size(), 0);
        eq("a missing path produces no step line", none.step(0), "");

        // ---- a phone whose skin the table does not name gets the general path, marked as general ----
        OemPath.Guide general = OemPath.forNeed(real, "", OemPath.A11Y, "إنجوبيا AI");
        ok("an unknown skin still gets a path", !general.missing);
        ok("and it is marked as the general one", general.general);
        ok("and it says so", has(general.intro(), "المسار العام"));

        // ---- the check against the screen in front: reads labels, presses nothing ----
        List<String> onAccessibility = new ArrayList<String>();
        onAccessibility.add("إمكانية الوصول");
        onAccessibility.add("التبديل");
        List<String> onHome = new ArrayList<String>();
        onHome.add("الشاشة الرئيسية");
        int a11yStep = -1;
        for (int i = 0; i < a11y.steps.size(); i++) if (has(a11y.steps.get(i).say(), "إمكانية الوصول")) a11yStep = i;
        ok("the accessibility step is in the path", a11yStep >= 0);
        ok("it recognises the screen it is standing on", a11y.here(a11yStep, onAccessibility));
        ok("it does not claim the wrong screen is right", !a11y.here(a11yStep, onHome));
        ok("what it says on the right screen is a state", has(a11y.where(a11yStep, onAccessibility), "المكان الصح"));
        ok("what it says on the wrong screen is a state", has(a11y.where(a11yStep, onHome), "لسه مش هنا"));

        // ---- where he is standing, from the labels only ----
        List<String> deeper = new ArrayList<String>();
        deeper.add("الإعدادات");
        deeper.add("إمكانية الوصول");
        eq("the furthest matching step is where he is", a11y.progress(deeper), a11yStep);
        List<String> onlyFirst = new ArrayList<String>();
        onlyFirst.add("الإعدادات");
        eq("the first step is recognised on its own", a11y.progress(onlyFirst), 0);
        eq("an unfamiliar screen is not given a step", a11y.progress(new ArrayList<String>()), -1);

        // ---- it can never press: no method on the class touches a screen ----
        java.lang.reflect.Method[] ms = OemPath.class.getDeclaredMethods();
        int presses = 0;
        for (int i = 0; i < ms.length; i++) {
            String n = ms[i].getName().toLowerCase(java.util.Locale.ROOT);
            if (n.contains("press") || n.contains("click") || n.contains("tap") || n.contains("type")) presses++;
        }
        eq("nothing in the walkthrough can press or type", presses, 0);

        System.out.println("OemPathTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
