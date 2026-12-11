import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.Capture;
import ai.ingobia.voice.Learned;
import ai.ingobia.voice.MapBuild;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the phone learned: one entry per screen, replace not pile up, delete one, delete an app, wipe. */
public class LearnedTest {

    static int pass = 0, fail = 0;

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static final class MapStore implements Learned.Store {
        final Map<String, String> map = new HashMap<String, String>();
        public String get(String name) { return map.get(name); }
        public void put(String name, String value) { map.put(name, value); }
    }

    static AppMap.Screen screen(String pkg, String[] labels) {
        List<MapBuild.Captured> nodes = new ArrayList<MapBuild.Captured>();
        for (int i = 0; i < labels.length; i++) nodes.add(new MapBuild.Captured(labels[i], "id" + i, "CLICK"));
        return Capture.shot(pkg, "", nodes);
    }

    public static void main(String[] a) {
        // ---- the sentence he hears back ----
        eq("nothing to learn", Capture.answer(0), "مفيش حاجة أتعلمها هنا");
        eq("learned, with the count in Arabic digits", Capture.answer(12), "اتعلمت الشاشة — ١٢ عنصر");
        eq("one node", Capture.answer(1), "اتعلمت الشاشة — ١ عنصر");
        ok("no screen says where to start", Capture.NO_SCREEN.contains("افتح البرنامج"));

        // ---- a capture becomes a screen ----
        AppMap.Screen fb = screen("com.facebook.katana", new String[]{"الملف الشخصي", "الرئيسية", "بحث"});
        ok("a capture with labels makes a screen", fb != null);
        eq("three nodes", "" + fb.nodes.size(), "3");
        ok("the signature is built, not empty", fb.signature.length() > 0);
        ok("an empty capture makes nothing", Capture.shot("com.facebook.katana", "",
                new ArrayList<MapBuild.Captured>()) == null);

        // ---- storing: replace, never pile up ----
        MapStore s = new MapStore();
        eq("nothing stored yet", "" + Learned.count(s), "0");
        eq("put returns the node count", "" + Learned.put(s, fb), "3");
        eq("one screen stored", "" + Learned.count(s), "1");
        // the same screen captured again, same labels, is the same screen: it replaces itself
        eq("putting the same screen again replaces it", "" + Learned.put(s,
                screen("com.facebook.katana", new String[]{"الملف الشخصي", "الرئيسية", "بحث"})), "3");
        eq("still one screen", "" + Learned.count(s), "1");
        // a different set of labels is a different screen, which is how a signature works
        eq("a different screen is a new entry", "" + Learned.put(s,
                screen("com.facebook.katana", new String[]{"الملف الشخصي", "الرئيسية"})), "2");
        eq("now two", "" + Learned.count(s), "2");

        // ---- more apps, then delete one screen ----
        Learned.put(s, screen("com.whatsapp", new String[]{"المحادثات", "الحالة"}));
        Learned.put(s, screen("com.instagram.android", new String[]{"الملف الشخصي", "الرئيسية"}));
        eq("four screens across three apps", "" + Learned.count(s), "4");
        String sig = Learned.screens(s).get(0).signature;
        ok("removing one works", Learned.remove(s, "com.instagram.android", sig));
        eq("three left", "" + Learned.count(s), "3");
        ok("removing a stranger changes nothing", !Learned.remove(s, "com.instagram.android", sig));
        eq("still three", "" + Learned.count(s), "3");
        eq("removing an app takes all its screens", "" + Learned.removeApp(s, "com.facebook.katana"), "2");
        eq("one left", "" + Learned.count(s), "1");

        // ---- the row he reads ----
        AppMap.Screen wa = Learned.screens(s).get(0);
        eq("a row names the app and the count", Learned.row("واتساب", wa), "واتساب · ٢ عنصر");
        ok("a row without a name falls back to the package", Learned.row("", wa).startsWith("com.whatsapp"));

        // ---- wipe ----
        Learned.wipe(s);
        eq("wipe empties it", "" + Learned.count(s), "0");
        eq("an empty store reads as an empty map, not a crash", "" + Learned.load(s).screens.size(), "0");

        // ---- the cap ----
        MapStore full = new MapStore();
        for (int i = 0; i < Learned.MAX_SCREENS + 5; i++) {
            Learned.put(full, screen("com.app" + i, new String[]{"زر"}));
        }
        eq("stops at the cap", "" + Learned.count(full), "" + Learned.MAX_SCREENS);
        ok("the newest is kept", Learned.screens(full).get(0).pkg.equals("com.app" + (Learned.MAX_SCREENS + 4)));

        // ---- a label with a separator in it is stored flattened, never split into two fields ----
        MapStore t = new MapStore();
        Learned.put(t, screen("com.example", new String[]{"زر\tفيه تاب", "زر عادي"}));
        AppMap.Screen back = Learned.screens(t).get(0);
        eq("two nodes came back, not three", "" + back.nodes.size(), "2");
        eq("the label is kept whole, with the tab flattened", back.nodes.get(0).label, "زر فيه تاب");

        System.out.println("LearnedTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
