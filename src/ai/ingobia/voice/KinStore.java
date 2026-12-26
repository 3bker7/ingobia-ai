package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * «خالتي = هدى»: the answer he gave once, kept on his own phone so it is not asked again.
 *
 * <p>main, 26 December: when the word does not settle the person, the app asks once and remembers the answer. It
 * stays until he changes it, it goes when the contact goes, and it has no expiry - a memory that forgets itself
 * after a month makes the app forget what he taught it. Nothing here leaves the phone: the store is the app's own
 * file, and {@link NameBook} already takes names back out of anything that does leave.
 *
 * <p>Pure with a {@link Store}, the way {@link Learned} is: the rules run on the phone's file and in a test over a
 * map, and the rule is the same in both.
 */
public final class KinStore {

    private KinStore() { }

    public static final String KEY = "kin_names";

    /** One word he taught, the name it points at, and the number it rings. */
    public static final class Link {
        public final String root;
        public final String name;
        public final String number;
        Link(String r, String n, String num) { root = r; name = n; number = num; }
    }

    public interface Store {
        String get(String name);
        void put(String name, String value);
    }

    static List<Link> load(Store s) {
        List<Link> out = new ArrayList<Link>();
        if (s == null) return out;
        String raw = s.get(KEY);
        if (raw == null || raw.length() == 0) return out;
        String[] lines = raw.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length() == 0) continue;
            String[] f = lines[i].split("\t");
            if (f.length < 3 || f[0].length() == 0) continue;
            out.add(new Link(f[0], f[1], f[2]));
        }
        return out;
    }

    static void save(Store s, List<Link> all) {
        if (s == null) return;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < all.size(); i++) {
            Link x = all.get(i);
            b.append(x.root).append('\t').append(x.name).append('\t').append(x.number).append('\n');
        }
        s.put(KEY, b.toString());
    }

    /**
     * The number he taught for the kinship word in this sentence, or "" when he taught none.
     *
     * <p>Read by the root, so «خالتي» and «خالة» find the same answer: they are the same person to him.
     */
    public static String numberFor(Store s, String said) {
        String root = Kin.rootIn(said);
        if (root.length() == 0) return "";
        List<Link> all = load(s);
        for (int i = 0; i < all.size(); i++) if (all.get(i).root.equals(root)) return all.get(i).number;
        return "";
    }

    /** The name he taught for the word, or "" - for saying it back to him. */
    public static String nameFor(Store s, String said) {
        String root = Kin.rootIn(said);
        if (root.length() == 0) return "";
        List<Link> all = load(s);
        for (int i = 0; i < all.size(); i++) if (all.get(i).root.equals(root)) return all.get(i).name;
        return "";
    }

    /** Remembers the answer he gave: this word means this person, from now on. */
    public static boolean remember(Store s, String said, String name, String number) {
        String root = Kin.rootIn(said);
        if (s == null || root.length() == 0) return false;
        if (name == null || name.trim().length() == 0) return false;
        if (number == null || number.trim().length() == 0) return false;
        List<Link> all = load(s);
        List<Link> kept = new ArrayList<Link>();
        for (int i = 0; i < all.size(); i++) if (!all.get(i).root.equals(root)) kept.add(all.get(i));
        kept.add(new Link(root, name.trim(), number.trim()));
        save(s, kept);
        return true;
    }

    /** He changed his mind, or the person is no longer the one he meant. */
    public static boolean forget(Store s, String said) {
        String root = Kin.rootIn(said);
        if (s == null || root.length() == 0) return false;
        List<Link> all = load(s);
        List<Link> kept = new ArrayList<Link>();
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).root.equals(root)) found = true;
            else kept.add(all.get(i));
        }
        if (!found) return false;
        save(s, kept);
        return true;
    }

    /**
     * Drops every answer whose contact is no longer on the phone, and says how many went.
     *
     * <p>main, 26 December: the contact going away is the one thing that ends a remembered answer. The app then
     * asks once more and learns again, instead of ringing a number that is not his aunt's any more.
     */
    public static int dropGone(Store s, List<String> numbersOnThePhone) {
        if (s == null) return 0;
        List<Link> all = load(s);
        List<Link> kept = new ArrayList<Link>();
        int gone = 0;
        for (int i = 0; i < all.size(); i++) {
            Link x = all.get(i);
            boolean here = false;
            for (int k = 0; numbersOnThePhone != null && k < numbersOnThePhone.size(); k++) {
                if (sameNumber(numbersOnThePhone.get(k), x.number)) { here = true; break; }
            }
            if (here) kept.add(x); else gone++;
        }
        if (gone > 0) save(s, kept);
        return gone;
    }

    /** A number written two ways is one number: «0100 123 4567» and «+201001234567» are the same line. */
    public static boolean sameNumber(String a, String b) {
        String x = digits(a), y = digits(b);
        if (x.length() == 0 || y.length() == 0) return false;
        if (x.equals(y)) return true;
        // the country code is how the same line is written twice: 01001234567 and 201001234567
        String sx = x.length() > 10 ? x.substring(x.length() - 10) : x;
        String sy = y.length() > 10 ? y.substring(y.length() - 10) : y;
        return sx.equals(sy);
    }

    static String digits(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') b.append(c);
            else if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
        }
        return b.toString();
    }
}
