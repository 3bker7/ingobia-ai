package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/** What the parser reads for a message: recipient, text, channel. */
public class SendProbe {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        List<String> lines = Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8);
        for (String line : lines) {
            if (line.trim().length() == 0) continue;
            String s = line.trim();
            Command c = CommandParser.parse(s);
            String[] out = new String[2];
            String act = ShippedPath.act(s, true, true, out);
            System.out.println(s + "\n   act=" + act + " type=" + (c == null ? "-" : c.type)
                    + " to=«" + (c == null || c.target == null ? "" : c.target) + "»"
                    + " text=«" + (c == null || c.text == null ? "" : c.text) + "»"
                    + " said=«" + (out[0] == null ? "" : out[0].trim()) + "»");
        }
    }
}
