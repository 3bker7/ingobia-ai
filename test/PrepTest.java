import ai.ingobia.voice.Prep;

/**
 * The ladder chooses, and it chooses on numbers that came off a real picture.
 *
 * <p>Doubling read everything, tripling lost two lines, tripling with inversion read everything again - so the
 * setting is not fixed and the pass to believe is decided per picture. A tie goes to the cheaper pass, and a pass
 * that would make the app feel slow does not run.
 */
public class PrepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static Prep.Pass p(String rung, int chars, long ms) {
        return new Prep.Pass(rung, chars, ms);
    }

    public static void main(String[] a) {
        // the real numbers from the thumbnail: raw 82, x2 112, x3+invert 114
        Prep.Pass[] real = {p("raw", 82, 470), p("x2+contrast", 112, 584), p("x3+invert+binar", 114, 441)};
        t(Prep.best(real, 0) == 2, "the pass that read the most wins");
        t(Prep.best(real, 500) == 2, "and it is inside the budget, so it is the one");

        // the case the ladder exists for: the cheap rung read more than the expensive one
        Prep.Pass[] x2Wins = {p("x2+contrast", 140, 300), p("x3+invert+binar", 90, 600)};
        t(Prep.best(x2Wins, 0) == 0, "when the cheaper pass read more, the cheaper pass is believed");

        // a tie goes to the cheaper pass, then to the earlier rung
        Prep.Pass[] tie = {p("x2+contrast", 100, 500), p("x3+invert+binar", 100, 400)};
        t(Prep.best(tie, 0) == 1, "a tie goes to the faster pass");
        Prep.Pass[] same = {p("x2+contrast", 100, 400), p("x3+invert+binar", 100, 400)};
        t(Prep.best(same, 0) == 0, "an equal pass does not displace the earlier rung");

        // budget: a pass that would be felt is skipped while another read something
        Prep.Pass[] slow = {p("x2+contrast", 60, 900), p("x3+invert+binar", 130, 5000)};
        t(Prep.best(slow, 1200) == 0, "a pass over the budget is skipped: 60 characters now beats 130 in five seconds");
        t(Prep.best(slow, 0) == 1, "with no budget at all, the most text still wins");

        // nothing read anything: the cheapest is still better than nothing
        Prep.Pass[] nothing = {p("x2+contrast", 0, 300), p("x3+invert+binar", 0, 200)};
        t(Prep.best(nothing, 0) == -1, "nothing read, nothing to believe");
        t(Prep.best(new Prep.Pass[0], 0) == -1, "no passes, no answer");
        t(Prep.best(null, 0) == -1, "no ladder, no answer");

        // the ladder stops climbing once something was read: the expensive rung must earn its place
        t(Prep.another(null), "with nothing tried yet, climb");
        t(Prep.another(new Prep.Pass[]{p("x2+contrast", 0, 300)}), "nothing read, climb to the next rung");
        t(!Prep.another(new Prep.Pass[]{p("x2+contrast", 112, 300)}), "text read, stop climbing");

        System.out.println(bad == 0 ? "PASS PrepTest" : "FAIL PrepTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
