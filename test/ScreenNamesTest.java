import ai.ingobia.voice.MapBuild;
import ai.ingobia.voice.ScreenNames;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The names are the screen's, letter for letter, and he sees them before they are saved.
 *
 * <p>His rule, 15 December: «لو الزرار مكتوب عليه «الستوري» يبقى «الستوري»، مش «ستوري»» - the name is what the
 * app will look for on the screen later, and a name we tidied is a name it will not find.
 */
public class ScreenNamesTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        List<MapBuild.Captured> screen = new ArrayList<MapBuild.Captured>();
        screen.add(new MapBuild.Captured("  الستوري  ", "btn_story", "CLICK"));
        screen.add(new MapBuild.Captured("الإعدادات", "btn_settings", "CLICK"));
        screen.add(new MapBuild.Captured("الإشعارات", "btn_notif", "CLICK"));
        screen.add(new MapBuild.Captured("WhatsApp", "btn_wa", "CLICK"));
        screen.add(new MapBuild.Captured("الستوري", "btn_story2", "CLICK"));      // the same name twice
        screen.add(new MapBuild.Captured("كلمة السر", "pw", "CLICK", true, ""));  // never a name
        screen.add(new MapBuild.Captured("", "field", "EDIT", false, "اكتب رسالة"));

        List<String> names = ScreenNames.exact(screen);
        t(names.contains("الستوري"), "«ال» is part of the name, not something we tidy: " + names);
        t(!names.contains("ستوري"), "and the tidied form is not saved");
        t(names.contains("WhatsApp"), "a latin name keeps its letters: " + names);
        t(!names.contains("كلمة السر"), "a password field is not a name");
        t(names.contains("اكتب رسالة"), "a field keeps its hint, never what he typed");
        t(names.size() == 5, "the duplicate is kept once: " + names.size());
        t("الستوري".equals(names.get(0)), "the space around a name is taken off, nothing else: «" + names.get(0) + "»");

        String line = ScreenNames.line(names);
        t(line.startsWith("هحفظ: "), "he sees what will be saved: " + line);
        t(line.contains("الستوري") && line.contains("الإعدادات"), "and the names are the saved ones: " + line);

        // the three numbers: right, noise, missing
        List<String> real = Arrays.asList("الستوري", "الإعدادات", "الإشعارات", "الأرشيف");
        List<String> shown = Arrays.asList("الستوري", "الإعدادات", "الإشعارات", "الرسائل");
        ScreenNames.Score sc = ScreenNames.score(shown, real);
        t(sc.right == 3, "right counts the exact matches: " + sc.right);
        t(sc.noise == 1, "«الرسائل» is a title, not a button: " + sc.noise);
        t(sc.missing == 1, "«الأرشيف» was on the screen and was missed: " + sc.missing);
        System.out.println("SCORE: " + sc.line());
        System.out.println(bad == 0 ? "NAMES: PASS" : "NAMES: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
