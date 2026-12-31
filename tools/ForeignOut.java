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
            // THE HOUR THE SET EXPECTS AND THE LINE HE WOULD HEAR (main, 31 December): the counter used to record the
            // kind of answer only, so a question with the wrong hour and a question with the right one were both
            // «asked» and the number never moved. The fourth column of the set is the hour it expects (empty when the
            // sentence names none), and the last field is the line itself, so the hour in it can be read.
            String want = f.length > 3 ? f[3].trim() : "";
            // THE REFUSE EXPECTATION (main, 31 December): the thing this row is about has no switch on the phone, so
            // the right answer is a refusal that names it. The fifth column carries the name that must be in the line.
            String refuse = f.length > 4 ? f[4].trim() : "";
            String said = out[0] == null ? "" : out[0].replace("\t", " ").replace("\n", " ");
            System.out.println(f[0].trim() + "\t" + f[1].trim() + "\t" + got + "\t" + f[2].trim()
                    + "\t" + (ShippedPath.lastConfirm ? "CONFIRM" : "DIRECT") + "\t" + want + "\t" + said
                    + "\t" + refuse);
        }
    }
}
