package ai.ingobia.voice;

/**
 * Which of the two understanding paths answered one utterance, and why the other one did not.
 *
 * The rules are the fast path and the fallback; a trained model is an optional second opinion that is off
 * by default and only answers when it is sure, quick and cool enough. Nothing here decides what to do with
 * the intent: the gate, the confirmations and the typing boundary are downstream of this and unchanged. This
 * class only answers "who read the sentence", and writes it down so his own phone sets the threshold.
 */
public final class Understanding {

    public static final int RULES = 0, MODEL = 1;

    /**
     * The floor under an answer the app ACTS on, set from the cost asymmetry rather than from the best overall
     * score: a refusal costs him saying the sentence again, a wrong send costs trust that does not come back.
     *
     * Measured per confidence bucket on the app's own 194 sentences, with the shipped weights:
     *   p 0.90-1.00  95 sentences, 0 wrong
     *   p 0.80-0.90  28 sentences, 0 wrong
     *   p 0.70-0.80  20 sentences, 0 wrong
     *   p 0.60-0.70  12 sentences, 2 wrong
     *   p 0.50-0.60  14 sentences, 1 wrong
     *   p 0.40-0.50  11 sentences, 1 wrong
     *   p 0.00-0.40  14 sentences, 3 wrong
     * On the 80 pinned dialect sentences every bucket is clean.
     *
     * At 0.70 the app acts on 143 of those 194 and none of them is wrong: a wrong answer share of 0%. At 0.60
     * it would act on 155 and be wrong twice, 1.3%. The floor is 0.70, and the share it buys is stated here so
     * a later change has to argue with the number: at most 1% of the answers the app acts on may be wrong, and
     * the shipped weights are at 0%. Everything below the floor falls to the rules, and when the rules cannot
     * read it either he is asked to say it again, which is the cheap side of the asymmetry.
     */
    public static final double THRESHOLD = 0.70;

    /**
     * Between this and the threshold the app asks him to say it again instead of guessing or stopping: a low
     * score that is not empty is a sign it heard something, and one short question is cheaper than a wrong
     * action or a dead end.
     */
    public static final double ASK_MIN = 0.25;

    /**
     * The floor under the model's own ASK answer: below this, its "say it again" is not worth a question.
     * A starting value, not a measured one: it is to be set from his log lines, which record the model's
     * score for every sentence he says. On the app's own 194 sentences exactly one is answered ASK and it
     * scores 0.642, so that set cannot set this number.
     */
    public static final double ASK_FLOOR = 0.40;

    /** The one question he hears then: short, and answered by saying the sentence again. */
    public static final String ASK = "مش متأكد إني سمعتك صح — قولها تاني";

    /**
     * The model's second new answer, CANNOT: it knows this is a request and knows this phone cannot do it.
     * It is said plainly, as a state, never as an instruction and never as a guess at something else.
     */
    public static final String CANNOT = "الحاجة دي مش بعرف أعملها لسه";

    /** How long the trained path may take before the rules answer instead. */
    public static final long BUDGET_MS = 120L;

    /** One trained model, as the app can see it: whether it loaded, and what it says about a sentence. */
    public interface Trained {
        boolean ready();
        /** The intent and its score in 0..1, or null when it has nothing to say. */
        Guess guess(String text);
    }

    public static final class Guess {
        public final String intent;
        public final double score;
        public Guess(String intent, double score) {
            this.intent = intent == null ? "" : intent;
            this.score = score;
        }
    }

    /** No trained model at all: the shape a phone without the file has, so nothing is conditional on null. */
    public static final Trained NONE = new Trained() {
        public boolean ready() { return false; }
        public Guess guess(String text) { return null; }
    };

    /** What was decided, and everything the log needs to set the threshold from real sentences later. */
    public static final class Decision {
        public final int path;
        public final String code;      // why the rules answered, or "" when the model did
        public final String intent;    // the model's answer, kept even when it was not used
        public final double score;
        public final long ms;
        Decision(int path, String code, String intent, double score, long ms) {
            this.path = path; this.code = code; this.intent = intent == null ? "" : intent;
            this.score = score; this.ms = ms;
        }
        public boolean model() { return path == MODEL; }
        /** One line for the trail: which path, how long, and the model's score either way. */
        public String line() {
            String pct = Math.round(score * 100) + "%";
            if (model()) return "المسار: الموديل " + intent + " " + pct + " في " + ms + " مللي";
            String why;
            if ("OFF".equals(code)) why = "المفتاح مقفول";
            else if ("NO_MODEL".equals(code)) why = "مفيش موديل";
            else if ("HOT".equals(code)) why = "التليفون سخن";
            else if ("SLOW".equals(code)) why = "بطيء";
            else if ("EMPTY".equals(code)) why = "مفيش إجابة";
            else why = "تحت الحد";
            return "المسار: القواعد (" + why + (score > 0 ? " — الموديل " + pct : "") + " في " + ms + " مللي)";
        }
    }

    private Understanding() { }

    /**
     * The one decision, in one place. Off, unloaded, hot, slow, empty or unsure all answer with the rules,
     * and each says which of them it was, so a fallback is never silent.
     */
    public static Decision decide(boolean on, boolean ready, Guess g, long ms, boolean hot) {
        String intent = g == null ? "" : g.intent;
        double score = g == null ? 0 : g.score;
        if (!on) return new Decision(RULES, "OFF", intent, score, ms);
        if (!ready) return new Decision(RULES, "NO_MODEL", intent, score, ms);
        if (hot) return new Decision(RULES, "HOT", intent, score, ms);
        if (ms > BUDGET_MS) return new Decision(RULES, "SLOW", intent, score, ms);
        if (intent.length() == 0) return new Decision(RULES, "EMPTY", intent, score, ms);
        if (score < THRESHOLD) return new Decision(RULES, "LOW", intent, score, ms);
        return new Decision(MODEL, "", intent, score, ms);
    }

    /** The settings key, one place, so the switch and its card cannot drift apart. */
    public static final String PREF = "trained_on";
}
