package ai.ingobia.voice;

/**
 * The smallest useful confidence chain: three numbers for one utterance, and the weakest link decides.
 *
 *   UNDERSTAND  how sure the reading of his words was (the model's own score, or the rules' own certainty)
 *   TARGET      how sure the thing he meant was found: this contact, this app, this screen entry
 *   LANDING     whether the phone showed the typed result the action promised, verified or not
 *
 * The chain never averages. A high understanding with a low target is a refusal, not a 0.66: an average is a
 * number that looks confident while one stage is not, which is exactly how a wrong send happens.
 *
 * Each stage is gated on its own threshold, and the refusal names the weakest link so the log says which one
 * failed instead of saying "not sure".
 *
 * This is deliberately three stages and not nine: the other six need data we do not have yet, and the
 * principles document says which.
 */
public final class Chain {

    public static final String UNDERSTAND = "UNDERSTAND";
    public static final String TARGET = "TARGET";
    public static final String LANDING = "LANDING";

    /** The same floor the understanding path uses, kept in one place. */
    public static final double UNDERSTAND_MIN = Understanding.THRESHOLD;

    /**
     * A starting value, not a measured one: how sure the target has to be. It is set from the same asymmetry
     * as the understanding floor (a refusal costs a repeat, a wrong recipient costs trust) and is to be set
     * from his log lines once they exist.
     */
    public static final double TARGET_MIN = 0.60;

    public static final String NOT_SURE = "مش متأكد إني فهمت صح — قولها تاني";
    public static final String NOT_FOUND = "مش متأكد من اللي تقصده — قولها بشكل تاني";
    public static final String NOT_VERIFIED = "عملت اللي طلبته بس مش متأكد إنه تم — شوف الشاشة";

    private Chain() { }

    /** What one utterance scored, and what the chain made of it. */
    public static final class Decision {
        public final double understand;
        public final double target;
        /** true when the typed postcondition was met, false when it was not, and the third state is unknown. */
        public final Boolean landed;
        public final String weakest;
        public final boolean ok;
        Decision(double u, double t, Boolean l, String w, boolean ok) {
            this.understand = u; this.target = t; this.landed = l; this.weakest = w; this.ok = ok;
        }
        /** The sentence he hears, or "" when everything held. */
        public String said() {
            if (ok) return "";
            if (UNDERSTAND.equals(weakest)) return NOT_SURE;
            if (TARGET.equals(weakest)) return NOT_FOUND;
            if (LANDING.equals(weakest)) return NOT_VERIFIED;
            return "";
        }
        /** One line for the trail: the three numbers, the weakest link, and the decision. */
        public String line() {
            return "السلسلة: فهم " + pct(understand) + " · هدف " + pct(target) + " · نتيجة "
                    + (landed == null ? "مش متأكد" : (landed.booleanValue() ? "تم" : "متمّتش"))
                    + " — الأضعف " + weakest + (ok ? " — تمام" : " — وقفت");
        }
    }

    /**
     * The decision. The weakest link decides, and the order is the order of the harm: an unreadable sentence
     * is checked first because nothing downstream means anything, then the target, then the landing.
     */
    public static Decision decide(double understand, double target, Boolean landed) {
        if (understand < UNDERSTAND_MIN) return new Decision(understand, target, landed, UNDERSTAND, false);
        if (target < TARGET_MIN) return new Decision(understand, target, landed, TARGET, false);
        if (landed == null || !landed.booleanValue()) return new Decision(understand, target, landed, LANDING, false);
        // everything held: the weakest link is still named, so the log always says which stage was closest
        double worst = Math.min(understand, target);
        return new Decision(understand, target, landed, worst == understand ? UNDERSTAND : TARGET, true);
    }

    static String pct(double v) { return Math.round(v * 100) + "%"; }
}
