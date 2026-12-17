package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A name he said, turned into the app he meant, or into a question when it could be two.
 *
 * <p>The table behind this is generated (tools/app_variants.py) and every row says which transform made it, so a
 * variant that is wrong can be traced to a transform rather than hunted line by line. Two rules keep it honest:
 * a variant that maps to more than one app is an ambiguity and is answered by asking, never by picking the
 * likelier one; and an app whose package was never confirmed on a device still resolves by name, it just cannot
 * be opened by package.
 */
public final class AppNames {

    public static final class Hit {
        public final String pkg, arabic, english, variant;
        public final boolean verified;

        Hit(String pkg, String arabic, String english, boolean verified, String variant) {
            this.pkg = pkg == null ? "" : pkg;
            this.arabic = arabic == null ? "" : arabic;
            this.english = english == null ? "" : english;
            this.verified = verified;
            this.variant = variant == null ? "" : variant;
        }

        /** The name to say back to him: Arabic first, because that is what he would say. */
        public String name() { return arabic.length() > 0 ? arabic : english; }
    }

    public static final class Answer {
        public final Hit app;
        public final String[] ambiguous;   // the names it could have been, when it could be more than one

        Answer(Hit app, String[] ambiguous) { this.app = app; this.ambiguous = ambiguous == null ? new String[0] : ambiguous; }

        public boolean found() { return app != null; }
        public boolean asking() { return ambiguous.length > 0; }
    }

    private final Map<String, Hit> byBare = new HashMap<>();
    private final java.util.Set<String> bareBlocked = new java.util.HashSet<>();
    private final Map<String, Hit> byVariant = new HashMap<String, Hit>();
    private final Map<String, String[]> ambiguous = new HashMap<String, String[]>();

    private AppNames() { }

    /** A table with nothing in it, so a failed load is a quiet empty answer rather than a null everywhere. */
    public static AppNames empty() { return new AppNames(); }

    public static AppNames load(String variantsPath, String ambiguousPath) throws IOException {
        java.io.InputStream v = new FileInputStream(variantsPath);
        java.io.InputStream m = null;
        try { m = new FileInputStream(ambiguousPath); } catch (IOException ignored) { }
        try {
            return load(v, m);
        } finally {
            try { v.close(); } catch (IOException ignored) { }
            if (m != null) try { m.close(); } catch (IOException ignored) { }
        }
    }

