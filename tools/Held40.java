package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/**
 * The forty held-out sentences, one run, no tidying of the input. Written 16 December by the bot as a slice
 * that never shaped any fix, so the number it gives is a measurement and not a rehearsal.
 *
 * <p>Each row goes through the order the app runs: the door (VerbFix), the parser, the corrector, the route,
 * and then the assistant's answer, which is where a wrong moment or a wrong number shows up.
 */
public class Held40 {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        List<String> lines = Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8);
        SimpleDateFormat f = new SimpleDateFormat("EEE dd MMM HH:mm");
        f.setTimeZone(TimeZone.getTimeZone("Africa/Cairo"));
        long now = Long.parseLong(a[1]) * 1000L;
        String[] out = new String[1];
        for (String line : lines) {
            if (line.trim().length() == 0 || line.startsWith("#")) continue;
            String[] parts = line.split("\t", 2);
            String id = parts[0].trim(), said = parts[1].trim();
            String got = ShippedPath.act(said, true, true, out);
            String moment = "", say = "", confirm = "";
            if (!"NOTHING".equals(got) && !"ASK".equals(got) && got.length() > 0) {
                Assist.Reply r = Assist.decide(got, out[0] != null ? out[0] : said, now);
                if (r != null) {
                    say = r.say;
                    confirm = r.confirm;
                    if (r.at > 0) moment = f.format(new Date(r.at));
                }
            }
            System.out.println(id + " | " + said + " | " + got
                    + " | " + moment + " | " + (confirm.length() > 0 ? "CONFIRM: " + confirm : say));
        }
    }
}
