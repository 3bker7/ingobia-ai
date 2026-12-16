package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Calendar;
import java.util.List;

/**
 * The alarm family at the answer, not at the route.
 *
 * <p>An alarm that is set is not the same as an alarm that is right: «نبهني ٤ ونص» can be four in the morning or four
 * in the afternoon, and the app asking «الصبح ولا بالليل؟» is the right answer while the route still reads ALARM. The
 * rows are scored on the moment the reply carries, or on the question when the sentence cannot be answered.
 */
public class AlarmMeasure {

    public static void main(String[] a) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(a.length > 0 ? a[0] : "/downloads/manifest-2b0d3653.tsv"),
                StandardCharsets.UTF_8);
        // the same fixed moment the time corpus uses: Wednesday 16 December 2026, 1:00 pm in Cairo
        Calendar now = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        now.clear();
        now.set(2026, Calendar.DECEMBER, 16, 13, 0, 0);
        long at = now.getTimeInMillis();
        int right = 0, asked = 0, wrong = 0, skipped = 0;
        StringBuilder bad = new StringBuilder();
        for (int i = 1; i < lines.size(); i++) {
            String[] f = lines.get(i).split("\t");
            if (f.length < 6 || !"المنبه".equals(f[1])) continue;
            String id = f[0], type = f[2], ref = Numbers.digits(f[4]), expected = f[5];
            Assist.Reply r = Assist.decide("ALARM", ref, at);
            String said = r == null ? "" : (r.at > 0 ? clock(r.at) : r.say);
            boolean mustAsk = "ملخبط".equals(type) || expected.indexOf("يسأل") >= 0;
            boolean ok;
            if (mustAsk) {
                ok = r != null && r.at == 0;                       // a question is the right answer here
            } else if (expected.indexOf(":") > 0) {
                String[] w = expected.trim().split(" ");
                String want = w[w.length - 1].trim();
                ok = r != null && r.at > 0 && clock(r.at).endsWith(want);
            } else {
                // the manifest wrote a sentence instead of a clock («منبه قبل الفجر بساعة»): it is not scored here
                skipped++;
                continue;
            }
            if (ok) right++;
            else if (r != null && r.at == 0) asked++;
            else {
                wrong++;
                if (bad.length() < 900) bad.append("  ").append(id).append(" «").append(f[4]).append("» said=")
                        .append(said).append(" wanted=").append(expected).append("\n");
            }
        }
        System.out.println("ALARM FAMILY: " + right + " right, " + asked + " asked, " + wrong + " wrong ("
                + skipped + " not scored: the manifest wrote a sentence, not a clock)");
        if (bad.length() > 0) System.out.println(bad);
    }

    static String clock(long at) {
        Calendar c = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        c.setTimeInMillis(at);
        return String.format("%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }
}
