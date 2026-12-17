import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.Capture;
import ai.ingobia.voice.InsideMap;
import ai.ingobia.voice.MapBuild;
import ai.ingobia.voice.Sections;

import java.util.ArrayList;
import java.util.List;

/**
 * From a captured screen to a path the app can say.
 *
 * <p>Owner review, 17 December: the map is only useful if what the phone captures becomes a screen the plan can
 * read. This walks the whole pure half - two captures, the screens built from them, the map, and the path with the
 * buttons he will see - with no phone involved, because everything here is code.
 */
public class MapPlanTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static MapBuild.Captured node(String text, String id) {
        return new MapBuild.Captured(text, id, "CLICK", false, "");
    }

    public static void main(String[] a) throws Exception {
        Sections sec = Sections.shipped();

        List<MapBuild.Captured> home = new ArrayList<MapBuild.Captured>();
        home.add(node("الستوري", "id_story"));
        home.add(node("الرسايل", "id_dm"));
        home.add(node("البحث", "id_search"));
        AppMap.Screen s1 = Capture.shot("com.instagram.android", "Instagram", home);
        t(s1 != null, "the home capture becomes a screen");

        List<MapBuild.Captured> tray = new ArrayList<MapBuild.Captured>();
        tray.add(node("عمر", "id_omar"));
        tray.add(node("عمرو", "id_amr"));
        tray.add(node("نور", "id_noor"));
        AppMap.Screen s2 = Capture.shot("com.instagram.android", "Story", tray);
        t(s2 != null, "and the story tray becomes one too");

        AppMap map = new AppMap();
        if (s1 != null) map.add(s1);
        if (s2 != null) map.add(s2);

        InsideMap.Step in = InsideMap.entry(map, "com.instagram.android", "status", sec);
        t(in.known(), "the way in is found from the capture: " + in);
        InsideMap.Step who = InsideMap.person(map, "com.instagram.android", "status", "عمر", sec);
        t(who.known(), "and the person's name is on the captured screen: " + who);
        String path = InsideMap.plan(map, "com.instagram.android", "status", "عمر", sec);
        t(path.indexOf("الستوري") >= 0 && path.indexOf("عمر") >= 0, "the path names both: " + path);
        t(!InsideMap.person(map, "com.instagram.android", "status", "سارة", sec).known(),
                "a name that was not on the captured screen stays unknown");

        // an empty capture teaches nothing, and nothing is invented from it
        List<MapBuild.Captured> empty = new ArrayList<MapBuild.Captured>();
        t(Capture.shot("com.instagram.android", "Instagram", empty) == null,
                "an empty capture makes no screen");
        t(Capture.NOTHING.length() > 0, "and the app has a sentence for it: " + Capture.NOTHING);

        System.out.println(bad == 0 ? "MAPPLAN: PASS" : "MAPPLAN: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