    /** The same table from the APK's own assets, which is how the app reads it. */
    public static AppNames load(java.io.InputStream variants, java.io.InputStream ambiguous) throws IOException {
        AppNames a = new AppNames();
        BufferedReader r = new BufferedReader(new InputStreamReader(variants, StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() == 0 || line.charAt(0) == '#') continue;
                String[] f = line.split("\t", -1);
                if (f.length < 7) continue;
                Hit h = new Hit(f[0], f[1], f[2], "1".equals(f[4]), f[5]);
                a.byVariant.put(fold(f[5]), h);
                a.byVariant.put(fold(f[1]), h);
                a.byVariant.put(fold(f[2]), h);
                a.putBare(fold(f[5]), h);
                a.putBare(fold(f[1]), h);
                a.putBare(fold(f[2]), h);
            }
        } finally { r.close(); }
        try {
            if (ambiguous == null) throw new IOException("no ambiguity table");
            BufferedReader b = new BufferedReader(new InputStreamReader(ambiguous, StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = b.readLine()) != null) {
                    if (line.length() == 0 || line.charAt(0) == '#') continue;
                    String[] f = line.split("\t", -1);
                    if (f.length < 2) continue;
                    a.ambiguous.put(fold(f[0]), f[1].split(","));
                }
            } finally { b.close(); }
        } catch (IOException ignored) {
            // no ambiguity file is not a failure: it means the generator found none
        }
        return a;
    }

    public int size() { return byVariant.size(); }

    /**
     * The same name with the long vowels ا و ي taken out, so «بينتريست» finds «بنترست»: he says the vowels, the
     * table writes the name the way the shop writes it. Built at load and only kept when one app owns the shape, so
     * it narrows a search rather than guessing between apps (measured 17 December).
     */
    private void putBare(String folded, Hit h) {
        String b = bare(folded);
        if (b.length() < 2) return;
        if (bareBlocked.contains(b)) return;
        Hit old = byBare.get(b);
        if (old == null) { byBare.put(b, h); return; }
        String a1 = old.pkg.length() > 0 ? old.pkg : old.arabic;
        String a2 = h.pkg.length() > 0 ? h.pkg : h.arabic;
        if (!a1.equals(a2)) { byBare.remove(b); bareBlocked.add(b); }   // two apps share the shape, so it answers nothing
    }

    /** The letters that carry the vowels in a written name, taken out. */
    static String bare(String folded) {
        StringBuilder b = new StringBuilder(folded.length());
        for (int i = 0; i < folded.length(); i++) {
            char c = folded.charAt(i);
            if (c == '\u0627' || c == '\u0648' || c == '\u064A') continue;
            b.append(c);
        }
        return b.toString();
    }

    /** The app he meant, or an answer that asks, or nothing found at all. */
    public Answer find(String said) {
        if (said == null) return new Answer(null, null);
        String key = fold(said.trim());
        String[] could = ambiguous.get(key);
        if (could != null) return new Answer(null, could);
        Hit h = byVariant.get(key);
        if (h != null) return new Answer(h, null);
        Hit sameShape = bareBlocked.contains(bare(key)) ? null : byBare.get(bare(key));
        if (sameShape != null) return new Answer(sameShape, null);
        // a name the recogniser cut short: واتس is واتساب with the end missing. Only when exactly one app's name
        // starts with what he said, so this narrows a search rather than guessing between apps.
        Hit cut = prefix(key);
        if (cut != null) return new Answer(cut, null);
        // «جوجل كروم» and «فيسبوك ماسنجر»: the maker's name in front of the app's own name. Stripping it is a
        // rule about how these names are said, not a list of the names themselves (measured 17 December)
        String[] maker = {"جوجل", "google", "فيسبوك", "فيس بوك", "مايكروسوفت", "ابل", "apple"};
        for (int i = 0; i < maker.length; i++) {
            String m = fold(maker[i]);
            if (!key.startsWith(m) || key.length() <= m.length() + 2) continue;
            Hit rest = byVariant.get(key.substring(m.length()));
            if (rest != null) return new Answer(rest, null);
        }
        // «افتح الواتساب» said as one word: try the proclitics off the front before giving up
        String[] prefix = {"وال", "بال", "ال", "و", "ب", "ل"};
        for (int i = 0; i < prefix.length; i++) {
            if (key.startsWith(prefix[i]) && key.length() > prefix[i].length() + 2) {
                Hit stripped = byVariant.get(key.substring(prefix[i].length()));
                if (stripped != null) return new Answer(stripped, null);
            }
        }
        return new Answer(null, null);
    }

    /**
     * The one app whose name starts with what he said, or null when none does or more than one does. A prefix is
     * only accepted when it is unique and at least three letters, because a two-letter prefix matches everything.
     */
    private Hit prefix(String key) {
        if (key.length() < 3) return null;
        Hit found = null;
        String foundApp = null;
        for (Map.Entry<String, Hit> e : byVariant.entrySet()) {
            if (!e.getKey().startsWith(key) || e.getKey().equals(key)) continue;
            if (e.getKey().length() - key.length() > 3) continue;
            Hit h = e.getValue();
            String id = h.pkg.length() > 0 ? h.pkg : h.arabic;
            if (foundApp == null) { foundApp = id; found = h; continue; }
            if (!foundApp.equals(id)) return null;      // two apps, so it is a question, not a guess
        }
        return found;
    }

    /** The same folding the rest of the engine uses, so a name matches however it was written. */
    static String fold(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u0640' || c == ' ') continue;
            if (c == '\u0629') c = '\u0647';
            else if (c == '\u0623' || c == '\u0625' || c == '\u0622' || c == '\u0671') c = '\u0627';
            else if (c == '\u0649') c = '\u064A';
            else if (c == '\u0624') c = '\u0648';
            else if (c == '\u0626') c = '\u064A';
            b.append(c);
        }
        return b.toString().toLowerCase();
    }
}
