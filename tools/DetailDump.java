import ai.ingobia.voice.ShippedPath;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/** Print one line per sentence: the label the mirror gives, and what the answer actually is. */
public final class DetailDump {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(1797685200000L);
        List<String> rows = Files.readAllLines(Paths.get(a[0]));
        for (String line : rows) {
            String[] f = line.split("\t");
            if (f.length < 2) continue;
            String got = ShippedPath.act(f[1], true, true, new String[1]);
            System.out.println(f[0] + "\t" + got + "\t" + ShippedPath.detail(f[1]) + "\t" + f[1]);
        }
    }
}
