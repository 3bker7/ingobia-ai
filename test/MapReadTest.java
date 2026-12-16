import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.MapBuild;
import ai.ingobia.voice.Sections;
import ai.ingobia.voice.InsideMap;
import java.util.ArrayList;
import java.util.List;

/**
 * What the app reads off a screen is what it finds later: the same names, the same way in.
 *
 * <p>The map is only worth anything if a screen learned today answers the question asked tomorrow. This holds the
 * two ends together with captured screens instead of a phone: a screen built from a capture is found again by the
 * section he asks for, and a screen with a different set of buttons is not mistaken for it.
 */
public class MapReadTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static List<MapBuild.Captured> statusScreen() {
        List<MapBuild.Captured> c = new ArrayList<MapBuild.Captured>();
        c.add(new MapBuild.Captured("الرسائل", "tab_chats", "CLICK"));
        c.add(new MapBuild.Captured("الحالة", "tab_status", "CLICK"));
        c.add(new MapBuild.Captured("المكالمات", "tab_calls", "CLICK"));
        return c;
    }

    public static void main(String[] a) throws Exception {
        Sections sections = Sections.shipped();
        AppMap map = new AppMap();
        AppMap.Screen learned = MapBuild.screen("com.whatsapp", "واتساب", statusScreen());
        t(learned != null, "a screen with three buttons is a screen");
        map.screens.add(learned);

        InsideMap.Step step = InsideMap.entry(map, "com.whatsapp", "status", sections);
        t(step.node.length() > 0, "the section he asks for is found in what was read: «" + step.node + "»");
        t(InsideMap.knows(map, "com.whatsapp", "status", sections), "and the app says it knows the way");

        // a different app is not this app
        t(!InsideMap.knows(map, "com.facebook.katana", "status", sections), "another app is not this one");

        // a screen read with fewer than three buttons is not a screen at all
        List<MapBuild.Captured> thin = new ArrayList<MapBuild.Captured>();
        thin.add(new MapBuild.Captured("الحالة", "x", "CLICK"));
        t(MapBuild.screen("com.whatsapp", "", thin) == null, "two buttons are not a screen worth remembering");

        // a password field never becomes a button on the map
        List<MapBuild.Captured> withSecret = statusScreen();
        withSecret.add(new MapBuild.Captured("كلمة السر", "pw", "CLICK", true, ""));
        AppMap.Screen safe = MapBuild.screen("com.whatsapp", "", withSecret);
        boolean leaked = false;
        for (int i = 0; i < safe.nodes.size(); i++) if ("كلمة السر".equals(safe.nodes.get(i).label)) leaked = true;
        t(!leaked, "a password field is not on the map");

        System.out.println(bad == 0 ? "MAPREAD: PASS" : "MAPREAD: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
