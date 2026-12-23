import ai.ingobia.voice.ShippedPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Which held-out rows the app answers with a question, grouped by kind, with the question it asks. */
public class AskedList {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ai.ingobia.voice.KnownApps.load("assets/apps.tsv");
        String path = a.length > 0 ? a[0] : "data/corpus/heldout.tsv";
        Map<String, Integer> byKind = new LinkedHashMap<String, Integer>();
        List<String> rows = new ArrayList<String>();
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String kind = f[0].trim(), want = f[1].trim(), said = f[2].trim();
            String[] out = new String[1];
            String got = ShippedPath.act(said, true, true, out);
            if (!"ASK".equals(got)) continue;
            Integer n = byKind.get(want);
            byKind.put(want, n == null ? 1 : n + 1);
            rows.add(String.format("%-14s %-22s %s", kind, want, said));
        }
        System.out.println("asked rows by wanted intent:");
        for (Map.Entry<String, Integer> e : byKind.entrySet()) System.out.println("  " + e.getKey() + ": " + e.getValue());
        System.out.println("total asked: " + rows.size());
        for (String r : rows) System.out.println("  " + r);
    }
}
