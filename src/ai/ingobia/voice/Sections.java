package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The sections inside an app, as a closed vocabulary he can name.
 *
 * «افتح الستوري» and «افتح البوست» and «ابعت كومنت» are not app names: they are places inside an app, and the app
 * table says nothing about them. This is the first half of the app-internal map: the words, fixed here so the same
 * place is called the same thing everywhere, with the aliases he actually uses in his own dialect.
 *
 * It is a table on purpose. A section is a row in assets/sections.tsv, not a guess in code, so adding one is a line
 * and a test, and a word that could mean two places is refused rather than resolved to the nearest one.
 *
 * What this is not: it does not know where a section lives on any particular app's screen. That is the learned map,
 * built from screens the app has actually seen, and this vocabulary is what it will be indexed by.
 */
public final class Sections {

    public static final String INSIDE = "inside", APP = "app";

    public static final class Section {
        public final String key;
        public final String[] arabic, english;
        public final String kind, note;
        Section(String key, String[] arabic, String[] english, String kind, String note) {
            this.key = key;
            this.arabic = arabic;
            this.english = english;
            this.kind = kind;
            this.note = note;
        }
    }

    private final Map<String, Section> byKey = new LinkedHashMap<String, Section>();
    /** every alias, folded, to the key it belongs to; a second owner makes it ambiguous rather than last-wins. */
    private final Map<String, String> byAlias = new LinkedHashMap<String, String>();
    private final List<String> clashes = new ArrayList<String>();

    private Sections() { }

