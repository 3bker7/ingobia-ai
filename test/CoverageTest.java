import ai.ingobia.voice.IntentModel;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Two numbers, never one: how well it does on phrases shaped like the ones it learned, and how well it does
 * on phrases it has never seen. The second is the one that matters, and it is printed even when it is bad.
 * Refusals are counted separately from wrong answers, because asking is the designed behaviour.
 */
public class CoverageTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static List<String[]> load(String path) throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get(path), java.nio.charset.StandardCharsets.UTF_8)) {
            String l = line.trim();
            if (l.length() == 0 || l.startsWith("#")) continue;
            String[] f = l.split("\t");
            if (f.length >= 2) out.add(new String[]{f[0].trim(), f[1].trim()});
        }
        return out;
    }

    public static void main(String[] a) throws Exception {
        long now = 1000L;
        IntentModel m = new IntentModel().seed(now);

        List<String[]> shaped = load("assets/coverage-shaped.tsv");
        // The set whose number is reported. It was written at the build it measures and never tuned on.
        List<String[]> unseen = load("assets/unseen8.tsv");
        ok("the shaped set loaded", shaped.size() >= 8);
        ok("the unseen set loaded", unseen.size() >= 8);

        // ---- the two numbers, computed the same way and reported side by side ----
        int[] s = score(m, shaped, now);
        int[] u = score(m, unseen, now);
        System.out.println("     shaped-like-learned: " + s[0] + "/" + s[1] + " right, " + s[2] + " refused, " + s[3] + " confidently wrong");
        System.out.println("     never-seen:          " + u[0] + "/" + u[1] + " right, " + u[2] + " refused, " + u[3] + " confidently wrong");

        // ---- the only two things asserted: nothing confidently wrong, and a refusal is never a wrong action ----
        ok("no confidently wrong answer on shaped phrases", s[3] == 0);
        ok("no confidently wrong answer on unseen phrases", u[3] == 0);
        ok("every phrase is either right, refused or wrong", s[0] + s[2] + s[3] == s[1]);
        ok("every phrase is either right, refused or wrong", u[0] + u[2] + u[3] == u[1]);

        // ---- sets that found a defect and were then partly taught: they report nothing, but nothing
        // may become confidently wrong on them either ----
        String[] retired = {"assets/coverage-unseen.tsv", "assets/unseen2.tsv", "assets/unseen3.tsv",
                "assets/unseen4.tsv", "assets/unseen5.tsv", "assets/unseen6.tsv", "assets/unseen7.tsv"};
        int retiredWrong = 0;
        for (int i = 0; i < retired.length; i++) retiredWrong += score(m, load(retired[i]), now)[3];
        System.out.println("     earlier sets (taught after they found a defect): " + retiredWrong + " confidently wrong");
        ok("no confidently wrong answer on any earlier set", retiredWrong == 0);

        System.out.println("CoverageTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    /** right, total, refused, confidently wrong. */
    static int[] score(IntentModel m, List<String[]> set, long now) {
        int right = 0, refused = 0, wrong = 0;
        for (int i = 0; i < set.size(); i++) {
            IntentModel.Guess g = m.classify(set.get(i)[0], now);
            if (g.intent.length() == 0) refused++;
            else if (g.intent.equals(set.get(i)[1])) right++;
            else wrong++;
        }
        return new int[]{right, set.size(), refused, wrong};
    }
}
