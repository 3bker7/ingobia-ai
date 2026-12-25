import ai.ingobia.voice.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Every question the app asks, and whether it asks about something the sentence already gave.
 *
 * <p>The sentence's own slots come from the app's parser (CommandParser.parse: target, text) and its own readers
 * (When.clockHour, When.dayWord, KnownApps), never from a second reader written for this tool. A question whose
 * asked slot is already filled by the parse is a question that asks him to say again what he said.
 */
public class AskAudit {
    static final String[][] FILES = {
        {"data/corpus/heldout.tsv", "2"}, {"data/corpus/heldout2.tsv", "2"},
        {"data/corpus/heldout_seed2.tsv", "2"}, {"data/corpus/foreign-eg.tsv", "2"},
        {"data/corpus/foreign-blind.tsv", "2"}, {"data/corpus/understanding.tsv", "2"},
        {"data/corpus/talk.tsv", "1"}, {"data/corpus/misheard.tsv", "1"},
        {"data/corpus/detail.tsv", "1"}, {"data/corpus/expenses.tsv", "2"},
        {"data/corpus/records-pass.tsv", "2"}, {"data/corpus/compose_held.tsv", "2"},
        {"data/corpus/compose_held2.tsv", "2"}, {"data/corpus/compose_held3.tsv", "2"},
        {"data/corpus/compose_held4.tsv", "2"},
    };

    /** The slot a question asks about, read off the question's own words. */
    static String slot(String q) {
        String s = NameSlot.fold(q);
        if (s.indexOf("انهي يوم") >= 0) return "DAY";
        if (s.indexOf("مين") >= 0) return "PERSON";
        if (s.indexOf("الساعه") >= 0 || s.indexOf("امتى") >= 0 || s.indexOf("امتي") >= 0) return "TIME";
        if (s.indexOf("بكام") >= 0) return "AMOUNT";
        if (s.indexOf("فين") >= 0) return "PLACE";
        if (s.indexOf("برنامج") >= 0) return "APP";
        if (s.indexOf("ايه") >= 0 && (s.indexOf("ابعت") >= 0 || s.indexOf("اكتب") >= 0 || s.indexOf("انشر") >= 0
                || s.indexOf("احسب") >= 0 || s.indexOf("اجيب") >= 0 || s.indexOf("اعمل") >= 0
                || s.indexOf("ادور") >= 0 || s.indexOf("احط") >= 0 || s.indexOf("اقول") >= 0
                || s.indexOf("افتح") >= 0 || s.indexOf("هبعت") >= 0)) return "BODY";
        if (s.indexOf("انهي") >= 0) return "CHOICE";
        return "OTHER";
    }

    static String given(String said, Command c) {
        StringBuilder b = new StringBuilder();
        if (c != null && c.target != null && c.target.length() > 0) b.append("target=").append(c.target);
        if (c != null && c.text != null && c.text.length() > 0) b.append(" text=").append(c.text);
        int h = When.clockHour(said);
        if (h > 0) b.append(" hour=").append(h);
        String d = When.dayWord(said);
        if (d.length() > 0) b.append(" day=").append(d);
        String[] w = NameSlot.fold(said).trim().split("\\s+");
        for (int i = 0; i < w.length; i++) {
            String app = KnownApps.namedFrom(w, i);
            if (app.length() > 0) { b.append(" app=").append(app); break; }
        }
        return b.toString().trim();
    }