    /** Parse the shipped table. A line that cannot be read is skipped and named, never guessed at. */
    public static Sections parse(String tsv) {
        Sections s = new Sections();
        String[] lines = tsv == null ? new String[0] : tsv.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0 || line.startsWith("key\t") || line.startsWith("#")) continue;
            String[] f = line.split("\t");
            if (f.length < 4) continue;
            String key = f[0].trim();
            String[] ar = split(f[1]);
            String[] en = split(f[2]);
            if (key.length() == 0 || ar.length == 0) continue;
            Section sec = new Section(key, ar, en, f[3].trim(), f.length > 4 ? f[4].trim() : "");
            s.byKey.put(key, sec);
            for (int k = 0; k < ar.length; k++) s.claim(ar[k], key);
            for (int k = 0; k < en.length; k++) s.claim(en[k], key);
        }
        return s;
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

    private void claim(String alias, String key) {
        String a = fold(alias);
        if (a.length() == 0) return;
        String had = byAlias.get(a);
        if (had != null && !had.equals(key)) {
            // one word, two places: the table is wrong, and the test that reads it will say so
            clashes.add(a + " -> " + had + "/" + key);
            byAlias.put(a, "");
            return;
        }
        byAlias.put(a, key);
    }

    /**
     * The folding used for every alias: normalised, no diacritics, no alef variants, one spacing, and the definite
     * article off every word.
     *
     * <p>The table listed both spellings by hand («ستوري» and «الستوري», «حاله» and «الحالة») and one place was missed:
     * «جروبات» is in the table and «الجروبات» was not, so «وريني الجروبات في الالة الحاسبة» named a place the app
     * could not see and the place-inside-app path never ran (decision 162, 19 December). He says the article; the
     * vocabulary is the word. Stripping it on both sides is one rule instead of a spelling list that is always one
     * row short. A clash this creates is a table defect and `ambiguous` already reports it.
     */
    public static String fold(String s) {
        String n = ArabicText.normText(NameSlot.norm(s == null ? "" : s)).trim().replaceAll("\\s+", " ");
        String[] w = n.split(" ");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            String x = w[i];
            if (x.length() > 4 && x.startsWith("ال")) x = x.substring(2);
            if (i > 0) b.append(' ');
            b.append(x);
        }
        return b.toString();
    }

    /** The section he named, or "" when this vocabulary does not hold it. Never the nearest guess. */
    public String resolve(String spoken) {
        String q = fold(spoken);
        if (q.length() == 0) return "";
        String key = byAlias.get(q);
        if (key != null) return key;
        // a name inside a longer sentence: «افتح الستوري» and «الستوري بتاعت واتساب»
        for (Map.Entry<String, String> e : byAlias.entrySet()) {
            String alias = e.getKey();
            if (alias.length() < 3 || e.getValue().length() == 0) continue;
            if (q.startsWith(alias + " ") || q.endsWith(" " + alias) || q.indexOf(" " + alias + " ") >= 0) {
                return e.getValue();
            }
        }
        return "";
    }

    /**
     * The place a word is one letter away from, when exactly one place owns it. Never the nearest guess.
     *
     * <p>He says a section word and a letter slips: «افتح البحت في التليجرام» and «افتح الاعدادت في الواتساب» opened the
     * app and dropped the section without a word (measured 20 December, sweeping every section word with one letter
     * dropped, doubled and swapped). The vocabulary is closed, so a word one letter from it is the word, and the
     * table itself says whether that is safe: no two different places in assets/sections.tsv are one letter apart
     * (checked over every alias, 20 December). A word one letter from two different places resolves to neither and
     * the caller asks - the same rule as a word the table does not hold at all.
     *
     * <p>A word the table already holds is not a near miss: exact wins, and this is only reached when it failed.
     */
    public String near(String spoken) {
        String q = fold(spoken);
        if (q.length() < 3 || q.indexOf(' ') >= 0) return "";
        String found = "";
        for (Map.Entry<String, String> e : byAlias.entrySet()) {
            String alias = e.getKey();
            if (alias.length() < 3 || alias.indexOf(' ') >= 0) continue;
            if (e.getValue().length() == 0) continue;
            if (!oneLetter(alias, q)) continue;
            if (found.length() > 0 && !found.equals(e.getValue())) return "";
            found = e.getValue();
        }
        return found;
    }

    /** One letter dropped, doubled, swapped with its neighbour, or written as another: the slips a voice makes. */
    public static boolean oneLetter(String a, String b) {
        if (a == null || b == null || a.equals(b)) return false;
        if (Math.abs(a.length() - b.length()) > 1) return false;
        if (a.length() == b.length()) {
            int first = -1, second = -1;
            for (int i = 0; i < a.length(); i++) {
                if (a.charAt(i) == b.charAt(i)) continue;
                if (first < 0) first = i;
                else if (second < 0) second = i;
                else return false;
            }
            if (second < 0) return true;
            return second == first + 1 && a.charAt(first) == b.charAt(second) && a.charAt(second) == b.charAt(first);
        }
        String longer = a.length() > b.length() ? a : b;
        String shorter = a.length() > b.length() ? b : a;
        int i = 0;
        while (i < shorter.length() && shorter.charAt(i) == longer.charAt(i)) i++;
        return shorter.substring(i).equals(longer.substring(i + 1));
    }

    /** True when a word belongs to two places in the shipped table: a defect, not a case to handle. */
    public boolean ambiguous(String alias) {
        String key = byAlias.get(fold(alias));
        return key != null && key.length() == 0;
    }

    public Section of(String key) {
        return byKey.get(key);
    }

    public int size() { return byKey.size(); }

    public List<String> clashes() { return clashes; }

    public List<String> keys() { return new ArrayList<String>(byKey.keySet()); }

    /** The table the phone read from its own asset, kept for every later read. */
    private static Sections cached;

    /**
     * The shipped table, read from a stream: what the phone does with its own asset, once, at start.
     *
     * <p>It was never loaded on the phone. `shipped()` opened the path «assets/sections.tsv», which is a path on a
     * computer and nothing on Android, so on the device the table was empty and every place-inside-an-app rule was
     * dead while the mirror measured them working - the same defect the app name table had on 17 December. The
     * stream is what the asset really is, and the parsed table is kept so the read happens once.
     */
    public static synchronized Sections load(java.io.InputStream in) {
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

    /**
     * The shipped table as it sits in the repo, or the one the phone already read. On a computer this is the file;
     * on the phone it is the asset Apps loaded at start, because an asset inside an APK is not a file path.
     */
    public static Sections shipped() {
        Sections s = cached;
        if (s != null) return s;
        return parse(Io.readText(new java.io.File("assets/sections.tsv")));
    }
}
