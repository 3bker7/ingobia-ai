package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What each app calls each place inside it, and whether that has been seen on a screen.
 *
 * <p>The first half of {@code docs/SECTION-MAP.md} said a route per app is learned, not written down, because a
 * hard-coded guess per app is what breaks when an app moves a button. Main's decision of 23 December keeps both
 * halves by splitting the word: <b>which sections exist and what each app calls them is written</b> (this table), and
 * <b>the taps that reach a section are learned</b> (the route record). A name is a fact about an app's Arabic
 * interface; a tap sequence is a guess about a screen.
 *
 * <p>The rule that makes a written name safe is the state on the row:
 *
 * <ul>
 *   <li><b>unverified</b> - written from public knowledge of the app's interface, and never seen on a screen. Such a
 *       row may build a path and move along it, but it may not act on its own: on arrival the app reads the screen it
 *       stopped on and looks for the row's own words. A match is what turns the row into {@code verified}, because
 *       the screen is the evidence. No match means no execution, and the answer names what is missing.</li>
 *   <li><b>verified</b> - the words were seen on that app's screen. This is the only way a row ever becomes verified;
 *       nothing here sets it from a file, a guess or a version number.</li>
 * </ul>
 *
 * <p>A row may hold names and an anchor and nothing else. A tap sequence, a coordinate or a resource id in this
 * table is a defect, and {@link #defects} fails on it: those belong to the learned route, where they are checked
 * against the screen every time.
 */
public final class AppSections {

    public static final String UNVERIFIED = "unverified";
    public static final String VERIFIED = "verified";

    /** One app, one section: the words that app uses for it, and whether they were seen on its screen. */
    public static final class Row {
        public final String pkg;
        public final String section;
        public final String[] words;
        public final String anchor;
        public final String state;
        public final String note;

        Row(String pkg, String section, String[] words, String anchor, String state, String note) {
            this.pkg = pkg;
            this.section = section;
            this.words = words;
            this.anchor = anchor;
            this.state = state;
            this.note = note;
        }

        /** The same row, verified because its words were seen on a screen. The only door to {@code verified}. */
        public Row seen() {
            return new Row(pkg, section, words, anchor, VERIFIED, note);
        }
    }

    private final List<Row> rows = new ArrayList<Row>();

    private AppSections() { }

    public static AppSections parse(String tsv) {
        AppSections m = new AppSections();
        String[] lines = tsv == null ? new String[0] : tsv.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0 || line.startsWith("pkg\t") || line.startsWith("#")) continue;
            String[] f = line.split("\t");
            if (f.length < 5) continue;
            String pkg = f[0].trim();
            String section = f[1].trim();
            String[] words = split(f[2]);
            String anchor = f[3].trim();
            String state = f[4].trim();
            if (pkg.length() == 0 || section.length() == 0 || words.length == 0) continue;
            m.rows.add(new Row(pkg, section, words, anchor, state, f.length > 5 ? f[5].trim() : ""));
        }
        return m;
    }

    private static String[] split(String raw) {
        if (raw == null) return new String[0];
        String[] parts = raw.split(",");
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.length() > 0) out.add(p);
        }
        return out.toArray(new String[0]);
    }

    private static AppSections cached;

    public static synchronized AppSections load(java.io.InputStream in) {
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            cached = parse(new String(out.toByteArray(), "UTF-8"));
            return cached;
        } catch (Throwable t) {
            return cached == null ? parse("") : cached;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
        }
    }

    public static AppSections shipped() {
        AppSections m = cached;
        if (m != null) return m;
        return parse(Io.readText(new java.io.File("assets/app-sections.tsv")));
    }

    public List<Row> all() { return new ArrayList<Row>(rows); }

    public int size() { return rows.size(); }

    /** The row for one app and one section, or null when this app has no row for it. */
    public Row row(String pkg, String section) {
        Row exact = rowExact(pkg, section);
        if (exact != null) return exact;
        // ONE APP, MANY PACKAGE NAMES (main, 26 December). The phone's Instagram is com.instagram.android, the table's
        // row is com.instagram, and the registry calls it com.instagram.lite - so a lookup that only knows the exact
        // string is a lookup two of the three callers cannot use: row("com.instagram.android","status") was null and
        // the phone heard «مش لاقي «» في انستجرام». The walk goes up the package to the shortest name the table
        // actually has, which is a rule on any package (basic, lite, pro, business) and not a list of variants.
        String p = pkg == null ? "" : pkg.trim();
        while (p.lastIndexOf('.') > 0) {
            p = p.substring(0, p.lastIndexOf('.'));
            Row hit = rowExact(p, section);
            if (hit != null) return hit;
        }
        return null;
    }

    /** The row for this exact package string, with no family walk. */
    public Row rowExact(String pkg, String section) {
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (r.pkg.equals(pkg) && r.section.equals(section)) return r;
        }
        return null;
    }

    /** The package the table holds for this app's family: com.instagram.android -> com.instagram. Empty when none. */
    public String familyOf(String pkg) {
        String p = pkg == null ? "" : pkg.trim();
        if (hasPkg(p)) return p;
        while (p.lastIndexOf('.') > 0) {
            p = p.substring(0, p.lastIndexOf('.'));
            if (hasPkg(p)) return p;
        }
        return "";
    }

    private boolean hasPkg(String pkg) {
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).pkg.equals(pkg)) return true;
        return false;
    }

    /** The words this app uses for the section, or empty when it has no row: the vocabulary's own words then. */
    public String[] words(String pkg, String section) {
        Row r = row(pkg, section);
        return r == null ? new String[0] : r.words;
    }

    /**
     * A row that carries a tap sequence, a coordinate or a resource id is a route written into the name table, and
     * that is the thing this file exists to keep out: those belong to the learned record, checked on the screen.
     */
    public static boolean looksLikeRoute(Row r) {
        if (r == null) return false;
        String all = r.anchor + " " + r.note;
        for (int i = 0; i < r.words.length; i++) all = all + " " + r.words[i];
        String s = all.trim();
        if (s.matches(".*[0-9٠-٩].*")) return true;
        if (s.indexOf(":id/") >= 0 || s.indexOf("→") >= 0 || s.indexOf("->") >= 0) return true;
        String low = s.toLowerCase();
        return low.indexOf("tap ") >= 0 || low.indexOf("اضغط ") >= 0 || low.indexOf("دوس ") >= 0;
    }

    /** What happened when the app arrived somewhere and read the screen. */
    public static final class Arrival {
        public final boolean arrived;
        public final String said;

        Arrival(boolean arrived, String said) { this.arrived = arrived; this.said = said; }
    }

    /**
     * Read the screen the app stopped on and look for the row's own words. This is the whole safety of a written
     * name: an unverified row may walk, and only a screen it can read makes it verified. What is said when nothing
     * matches names the missing word and what was actually there, so the sentence is a repair and not a refusal.
     */
    public static Arrival arrival(Row r, List<String> screenLabels, String appName) {
        if (r == null) return new Arrival(false, "مفيش صف للقسم ده في البرنامج ده");
        List<String> labels = screenLabels == null ? new ArrayList<String>() : screenLabels;
        List<String> folded = new ArrayList<String>();
        for (int i = 0; i < labels.size(); i++) folded.add(Sections.fold(labels.get(i)));
        String[] wanted = new String[r.words.length + 1];
        for (int i = 0; i < r.words.length; i++) wanted[i] = r.words[i];
        wanted[r.words.length] = r.anchor;
        for (int i = 0; i < wanted.length; i++) {
            String w = Sections.fold(wanted[i]);
            if (w.length() == 0) continue;
            for (int j = 0; j < folded.size(); j++) {
                if (folded.get(j).equals(w) || folded.get(j).indexOf(w) >= 0) return new Arrival(true, "");
            }
        }
        String look = r.anchor.length() > 0 ? r.anchor : r.words[0];
        StringBuilder seen = new StringBuilder();
        for (int i = 0; i < labels.size() && i < 5; i++) {
            if (seen.length() > 0) seen.append("، ");
            seen.append("«").append(labels.get(i).trim()).append("»");
        }
        String what = seen.length() == 0 ? "مفيش حاجة مقروءة على الشاشة" : seen.toString();
        return new Arrival(false, "مش لاقي «" + look + "» في " + (appName == null ? "البرنامج" : appName)
                + "، اللي لاقيته " + what);
    }

    /** An unverified row may not act on its own, whatever it says; only a screen makes it able to. */
    public static boolean mayExecuteAlone(Row r) {
        return r != null && VERIFIED.equals(r.state);
    }

    /**
     * The table's own defects, in the shape the section vocabulary already uses for its clashes: a row that looks
     * like a route, a section the vocabulary does not know, a word claimed by two sections in the same app, a state
     * that is neither of the two, and an anchor that is empty (an anchor is what the arrival check looks for).
     */
    public static List<String> defects(AppSections m, Sections vocab) {
        List<String> out = new ArrayList<String>();
        List<Row> all = m == null ? new ArrayList<Row>() : m.all();
        for (int i = 0; i < all.size(); i++) {
            Row r = all.get(i);
            String where = r.pkg + "/" + r.section;
            if (looksLikeRoute(r)) out.add(where + ": looks like a route, and this table holds names");
            if (vocab != null && vocab.of(r.section) == null) out.add(where + ": the section is not in the vocabulary");
            if (!UNVERIFIED.equals(r.state) && !VERIFIED.equals(r.state)) out.add(where + ": state «" + r.state + "»");
            if (r.anchor.length() == 0) out.add(where + ": no anchor, so arrival could never be checked");
            for (int j = 0; j < all.size(); j++) {
                Row o = all.get(j);
                if (o == r || !o.pkg.equals(r.pkg) || o.section.equals(r.section)) continue;
                for (int a = 0; a < r.words.length; a++) {
                    for (int b = 0; b < o.words.length; b++) {
                        if (Sections.fold(r.words[a]).equals(Sections.fold(o.words[b]))
                                && r.words[a].compareTo(o.words[b]) <= 0) {
                            out.add(where + ": «" + r.words[a] + "» is also " + o.section);
                        }
                    }
                }
            }
        }
        return out;
    }
}