    static boolean filled(String slot, String said, Command c) {
        if ("PERSON".equals(slot)) return c != null && c.target != null && c.target.length() > 0
                && ShippedPath.isPerson(c.target) && !Ref.has(c.target) && !PronounTarget.isThePronoun(said, c.target);
        if ("TIME".equals(slot)) return When.clockHour(said) > 0;
        if ("DAY".equals(slot)) return When.dayWord(said).length() > 0;
        if ("APP".equals(slot)) {
            String[] w = NameSlot.fold(said).trim().split("\\s+");
            for (int i = 0; i < w.length; i++) if (KnownApps.namedFrom(w, i).length() > 0) return true;
            return false;
        }
        if ("BODY".equals(slot)) return c != null && c.text != null && c.text.trim().length() > 0;
        return false;
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        Map<String, Integer> count = new LinkedHashMap<String, Integer>();
        Map<String, Integer> reask = new LinkedHashMap<String, Integer>();
        Map<String, List<String>> ex = new LinkedHashMap<String, List<String>>();
        Map<String, List<String>> exBad = new LinkedHashMap<String, List<String>>();
        Map<String, Integer> raw = new LinkedHashMap<String, Integer>();
        Map<String, String> rawEx = new LinkedHashMap<String, String>();
        int rows = 0, asked = 0, bad = 0;
        for (int f = 0; f < FILES.length; f++) {
            List<String> lines;
            try { lines = Files.readAllLines(java.nio.file.Paths.get(FILES[f][0]), StandardCharsets.UTF_8); }
            catch (Exception e) { continue; }
            int col = Integer.parseInt(FILES[f][1]);
            String base = FILES[f][0].substring(FILES[f][0].lastIndexOf('/') + 1);
            for (String line : lines) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] cc = line.split("\t");
                if (cc.length <= col) continue;
                String said = cc[col].trim();
                if (said.length() == 0) continue;
                rows++;
                String[] out = new String[1];
                String got = ShippedPath.act(said, true, true, out);
                if (!"ASK".equals(got)) continue;
                asked++;
                String q = out[0] == null ? "(null)" : out[0];
                Integer rn = raw.get(q);
                raw.put(q, rn == null ? 1 : rn + 1);
                if (!rawEx.containsKey(q)) rawEx.put(q, said);
                // a confirmation that repeats the sentence is not a question about a missing slot
                String sl = NameSlot.fold(q).indexOf(NameSlot.fold(said)) >= 0 ? "OTHER" : slot(q);
                String key = sl + " | " + q.replaceAll("«[^»]*»", "«…»").replaceAll("[0-9\\u0660-\\u0669]+", "#").trim();
                Integer n = count.get(key);
                count.put(key, n == null ? 1 : n + 1);
                Command c = null;
                try { c = CommandParser.parse(said); } catch (Throwable t) { }
                String g = given(said, c);
                List<String> l = ex.get(key);
                if (l == null) { l = new ArrayList<String>(); ex.put(key, l); }
                if (l.size() < 2) l.add(base + ": " + said + "   [" + g + "]");
                if (filled(sl, said, c)) {
                    bad++;
                    Integer b = reask.get(key);
                    reask.put(key, b == null ? 1 : b + 1);
                    List<String> lb = exBad.get(key);
                    if (lb == null) { lb = new ArrayList<String>(); exBad.put(key, lb); }
                    if (lb.size() < 4) lb.add(base + ": " + said + "   [" + g + "]");
                }
            }
        }
        System.out.println("rows=" + rows + " asked=" + asked + " asks-again=" + bad);
        java.io.PrintWriter pw = new java.io.PrintWriter("/tmp/asked-raw.txt", "UTF-8");
        List<String> rk = new ArrayList<String>(raw.keySet());
        Collections.sort(rk, new Comparator<String>() {
            public int compare(String x, String y) { return raw.get(y) - raw.get(x); }
        });
        for (String k : rk) pw.println(raw.get(k) + "\t" + k + "\t" + rawEx.get(k));
        pw.close();
        List<String> keys = new ArrayList<String>(count.keySet());
        Collections.sort(keys, new Comparator<String>() {
            public int compare(String x, String y) { return count.get(y) - count.get(x); }
        });
        for (String k : keys) {
            Integer b = reask.get(k);
            System.out.println(count.get(k) + " (again " + (b == null ? 0 : b) + ")\t" + k);
            List<String> lb = exBad.get(k);
            if (lb != null) for (String s : lb) System.out.println("\tBAD " + s);
            else for (String s : ex.get(k)) System.out.println("\t    " + s);
        }
    }
}
