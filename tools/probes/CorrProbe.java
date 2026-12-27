package ai.ingobia.voice;
import java.nio.file.Files;
import java.nio.file.Paths;
public class CorrProbe {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        java.util.List<String> lines = Files.readAllLines(Paths.get(a[0]), java.nio.charset.StandardCharsets.UTF_8);
        for (String s : lines) {
            if (s.trim().length() == 0) continue;
            String fixed = ShippedPath.cor == null ? "" : ShippedPath.cor.correct(s.trim());
            boolean better = ShippedPath.cor != null && fixed != null && Better.better(ShippedPath.cor, s.trim(), fixed);
            String[] out = new String[2];
            String act = ShippedPath.act(s.trim(), true, true, out);
            System.out.println(s.trim() + "\tact=" + act + "\tfixed=«" + (fixed == null ? "" : fixed) + "»\tbetter=" + better + "\tsaid=«" + (out[0]==null?"":out[0].trim()) + "»");
        }
    }
}
