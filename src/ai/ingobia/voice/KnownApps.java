package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

/**
 * Whether what he said after «شوف» is an app or a subject.
 *
 * <p>Ahmed's correction, 15 December: «شوف الواتساب» means open WhatsApp - he said the opposite earlier and corrected
 * himself. So «شوف» plus an app name opens it, and «شوف» plus a subject is a search. Telling the two apart needs the
 * app list, and this is the pure one: the same assets/apps.tsv the phone ships, every name and every variant of it.
 *
 * <p>Pure, so the decision is measured on a computer without a device.
 */
public final class KnownApps {

    private static Set<String> names;

    private KnownApps() { }

    /** Load the shipped app list. Called once; later calls keep the first answer. */
    public static synchronized void load(String path) throws IOException {
        if (names != null) return;
        load(new FileInputStream(path));
    }

    /** Load from an open stream, for the tests. */
    public static synchronized void load(InputStream in) throws IOException {
        Set<String> set = new HashSet<String>();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        String line;
        while ((line = r.readLine()) != null) {
            if (line.length() == 0 || line.charAt(0) == '#') continue;
            String[] cells = line.split("\t");
            if (cells.length < 5) continue;
            for (int i = 1; i < cells.length; i++) {
                String w = key(cells[i]);
                if (w.length() > 0) set.add(w);
            }
        }
        r.close();
        names = set;
    }

    /** Whether the shipped list is loaded. Before it is, nothing may be called a subject either. */
    public static synchronized boolean loaded() { return names != null; }

    /** Whether this word or phrase is one of the app names he says. False until the list is loaded: no guessing. */
    public static boolean names(String said) {
        if (names == null) return false;
        String w = key(said);
        if (w.length() == 0) return false;
        if (names.contains(w)) return true;
        String[] tok = w.split("\\s+");
        for (int n = Math.min(3, tok.length); n >= 1; n--) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) { if (i > 0) sb.append(' '); sb.append(tok[i]); }
            if (names.contains(sb.toString())) return true;
        }
        return false;
    }

    static String key(String s) {
        if (s == null) return "";
        String n = NameSlot.norm(Normalize.of(s)).trim();
        return n.replaceAll("\\s+", " ");
    }

    /** Only for tests: forget the list. */
    /** Only for tests: forget the list. */
    public static synchronized void reset() { names = null; }
}
