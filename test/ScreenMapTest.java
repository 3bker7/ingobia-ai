import ai.ingobia.voice.ScreenMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The map is asked for, shown, and only then kept - and never on fewer names than a screen needs.
 *
 * <p>His rule, 15 December: nothing is learned on its own, the names are the screen's letter for letter, and he
 * sees what will be kept before it is kept.
 */
public class ScreenMapTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        t(ScreenMap.asks("شوف الشاشة دي فيها إيه"), "he asks with the words he uses");
        t(ScreenMap.asks("قوللي الأزرار اللي على الشاشة"), "and with another way of saying it");
        t(!ScreenMap.asks("شوف الشاشة"), "«شوف الشاشة» is not a request to map it");
        t(!ScreenMap.asks("افتح الشاشة"), "and opening is not mapping");
        t(!ScreenMap.asks(""), "nothing said is not a request");

        List<String> names = new ArrayList<String>(Arrays.asList("الستوري", "الإعدادات", "الرسائل", "الإشعارات", "WhatsApp"));
        List<String> left = ScreenMap.keep(names, Arrays.asList("الرسائل"));
        t(left.size() == 4, "the one he named is out: " + left);
        t(left.contains("الستوري") && left.contains("WhatsApp"), "and the rest keep their names");
        t(ScreenMap.keep(names, Arrays.asList("ستوري")).size() == 5, "«ستوري» does not remove «الستوري»");
        t(ScreenMap.keep(names, Arrays.asList(" الإعدادات ")).size() == 4, "the space around his answer is ignored");
        t(ScreenMap.keep(names, null).size() == 5, "nothing removed when he removes nothing");

        String line = ScreenMap.askLine(names);
        t(line.startsWith("هحفظ: "), "he sees what will be saved: " + line);
        t(line.endsWith("قوللي اللي مش زرار وأنا أشيله"), "and he is asked which ones are not buttons: " + line);

        t(!ScreenMap.canSave(2), "two names are not a screen");
        t(ScreenMap.canSave(3), "three are the floor");
        t(ScreenMap.saveLine(2).contains("مش هحفظ"), "and it says so instead of saving: " + ScreenMap.saveLine(2));
        t(ScreenMap.saveLine(4).startsWith("حفظت"), "saving says how many: " + ScreenMap.saveLine(4));
        System.out.println(bad == 0 ? "SCREENMAP: PASS" : "SCREENMAP: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
