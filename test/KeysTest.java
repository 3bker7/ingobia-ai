import ai.ingobia.voice.Keys;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The key holder's list: add three, switch, delete one, wipe, and never show the key itself. */
public class KeysTest {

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

    static final class MapStore implements Keys.Store {
        final Map<String, String> map = new HashMap<String, String>();
        public String get(String name) { return map.get(name); }
        public void put(String name, String value) { map.put(name, value); }
    }

    public static void main(String[] a) {
        MapStore s = new MapStore();
        eq("starts empty", "" + Keys.all(s).size(), "0");
        ok("nothing selected yet", Keys.selected(s) == null);

        // ---- add three ----
        Keys.Entry g = Keys.add(s, "جروق شخصي", "groq", "", "llama-3.1-8b");
        Keys.Entry m = Keys.add(s, "جميني", "gemini", "", "gemini-1.5-flash");
        Keys.Entry n = Keys.add(s, "انفيديا", "nvidia", "https://integrate.api.nvidia.com/v1", "");
        ok("three entries", Keys.all(s).size() == 3);
        ok("ids are distinct", !g.id.equals(m.id) && !m.id.equals(n.id) && !g.id.equals(n.id));
        eq("the newest is the one in use", Keys.selectedId(s), n.id);
        eq("the label comes back", Keys.selected(s).label, "انفيديا");
        eq("the base url comes back", Keys.selected(s).base, "https://integrate.api.nvidia.com/v1");

        // ---- switch ----
        ok("switching works", Keys.select(s, g.id));
        eq("the switch sticks", Keys.selectedId(s), g.id);
        eq("the selected entry is the right one", Keys.selected(s).provider, "groq");
        ok("switching to nothing fails", !Keys.select(s, "k99"));
        eq("a bad switch changes nothing", Keys.selectedId(s), g.id);

        // ---- delete one ----
        ok("deleting the selected one works", Keys.remove(s, g.id));
        eq("two left", "" + Keys.all(s).size(), "2");
        ok("the selection moved to one that is left",
                Keys.selectedId(s).equals(m.id) || Keys.selectedId(s).equals(n.id));
        ok("deleting a stranger changes nothing", !Keys.remove(s, "k99"));
        eq("still two", "" + Keys.all(s).size(), "2");
        Keys.remove(s, Keys.selectedId(s));
        Keys.remove(s, Keys.selectedId(s));
        eq("none left", "" + Keys.all(s).size(), "0");
        eq("no selection when none is left", Keys.selectedId(s), "");
        ok("nothing selected", Keys.selected(s) == null);

        // ---- wipe ----
        Keys.add(s, "واحد", "groq", "", "");
        Keys.add(s, "اتنين", "gemini", "", "");
        Keys.wipe(s);
        eq("wipe empties the list", "" + Keys.all(s).size(), "0");
        eq("wipe clears the choice", Keys.selectedId(s), "");

        // ---- the list never shows the key ----
        String key = "gsk_9f2b7c41aa0d4e5f8b6c3a2d1e0f7788";
        String masked = Keys.maskTail(key);
        eq("only the tail", masked, "••••7788");
        ok("the mask never contains the key", !masked.contains(key));
        ok("the mask never contains the front of the key", !masked.contains("gsk_"));
        ok("a short key shows nothing", Keys.maskTail("abc").equals("••••"));
        ok("an empty key shows nothing", Keys.maskTail(null).equals("••••"));

        // ---- labels that contain the separator still round-trip ----
        MapStore t = new MapStore();
        Keys.add(t, "اسم\tفيه تاب", "groq", "", "");
        Keys.add(t, "سطر\nجديد", "gemini", "", "");
        List<Keys.Entry> back = Keys.all(t);
        eq("two entries after odd labels", "" + back.size(), "2");
        eq("a tab in a label survives", back.get(0).label, "اسم\tفيه تاب");
        eq("a newline in a label survives", back.get(1).label, "سطر\nجديد");

        // ---- provider names and slots ----
        eq("gemini name", Keys.providerName("gemini"), "Gemini");
        eq("custom name", Keys.providerName("custom"), "مفتاح آخر");
        eq("slot for an id", Keys.slotFor("k2"), "key_k2");

        // ---- the cap ----
        MapStore full = new MapStore();
        for (int i = 0; i < Keys.MAX; i++) Keys.add(full, "مفتاح " + i, "groq", "", "");
        eq("the list fills to its cap", "" + Keys.all(full).size(), "" + Keys.MAX);
        ok("one past the cap is refused", Keys.add(full, "زيادة", "groq", "", "") == null);
        eq("a refused add changes nothing", "" + Keys.all(full).size(), "" + Keys.MAX);

        System.out.println("KeysTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
