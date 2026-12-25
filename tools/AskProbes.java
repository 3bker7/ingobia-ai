import ai.ingobia.voice.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** One sentence per question the app can ask: does the sentence reach that question, and does the question re-ask? */
public class AskProbes {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        String path = a.length > 0 ? a[0] : "/tmp/ask_probes.tsv";
        int pass = 0, fail = 0;
        for (String line : Files.readAllLines(java.nio.file.Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] c = line.split("\t");
            if (c.length < 2) continue;
            String said = c[0].trim(), want = c[1].trim();
            String name = c.length > 2 ? c[2].trim() : "";
            String[] out = new String[1];
            String got = ShippedPath.act(said, true, true, out);
            String q = out[0] == null ? "" : out[0];
            boolean ok = want.length() == 0 ? true : (q.indexOf(want) >= 0);
            if (ok) pass++; else fail++;
            System.out.println((ok ? "PASS " : "FAIL ") + said + "  -> " + got + " " + ShippedPath.lastAskSite + " [" + q + "]"
                    + (ok ? "" : "   WANT [" + want + "]  " + name));
        }
        System.out.println("reached=" + pass + " missed=" + fail);
    }
}
