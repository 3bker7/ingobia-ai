package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The launcher dictionary, built from the labels on his own home screens: the label exactly as it is shown,
 * the names he says, the package when it can be resolved off-device, and the family. An unresolved label is
 * marked unverified rather than guessed, and the runtime resolves it from the installed apps on his phone,
 * which the app already reads.
 */
public final class Launcher {

    private Launcher() { }

    public static final class Item {
        public final String label;
        public final List<String> spoken = new ArrayList<String>();
        public final String pkg;       // "?" when it could not be resolved off-device
        public final String family;
        public final boolean verified;
        Item(String label, String pkg, String family, boolean verified) {
            this.label = label; this.pkg = pkg; this.family = family; this.verified = verified;
        }
        public boolean resolved() { return verified && !"?".equals(pkg); }
    }

    public final List<Item> items = new ArrayList<Item>();

    /**
     * هل التطبيق اللي قدامي هو اللي طلبت فتحه؟ الأسماء بتتكتب بشكلين (الاسم اللي في القائمة والحزمة نفسها)، فالمقارنة
     * بتقبل الاتنين، ومابتعتبرش الفراغ نجاح. الدليل على الفتح هو ده، مش إن startActivity اتنفذت (16 ديسمبر).
     */
    public static boolean opened(String front, String pkg) {
        if (front == null || pkg == null) return false;
        String f = front.trim(), p = pkg.trim();
        if (f.length() == 0 || p.length() == 0) return false;
        return f.equals(p) || f.startsWith(p + ".") || p.startsWith(f + ".");
    }

    public static Launcher parse(String text) {
        Launcher l = new Launcher();
        if (text == null) return l;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 5) continue;
            Item it = new Item(f[0].trim(), f[2].trim(), f[3].trim(), "1".equals(f[4].trim()));
            String[] names = f[1].split("\\|");
            for (int j = 0; j < names.length; j++) {
                String n = names[j].trim();
                if (n.length() > 0) it.spoken.add(n);
            }
            l.items.add(it);
        }
        return l;
    }

    /** The entry whose launcher label or spoken name matches exactly, or null. Never the nearest. */
    public Item find(String said) {
        String w = NameSlot.norm(said);
        if (w.length() == 0) return null;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (NameSlot.norm(it.label).equals(w)) return it;
            for (int j = 0; j < it.spoken.size(); j++) {
                if (NameSlot.norm(it.spoken.get(j)).equals(w)) return it;
            }
        }
        return null;
    }

    public int count(boolean verified) {
        int n = 0;
        for (int i = 0; i < items.size(); i++) if (items.get(i).verified == verified) n++;
        return n;
    }

    /**
     * The ordering rule, in one place: a system capability first, then an installed app, then unknown.
     * A label that is unresolved off-device is still usable at runtime, because the launcher on his phone
     * supplies the package; here it simply reports that it needs the device.
     */
    public static String resolve(String said, String appFromList) {
        String cap = Utilities.capability(said);
        if (cap.length() > 0) return "CAP:" + cap;
        if (appFromList != null && appFromList.length() > 0) return "APP:" + appFromList;
        return "";
    }
}
