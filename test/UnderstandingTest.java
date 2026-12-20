import ai.ingobia.voice.Normalize;
import ai.ingobia.voice.ShippedPath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.ZonedDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/** The 46 fixed sentences use the same desktop path as the release checks, not a second classifier. */
public class UnderstandingTest {
    private static final String FILE = "data/corpus/understanding.tsv";
    private static final String CLOCK = "2026-12-19T15:00:00+02:00[Africa/Cairo]";
    private static final String[] REFERENCE_FILES = {
        "data/corpus/train.tsv", "data/taught.tsv", "data/his-correct.tsv", "data/his-touched.tsv",
        "data/corpus/heldout.tsv", "data/corpus/heldout2.tsv"
    };

    static String norm(String s) {
        return Normalize.of(s).replace('ى', 'ي').replaceAll("\\s+", " ").trim();
    }

    static Set<String> referenceText() throws Exception {
        Set<String> known = new LinkedHashSet<String>();
        for (String file : REFERENCE_FILES) {
            if (!Files.exists(Paths.get(file))) continue;
            for (String line : Files.readAllLines(Paths.get(file), StandardCharsets.UTF_8)) {
                if (line.startsWith("#") || line.trim().isEmpty()) continue;
                for (String cell : line.split("\t", -1)) known.add(norm(cell));
            }
        }
        return known;
    }

    static final class Counts {
        int n, recognized, missingIntent, mismatchedIntent, ask, blocked, phone, response, silent, wrongAct;

        void add(String want, String intent, String outcome) {
            n++;
            if (want.equals(intent)) recognized++;
            else if ("–".equals(intent)) missingIntent++;
            else mismatchedIntent++;
            switch (outcome) {
                case "ASK": ask++; break;
                case "CANNOT": blocked++; break;
                case "PHONE": phone++; break;
                case "NOTHING": silent++; break;
                default: response++; if (!want.equals(intent)) wrongAct++;
            }
        }

        String summary(String label) {
            return String.format("%s (n=%d): recognized=%d, unresolved intent=%d, mismatched intent=%d | response=%d, "
                    + "asked=%d, blocked=%d, phone decides=%d, silent=%d; wrong response route=%d",
                    label, n, recognized, missingIntent, mismatchedIntent, response, ask, blocked, phone, silent, wrongAct);
        }
    }

    static String observedIntent(String route, String recorded, String detail) {
        if (recorded != null && !recorded.isEmpty()) return recorded;
        if ("TORCH".equals(route)) {
            if ("torch=on".equals(detail)) return "TORCH_ON";
            if ("torch=off".equals(detail)) return "TORCH_OFF";
            return "–";
        }
        if ("ASK".equals(route) || "CANNOT".equals(route) || "PHONE".equals(route) || "NOTHING".equals(route))
            return "–"; // do not count a plausible intent merely because we know the expected label
        return route;
    }

    public static void main(String[] args) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(ZonedDateTime.parse(CLOCK).toInstant().toEpochMilli());
        Set<String> known = referenceText();
        Counts all = new Counts(), listed = new Counts(), notListed = new Counts(), composed = new Counts();
        int ambiguousDidNotAsk = 0, conditionalRows = 0, pleaRows = 0;
        boolean guardChecks = true;
        System.out.println("UNDERSTANDING SET | shared shipped path simulation | " + CLOCK);
        System.out.println("Kind | sentence | expected intent | observed intent | response route (not device execution)");
        for (String line : Files.readAllLines(Paths.get(FILE), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().isEmpty()) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 3) throw new IllegalArgumentException("Malformed understanding row");
            String kind = f[0].trim(), want = f[1].trim(), said = f[2].trim();
            String[] trace = new String[2];
            String outcome = ShippedPath.act(said, true, true, trace);
            String intent = observedIntent(outcome, trace[1], "TORCH".equals(outcome) ? ShippedPath.detail(said) : "");
            if ("ambiguous".equals(kind) && "ASK".equals(outcome)) intent = "ASK";
            System.out.printf("%s | %s | %s | %s | %s%n", kind, said, want, intent, outcome);
            all.add(want, intent, outcome);
            (known.contains(norm(said)) ? listed : notListed).add(want, intent, outcome);
            if ("compose".equals(kind)) composed.add(want, intent, outcome);
            if ("ambiguous".equals(kind) && !"ASK".equals(outcome)) ambiguousDidNotAsk++;
            if ("شغل الكشاف لما أخرج".equals(said)) {
                conditionalRows++;
                guardChecks &= "TORCH_ON".equals(intent) && "CANNOT".equals(outcome);
            }
            if ("ما تنساني أروح للدكتور".equals(said)) {
                pleaRows++;
                guardChecks &= "REMIND".equals(intent) && "ASK".equals(outcome);
            }
        }
        System.out.println(all.summary("All"));
        System.out.println(listed.summary("Found in reference files"));
        System.out.println(notListed.summary("Not found in reference files (not a fresh blind set)"));
        System.out.println(composed.summary("Composed"));
        System.out.println("Ambiguous rows not asked: " + ambiguousDidNotAsk);
        boolean pass = all.n == 46 && conditionalRows == 1 && pleaRows == 1 && guardChecks
                && ambiguousDidNotAsk == 0 && all.silent == 0;
        System.out.println(pass ? "UnderstandingTest: PASS" : "UnderstandingTest: FAIL");
        if (!pass) System.exit(1);
    }
}
