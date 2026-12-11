package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What one app looks like on his phone, learned from his own screen rather than guessed: the package, a
 * screen signature built from stable labels and ids, the actionable nodes on that screen, and where each
 * one leads. Pure data with pure lookups, so the automation only performs taps and never decides.
 * Nothing here uses coordinates: a screen is recognised by what it says, and an unrecognised screen is
 * reported as unknown instead of being guessed at.
 */
public final class AppMap {

    /** One actionable thing on a screen: what it says, what it is called, and where it goes. */
    public static final class Node {
        public final String label;   // «الملف الشخصي» as the app shows it
        public final String id;      // resource id when the app exposes one, else ""
        public final String kind;    // CLICK, EDIT, BACK
        public final String leadsTo; // the signature of the screen it opens, or ""
        public Node(String label, String id, String kind, String leadsTo) {
            this.label = label == null ? "" : label;
            this.id = id == null ? "" : id;
            this.kind = kind == null ? "CLICK" : kind;
            this.leadsTo = leadsTo == null ? "" : leadsTo;
        }
    }

    /** One screen: the package, its signature, and what can be done on it. */
    public static final class Screen {
        public final String pkg;
        public final String signature;
        public final String title;
        public final List<Node> nodes = new ArrayList<Node>();
        public Screen(String pkg, String signature, String title) {
            this.pkg = pkg == null ? "" : pkg;
            this.signature = signature == null ? "" : signature;
            this.title = title == null ? "" : title;
        }
        public Screen add(Node n) { if (n != null) nodes.add(n); return this; }
    }

    public final List<Screen> screens = new ArrayList<Screen>();

    public AppMap add(Screen s) { if (s != null) screens.add(s); return this; }

    /** The screen this map knows for that package and signature, or null when it is an unknown screen. */
    public Screen find(String pkg, String signature) {
        if (pkg == null || signature == null) return null;
        for (int i = 0; i < screens.size(); i++) {
            Screen s = screens.get(i);
            if (s.pkg.equals(pkg) && s.signature.equals(signature)) return s;
        }
        return null;
    }

    /** The node on that screen whose label matches what he asked for, or null. Never a nearest guess. */
    public Node nodeFor(Screen s, String wanted) {
        if (s == null || wanted == null) return null;
        String w = NameSlot.norm(wanted);
        if (w.length() == 0) return null;
        for (int i = 0; i < s.nodes.size(); i++) {
            if (NameSlot.norm(s.nodes.get(i).label).equals(w)) return s.nodes.get(i);
        }
        return null;
    }

    // ---- the terminology: what each app calls the same thing ----

    /** The words he uses, mapped to what each app calls it. First match wins, per package. */
    public static String term(String pkg, String said) {
        String w = NameSlot.norm(said);
        if (w.length() == 0) return "";
        boolean fb = pkg != null && pkg.startsWith("com.facebook.katana");
        boolean lite = pkg != null && pkg.startsWith("com.facebook.lite");
        boolean ig = pkg != null && pkg.startsWith("com.instagram.android");
        boolean tt = pkg != null && pkg.startsWith("com.zhiliaoapp.musically");
        if (w.equals(NameSlot.norm("بروفايلي")) || w.equals(NameSlot.norm("صفحتي"))
                || w.equals(NameSlot.norm("حسابي")) || w.equals(NameSlot.norm("الملف الشخصي"))) {
            if (fb || lite) return "الملف الشخصي";
            if (ig) return "الملف الشخصي";
            if (tt) return "الملف الشخصي";
            return "الملف الشخصي";
        }
        if (w.equals(NameSlot.norm("الحالة")) || w.equals(NameSlot.norm("ستوري"))) {
            if (ig || tt) return "قصتك";
            return "الحالة";
        }
        if (w.equals(NameSlot.norm("بحث")) || w.equals(NameSlot.norm("دور"))) return "بحث";
        return said.trim();
    }

    // ---- storage: one line per node, tabs inside a field removed ----

    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < screens.size(); i++) {
            Screen s = screens.get(i);
            for (int j = 0; j < s.nodes.size(); j++) {
                Node n = s.nodes.get(j);
                if (sb.length() > 0) sb.append('\n');
                sb.append(fix(s.pkg)).append('\t').append(fix(s.signature)).append('\t')
                  .append(fix(s.title)).append('\t').append(fix(n.label)).append('\t')
                  .append(fix(n.id)).append('\t').append(fix(n.kind)).append('\t').append(fix(n.leadsTo));
            }
        }
        return sb.toString();
    }

    public static AppMap decode(String text) {
        AppMap m = new AppMap();
        if (text == null) return m;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            if (f.length < 7) continue;
            Screen s = m.find(f[0], f[1]);
            if (s == null) { s = m.add(new Screen(f[0], f[1], f[2])).screens.get(m.screens.size() - 1); }
            s.add(new Node(f[3], f[4], f[5], f[6]));
        }
        return m;
    }

    private static String fix(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').trim();
    }
}
