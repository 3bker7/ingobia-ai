package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/** Every sentence in the measured sets that asks for the silent mode, and what the app answers now. */
public class MuteProbe {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        int rows = 0;
        for (int f = 0; f < QuestionSweep.SETS.length; f++) {
            List<String> lines;
            try { lines = Files.readAllLines(Paths.get(QuestionSweep.SETS[f][0]), StandardCharsets.UTF_8); }
            catch (Exception e) { continue; }
            int col = Integer.parseInt(QuestionSweep.SETS[f][1]);
            for (String line : lines) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] c = line.split("\t");
                if (c.length <= col) continue;
                String said = c[col].trim();
                String n = Normalize.of(said);
                if (!(n.contains("صامت") || n.contains("اسكت") || n.contains("الصوت") )) continue;
                String[] out = new String[1];
                ShippedPath.act(said, true, true, out);
                String cap = Utilities.capability(said);
                String pre = Utilities.capabilityPrefix(said);
                rows++;
                System.out.println(rows + "\t" + said + "\tcap=" + cap + " pre=" + pre + "\t" + (out[0] == null ? "" : out[0].trim()));
            }
        }
        System.out.println("TOTAL " + rows);
    }
}
