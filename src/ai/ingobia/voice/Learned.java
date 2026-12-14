package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The screens this phone has learned, as one map: what each app looks like, keyed by its signature so a
 * screen captured twice replaces itself instead of piling up. Pure data with a Store, so the same rules
 * run on the phone's files and in a test.
 *
 * Nothing here presses anything. It only remembers what was on the screen when he asked it to look.
 */
public final class Learned {

    public static final String KEY = "learned_screens";

    /** A phone cannot learn more screens than it can use; past this the oldest go. */
    public static final int MAX_SCREENS = 60;

    public interface Store {
        String get(String name);
        void put(String name, String value);
    }

    private Learned() { }

    public static AppMap load(Store s) {
        if (s == null) return new AppMap();
        String raw = s.get(KEY);
        if (raw == null || raw.length() == 0) return new AppMap();
        try { return AppMap.decode(raw); } catch (Throwable t) { return new AppMap(); }
    }

    public static List<AppMap.Screen> screens(Store s) {
        return load(s).screens;
    }

    public static int count(Store s) {
        return load(s).screens.size();
    }

    /** Stores one screen, replacing the same package and signature. Returns its node count, 0 when nothing. */
    public static int put(Store s, AppMap.Screen screen) {
        if (!Learners.mayLearn("Learned.put")) return 0;         // row 19
        if (s == null || screen == null || screen.signature.length() == 0) return 0;
        List<AppMap.Screen> all = screens(s);
        List<AppMap.Screen> kept = new ArrayList<AppMap.Screen>();
        for (int i = 0; i < all.size(); i++) {
            AppMap.Screen x = all.get(i);
            if (x.pkg.equals(screen.pkg) && x.signature.equals(screen.signature)) continue;
            kept.add(x);
        }
        kept.add(0, screen);                      // the newest first, so the list reads newest to oldest
        while (kept.size() > MAX_SCREENS) kept.remove(kept.size() - 1);
        save(s, kept);
        return screen.nodes.size();
    }

    public static boolean remove(Store s, String pkg, String signature) {
        if (s == null || pkg == null || signature == null) return false;
        List<AppMap.Screen> all = screens(s);
        List<AppMap.Screen> kept = new ArrayList<AppMap.Screen>();
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            AppMap.Screen x = all.get(i);
            if (x.pkg.equals(pkg) && x.signature.equals(signature)) found = true;
            else kept.add(x);
        }
        if (!found) return false;
        save(s, kept);
        return true;
    }

    /** One app's screens go, the rest stay. */
    public static int removeApp(Store s, String pkg) {
        if (s == null || pkg == null) return 0;
        List<AppMap.Screen> all = screens(s);
        List<AppMap.Screen> kept = new ArrayList<AppMap.Screen>();
        int gone = 0;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).pkg.equals(pkg)) gone++;
            else kept.add(all.get(i));
        }
        if (gone > 0) save(s, kept);
        return gone;
    }

    public static void wipe(Store s) {
        if (s == null) return;
        s.put(KEY, "");
    }

    /** «فيسبوك · 12 عنصر» — one row per learned screen, for the page that lists them. */
    public static String row(String appName, AppMap.Screen screen) {
        if (screen == null) return "";
        String app = appName == null || appName.trim().length() == 0 ? screen.pkg : appName.trim();
        return app + " · " + Calc.toArabicDigits(String.valueOf(screen.nodes.size())) + " عنصر";
    }

    private static void save(Store s, List<AppMap.Screen> list) {
        AppMap m = new AppMap();
        for (int i = 0; i < list.size(); i++) m.add(list.get(i));
        s.put(KEY, m.encode());
    }
}
