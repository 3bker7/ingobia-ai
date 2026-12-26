package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The instances behind the two question families the sweep found, word by word. */
public class AskGrade {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        Map<String, Integer> names = new LinkedHashMap<String, Integer>();
        Map<String, Integer> fizz = new LinkedHashMap<String, Integer>();
        Map<String, Integer> fizzOk = new LinkedHashMap<String, Integer>();
        int nameRows = 0, fizzRows = 0;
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
                if (said.startsWith("تقصد برنامج اسمه «")) {
                    String w = said.substring(said.indexOf('«') + 1, said.lastIndexOf('»'));
                    bump(names, w); nameRows++;
                } else if (said.startsWith("أقدر أفكرك تفتح ")) {
                    fizzRows++;
                    String rest = said.substring("أقدر أفكرك تفتح ".length());
                    int cut = rest.indexOf("، مش أفتحه");
                    String w = cut > 0 ? rest.substring(0, cut).trim() : rest;
                    bump(fizz, w);
                    // the name it understood, if the table knows it
                    String good = KnownApps.namedFrom(w.split("\\s+"), 0);
                    if (good.length() > 0 && w.startsWith(good)) bump(fizzOk, w + " => " + good);
                }
            }
        }
        System.out.println("NAME QUESTIONS: " + nameRows + " instances, " + names.size() + " distinct words");
        for (Map.Entry<String, Integer> e : names.entrySet()) System.out.println("  " + e.getValue() + "\t" + e.getKey());
        System.out.println("OFFER LINES: " + fizzRows + " instances, " + fizz.size() + " distinct names");
        int ok = 0; for (Integer v : fizzOk.values()) ok += v;
        System.out.println("  of them the table names: " + ok);
        for (Map.Entry<String, Integer> e : fizz.entrySet()) System.out.println("  " + e.getValue() + "\t" + e.getKey());
    }
    static void bump(Map<String, Integer> m, String k) {
        Integer had = m.get(k);
        m.put(k, had == null ? 1 : had + 1);
    }
}
