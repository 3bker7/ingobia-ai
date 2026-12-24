import ai.ingobia.voice.ShippedPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Every row of the foreign set with what the app read it as, one line each, so the scoring can be read by hand. */
public class ForeignOut {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(1797685200000L);
        String[] out = new String[1];
        for (String line : Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            ShippedPath.lastConfirm = false;
            String got = ShippedPath.act(f[2].trim(), true, true, out);
            // the fifth column says whether the app asked him first: a line that reaches a confirmation is not a line
            // that ran (main, 24 December)
            System.out.println(f[0].trim() + "\t" + f[1].trim() + "\t" + got + "\t" + f[2].trim()
                    + "\t" + (ShippedPath.lastConfirm ? "CONFIRM" : "DIRECT"));
        }
    }
}
