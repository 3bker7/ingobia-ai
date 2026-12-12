package ai.ingobia.voice;

/**
 * The trained model as the rest of the app sees it: an intent and a confidence in 0..1.
 *
 * The classifier itself is the model agent's IngobiaModel, used as it shipped and not rewritten. Its own
 * score is the linear score that won, which is not a probability and cannot be compared to a threshold; the
 * probability here is the softmax of the fourteen scores, the same quantity the trainer maximised, so the
 * threshold in Understanding means one thing.
 */
public final class TrainedPath implements Understanding.Trained {

    private final IngobiaModel model;

    public TrainedPath(IngobiaModel model) { this.model = model; }

    public boolean ready() { return model != null; }

    public Understanding.Guess guess(String text) {
        if (model == null) return null;
        float[] s;
        try {
            s = model.scores(text);
        } catch (Throwable t) {
            return null;
        }
        if (s == null || s.length == 0) return null;
        int best = 0;
        for (int k = 1; k < s.length; k++) if (s[k] > s[best]) best = k;
        double sum = 0;
        for (int k = 0; k < s.length; k++) sum += Math.exp(s[k] - s[best]);
        double p = sum <= 0 ? 0 : 1.0 / sum;
        return new Understanding.Guess(IngobiaModel.LABELS[best], p);
    }
}
