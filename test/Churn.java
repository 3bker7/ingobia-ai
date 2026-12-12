// not a suite test: a probe: it measures a churn number by hand, not in the suite
import ai.ingobia.voice.TextEngine;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class Churn {
    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        List<String> lines = new ArrayList<String>();
        for (String p : new String[]{"assets/unseen8.tsv", "assets/heldout.tsv"}) {
            for (String l : Files.readAllLines(Paths.get(p), StandardCharsets.UTF_8)) {
                if (l.length() == 0 || l.startsWith("#")) continue;
                String[] f = l.split("\t");
                if (f.length >= 2) lines.add(f[1].trim());
            }
        }
        int n = 0;
        for (String s : lines) {
            String out = e.correct(s);
            if (!out.equals(s)) {
                n++;
                System.out.println(n + ". " + s + "  ->  " + out);
            }
        }
        System.out.println("total rewrites: " + n + " of " + lines.size());
    }
}
