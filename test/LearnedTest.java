import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.Capture;
import ai.ingobia.voice.Learned;
import ai.ingobia.voice.MapBuild;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the phone learned: one entry per screen, replace not pile up, delete one, delete an app, wipe,
 * and the two things a capture must never keep — a password field, and the text inside a field.
 */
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

    /** A capture of clickable buttons. A screen needs at least MIN_NODES, so short lists are padded. */
    static AppMap.Screen screen(String pkg, String... labels) {
        List<MapBuild.Captured> nodes = new ArrayList<MapBuild.Captured>();
        for (int i = 0; i < labels.length; i++) nodes.add(new MapBuild.Captured(labels[i], "id" + i, "CLICK"));
        for (int i = labels.length; i < MapBuild.MIN_NODES; i++) {
            nodes.add(new MapBuild.Captured("زر " + i, "pad" + i, "CLICK"));
        }
        return Capture.shot(pkg, "", nodes);
    }

    static boolean hasLabel(AppMap.Screen s, String part) {
        for (int i = 0; i < s.nodes.size(); i++) if (s.nodes.get(i).label.contains(part)) return true;
        return false;
    }

    static boolean hasId(AppMap.Screen s, String part) {
        for (int i = 0; i < s.nodes.size(); i++) if (s.nodes.get(i).id.contains(part)) return true;
        return false;
    }

    public static void main(String[] a) {
        // ---- the sentence he hears back ----
        eq("nothing to learn", Capture.answer(0), "مفيش حاجة أتعلمها هنا");
        eq("learned, with the count in Arabic digits", Capture.answer(12), "اتعلمت الشاشة — ١٢ عنصر");
        eq("one node", Capture.answer(1), "اتعلمت الشاشة — ١ عنصر");
        ok("no screen says where to start", Capture.NO_SCREEN.contains("افتح البرنامج"));
        ok("a thin screen has its own sentence", Capture.THIN.contains("حاجة واضحة"));

        // ---- a capture becomes a screen ----
        AppMap.Screen fb = screen("com.facebook.katana", "الملف الشخصي", "الرئيسية", "بحث");
        ok("a capture with labels makes a screen", fb != null);
        eq("three nodes", "" + fb.nodes.size(), "3");
        ok("the signature is built, not empty", fb.signature.length() > 0);
        ok("an empty capture makes nothing", Capture.shot("com.facebook.katana", "",
                new ArrayList<MapBuild.Captured>()) == null);

        // ---- B3: a thin capture is nothing, not a weak map that later looks authoritative ----
        List<MapBuild.Captured> two = new ArrayList<MapBuild.Captured>();
        two.add(new MapBuild.Captured("زر", "a", "CLICK"));
        two.add(new MapBuild.Captured("زر تاني", "b", "CLICK"));
        ok("two nodes are not a screen", Capture.shot("com.facebook.katana", "", two) == null);
        List<MapBuild.Captured> three = new ArrayList<MapBuild.Captured>(two);
        three.add(new MapBuild.Captured("زر تالت", "c", "CLICK"));
        ok("three nodes are a screen", Capture.shot("com.facebook.katana", "", three) != null);

        // ---- B1: a password field never reaches the map, and a text field keeps its hint, not its text ----
        List<MapBuild.Captured> withSecret = new ArrayList<MapBuild.Captured>();
        withSecret.add(new MapBuild.Captured("الملف الشخصي", "id1", "CLICK"));
        withSecret.add(new MapBuild.Captured("الرئيسية", "id2", "CLICK"));
        withSecret.add(new MapBuild.Captured("بحث", "id3", "CLICK"));
        withSecret.add(new MapBuild.Captured("كلمة السر", "pass", "EDIT", true, ""));
        withSecret.add(new MapBuild.Captured("سر تاني", "pass2", "EDIT", true, ""));
        AppMap.Screen noPass = Capture.shot("com.example", "", withSecret);
        ok("the screen is still learned", noPass != null);
        eq("only the three buttons are kept", "" + noPass.nodes.size(), "3");
        ok("no password id is stored", !hasId(noPass, "pass"));
        ok("no password label is stored", !hasLabel(noPass, "كلمة السر"));

        List<MapBuild.Captured> withDraft = new ArrayList<MapBuild.Captured>();
        withDraft.add(new MapBuild.Captured("ابعت", "send", "CLICK"));
        withDraft.add(new MapBuild.Captured("الرد", "reply", "CLICK"));
        withDraft.add(new MapBuild.Captured("مسح", "clear", "CLICK"));
        // what he typed is the label, what the app hints at is the hint
        withDraft.add(new MapBuild.Captured("هيا نروح بكرة الساعة ٨", "input", "EDIT", false, "اكتب رسالة"));
        AppMap.Screen draft = Capture.shot("com.whatsapp", "", withDraft);
        ok("the screen is learned", draft != null);
        ok("what he typed is not stored", !hasLabel(draft, "هيا نروح بكرة"));
        ok("the hint is kept instead", hasLabel(draft, "اكتب رسالة"));
        ok("the field is still known by its id", hasId(draft, "input"));

        // ---- storing: replace, never pile up ----
        MapStore s = new MapStore();
        eq("nothing stored yet", "" + Learned.count(s), "0");
        eq("put returns the node count", "" + Learned.put(s, fb), "3");
        eq("one screen stored", "" + Learned.count(s), "1");
        eq("putting the same screen again replaces it", "" + Learned.put(s,
                screen("com.facebook.katana", "الملف الشخصي", "الرئيسية", "بحث")), "3");
        eq("still one screen", "" + Learned.count(s), "1");
        eq("a different screen is a new entry", "" + Learned.put(s,
                screen("com.facebook.katana", "الملف الشخصي", "الرئيسية")), "3");
        eq("now two", "" + Learned.count(s), "2");

        // ---- more apps, then delete one screen ----
        Learned.put(s, screen("com.whatsapp", "المحادثات", "الحالة"));
        Learned.put(s, screen("com.instagram.android", "الملف الشخصي", "الرئيسية"));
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
        eq("a row names the app and the count", Learned.row("واتساب", wa), "واتساب · ٣ عنصر");
        ok("a row without a name falls back to the package", Learned.row("", wa).startsWith("com.whatsapp"));

        // ---- wipe ----
        Learned.wipe(s);
        eq("wipe empties it", "" + Learned.count(s), "0");
        eq("an empty store reads as an empty map, not a crash", "" + Learned.load(s).screens.size(), "0");

        // ---- the cap ----
        MapStore full = new MapStore();
        for (int i = 0; i < Learned.MAX_SCREENS + 5; i++) {
            Learned.put(full, screen("com.app" + i, "زر"));
        }
        eq("stops at the cap", "" + Learned.count(full), "" + Learned.MAX_SCREENS);
        ok("the newest is kept", Learned.screens(full).get(0).pkg.equals("com.app" + (Learned.MAX_SCREENS + 4)));

        // ---- a label with a separator in it is stored flattened, never split into two fields ----
        MapStore t = new MapStore();
        Learned.put(t, screen("com.example", "زر\tفيه تاب", "زر عادي"));
        AppMap.Screen back = Learned.screens(t).get(0);
        eq("three nodes came back, not four", "" + back.nodes.size(), "3");
        eq("the label is kept whole, with the tab flattened", back.nodes.get(0).label, "زر فيه تاب");

        System.out.println("LearnedTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
