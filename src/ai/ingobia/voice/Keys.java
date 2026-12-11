package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The list of saved keys: what each one is called, which provider it is for, and which one is in use.
 * The keys themselves are never here. This class only holds labels and choices, and it is given a
 * Store so the same logic runs on the phone's preferences and in a test.
 *
 * The rules it keeps: adding selects the new key, deleting the selected one falls back to the first
 * that is left, and nothing in this file ever holds or prints key text.
 */
public final class Keys {

    public static final String LIST = "keys_list";
    public static final String SELECTED = "keys_selected";
    public static final int MAX = 12;

    /** Where the list and the choice live: SharedPreferences on the phone, a map in a test. */
    public interface Store {
        String get(String name);
        void put(String name, String value);
    }

    public static final class Entry {
        public final String id;
        public final String label;
        public final String provider;
        public final String base;
        public final String model;

        Entry(String id, String label, String provider, String base, String model) {
            this.id = id == null ? "" : id;
            this.label = label == null ? "" : label;
            this.provider = provider == null ? "" : provider;
            this.base = base == null ? "" : base;
            this.model = model == null ? "" : model;
        }
    }

    private Keys() { }

    public static List<Entry> all(Store s) {
        List<Entry> out = new ArrayList<Entry>();
        if (s == null) return out;
        String raw = s.get(LIST);
        if (raw == null || raw.length() == 0) return out;
        String[] rows = raw.split("\n", -1);
        for (int i = 0; i < rows.length; i++) {
            String row = rows[i];
            if (row.length() == 0) continue;
            String[] f = row.split("\t", -1);
            if (f.length < 5) continue;
            String id = un(f[0]);
            if (id.length() == 0) continue;
            out.add(new Entry(id, un(f[1]), un(f[2]), un(f[3]), un(f[4])));
        }
        return out;
    }

    public static String selectedId(Store s) {
        if (s == null) return "";
        String id = s.get(SELECTED);
        if (id == null) return "";
        // a selection that points at nothing is no selection
        List<Entry> list = all(s);
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(id)) return id;
        return "";
    }

    public static Entry selected(Store s) {
        String id = selectedId(s);
        if (id.length() == 0) return null;
        List<Entry> list = all(s);
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(id)) return list.get(i);
        return null;
    }

    /** Adds one and makes it the one in use. Returns null when the list is full. */
    public static Entry add(Store s, String label, String provider, String base, String model) {
        if (s == null) return null;
        List<Entry> list = all(s);
        if (list.size() >= MAX) return null;
        Entry e = new Entry(nextId(list), label, provider, base, model);
        list.add(e);
        save(s, list);
        s.put(SELECTED, e.id);
        return e;
    }

    public static boolean select(Store s, String id) {
        if (s == null || id == null) return false;
        List<Entry> list = all(s);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                s.put(SELECTED, id);
                return true;
            }
        }
        return false;
    }

    /** Removes one. If it was the one in use, the first that is left takes over; none left means none. */
    public static boolean remove(Store s, String id) {
        if (s == null || id == null) return false;
        List<Entry> list = all(s);
        List<Entry> kept = new ArrayList<Entry>();
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) found = true;
            else kept.add(list.get(i));
        }
        if (!found) return false;
        save(s, kept);
        String sel = selectedId(s);
        if (sel.length() == 0) {
            // selectedId already refuses a dangling id; pick the first survivor explicitly
            s.put(SELECTED, kept.size() > 0 ? kept.get(0).id : "");
        }
        return true;
    }

    public static void wipe(Store s) {
        if (s == null) return;
        s.put(LIST, "");
        s.put(SELECTED, "");
    }

    /** Where the encrypted text for one entry lives. */
    public static String slotFor(String id) {
        return "key_" + (id == null ? "" : id);
    }

    /**
     * What the list may show: the last four characters behind dots. Never the front of the key, because
     * the front is the part that names the provider and the part a screenshot leaks.
     */
    public static String maskTail(String key) {
        String k = key == null ? "" : key.trim();
        if (k.length() < 8) return "••••";
        return "••••" + k.substring(k.length() - 4);
    }

    public static String providerName(String provider) {
        String p = provider == null ? "" : provider.trim();
        if ("gemini".equals(p)) return "Gemini";
        if ("groq".equals(p)) return "Groq";
        if ("nvidia".equals(p)) return "Nvidia";
        if ("custom".equals(p) || p.length() == 0) return "مفتاح آخر";
        return p;
    }

    // ---- storage ----

    private static void save(Store s, List<Entry> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            if (i > 0) sb.append('\n');
            sb.append(esc(e.id)).append('\t').append(esc(e.label)).append('\t')
                    .append(esc(e.provider)).append('\t').append(esc(e.base)).append('\t')
                    .append(esc(e.model));
        }
        s.put(LIST, sb.toString());
    }

    private static String nextId(List<Entry> list) {
        int n = 1;
        while (true) {
            String id = "k" + n;
            boolean used = false;
            for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(id)) used = true;
            if (!used) return id;
            n++;
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
    }

    private static String un(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(i + 1);
                if (n == '\\') { sb.append('\\'); i++; continue; }
                if (n == 't') { sb.append('\t'); i++; continue; }
                if (n == 'n') { sb.append('\n'); i++; continue; }
            }
            sb.append(c);
        }
        return sb.toString();
    }
}
