package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The app registry: for each known app, its package, the names people call it, and the deep links that open
 * a specific screen. Data, versioned separately from the code. It can only propose a way in; whether the app
 * is installed and whether the link works is decided on the phone, and a link that fails falls back to the
 * app's own home with a sentence saying so.
 */
public final class Registry {

    private Registry() { }

    public static final class Entry {
        public final String pkg;
        public final List<String> names = new ArrayList<String>();
        public final List<String[]> links = new ArrayList<String[]>(); // {screen, uri}
        public final String confidence;   // verified-doc, plausible
        Entry(String pkg, String confidence) { this.pkg = pkg; this.confidence = confidence; }
        /** The uri for a screen, or "" when this app has no link for it. */
        public String link(String screen) {
            for (int i = 0; i < links.size(); i++) {
                if (links.get(i)[0].equals(screen)) return links.get(i)[1];
            }
            return "";
        }
    }

    public final List<Entry> entries = new ArrayList<Entry>();

    public static Registry parse(String text) {
        Registry r = new Registry();
        if (text == null) return r;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (!f[0].equals("APP") || f.length < 4) continue;
            Entry e = new Entry(f[1].trim(), f.length > 4 ? f[4].trim() : "plausible");
            String[] names = f[2].split("\\|");
            for (int j = 0; j < names.length; j++) {
                String n = names[j].trim();
                if (n.length() > 0) e.names.add(n);
            }
            String[] links = f[3].split("\\|");
            for (int j = 0; j < links.length; j++) {
                int eq = links[j].indexOf('=');
                if (eq > 0) e.links.add(new String[]{links[j].substring(0, eq).trim(), links[j].substring(eq + 1).trim()});
            }
            r.entries.add(e);
        }
        return r;
    }

    /** The entry whose name matches what he said, or null. Exact after normalisation, never nearest. */
    public Entry find(String said) {
        String w = NameSlot.norm(said);
        if (w.length() == 0) return null;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            for (int j = 0; j < e.names.size(); j++) {
                if (NameSlot.norm(e.names.get(j)).equals(w)) return e;
            }
        }
        return null;
    }

    /** Every entry with a link for that screen: profile, chat, search, feed, app. */
    public List<Entry> withLink(String screen) {
        List<Entry> out = new ArrayList<Entry>();
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).link(screen).length() > 0) out.add(entries.get(i));
        }
        return out;
    }

    public int count(String confidence) {
        int n = 0;
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).confidence.equals(confidence)) n++;
        return n;
    }
}
