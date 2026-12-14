package ai.ingobia.voice;

/**
 * The preparation ladder: the reader tries a small set of prepared versions of the same picture and keeps the one
 * that returned the most text.
 *
 * <p>This exists because of a measurement, not a theory. One real Arabic thumbnail, five phrases: the raw picture
 * lost the headline entirely and half of a second line; doubling it and lifting the contrast read all five;
 * tripling it lost two; tripling it with the colours inverted and then binarised read all five again, because the
 * text on that picture is light on a dark ground and binarising without inverting throws it away. So there is no
 * single setting that wins, and a fixed one is wrong about half the time.
 *
 * <p>What the ladder must not do is cost more than it is worth. Each rung is timed, and a rung that would take
 * longer than the budget is skipped rather than quietly making the app feel slow. On a picture where the cheap rung
 * already read everything, the expensive one is not run at all.
 *
 * <p>The decision here is only which pass to believe; the preparing itself is the device's bitmap work.
 */
public final class Prep {

    private Prep() { }

    /** The rungs, cheapest first. The names are the log's words, not his. */
    public static final String[] LADDER = {"x2+contrast", "x3+invert+binar"};

    /** What one rung returned: how much text it read, and what it cost. */
    public static final class Pass {
        public final String rung;
        public final int chars;
        public final long ms;
        public Pass(String rung, int chars, long ms) {
            this.rung = rung == null ? "" : rung;
            this.chars = chars;
            this.ms = ms;
        }
    }

    /**
     * The pass to believe, as an index into {@code passes}, or -1 when nothing was tried.
     *
     * <p>Most text wins. On a tie the cheaper pass wins, and among equals the earlier one - the ladder is ordered,
     * and a later rung must earn its place. A pass over the budget is skipped when any pass inside it read
     * something; if every pass is over budget the cheapest is still better than nothing.
     */
    public static int best(Pass[] passes, long budgetMs) {
        if (passes == null || passes.length == 0) return -1;
        int pick = -1;
        int pickChars = -1;
        long pickMs = Long.MAX_VALUE;
        for (int i = 0; i < passes.length; i++) {
            Pass p = passes[i];
            if (p == null || p.chars <= 0) continue;
            if (budgetMs > 0 && p.ms > budgetMs) continue;
            if (p.chars > pickChars || (p.chars == pickChars && p.ms < pickMs)) {
                pick = i; pickChars = p.chars; pickMs = p.ms;
            }
        }
        if (pick >= 0) return pick;
        // nothing inside the budget read anything: the cheapest that read something at all, else nothing
        for (int i = 0; i < passes.length; i++) {
            Pass p = passes[i];
            if (p == null || p.chars <= 0) continue;
            if (pick < 0 || p.ms < pickMs) { pick = i; pickMs = p.ms; }
        }
        return pick;
    }

    /** Whether the next rung is worth running: only while nothing has been read yet. */
    public static boolean another(Pass[] soFar) {
        if (soFar == null || soFar.length == 0) return true;
        for (int i = 0; i < soFar.length; i++) {
            if (soFar[i] != null && soFar[i].chars > 0) return false;
        }
        return true;
    }
}
