package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** For every phrase that still reaches the program question: how many of its words the lexicon knows. */
public class NameWordProbe {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        Set<String> lex = new HashSet<String>();
        List<String> rows = Files.readAllLines(Paths.get("assets/lexicon-words.tsv"), StandardCharsets.UTF_8);
        for (String r : rows) {
            String[] c = r.split("\t");
            if (c.length > 0) lex.add(NameSlot.norm(Normalize.of(c[0])).trim());
        }
        Set<String> bigrams = new HashSet<String>();
        for (String r : Files.readAllLines(Paths.get("assets/bigrams.tsv"), StandardCharsets.UTF_8)) {
            String[] c = r.split("\t");
            if (c.length > 1) bigrams.add(NameSlot.norm(Normalize.of(c[0])).trim() + " "
                    + NameSlot.norm(Normalize.of(c[1])).trim());
        }
        Map<String, Integer> seen = new LinkedHashMap<String, Integer>();
        for (int f = 0; f < QuestionSweep.SETS.length; f++) {
            List<String> lines;
            try { lines = Files.readAllLines(Paths.get(QuestionSweep.SETS[f][0]), StandardCharsets.UTF_8); }
            catch (Exception e) { continue; }
            int col = Integer.parseInt(QuestionSweep.SETS[f][1]);
            for (String line : lines) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] c = line.split("\t");
                if (c.length <= col) continue;
                String[] out = new String[1];
                ShippedPath.act(c[col].trim(), true, true, out);
                String said = out[0] == null ? "" : out[0].trim();
                if (!said.startsWith("تقصد برنامج اسمه «")) continue;
                String w = said.substring(said.indexOf('«') + 1, said.lastIndexOf('»'));
                Integer had = seen.get(w);
                seen.put(w, had == null ? 1 : had + 1);
            }
        }
        int known = 0, unknown = 0;
        for (Map.Entry<String, Integer> e : seen.entrySet()) {
            String[] w = NameSlot.norm(Normalize.of(e.getKey())).trim().split("\\s+");
            int in = 0;
            for (int i = 0; i < w.length; i++) if (lex.contains(w[i])) in++;
            boolean allKnown = in == w.length;
            if (allKnown) known++; else unknown++;
            int pairs = 0;
            for (int i = 1; i < w.length; i++) if (bigrams.contains(w[i - 1] + " " + w[i])) pairs++;
            System.out.println(e.getValue() + "\t" + e.getKey() + "\twords=" + w.length + " inLexicon=" + in
                    + " bigrams=" + pairs + (allKnown ? "\tALL-KNOWN" : "\tHAS-UNKNOWN"));
        }
        System.out.println("phrases=" + seen.size() + " all-known=" + known + " has-unknown=" + unknown);
    }
}
