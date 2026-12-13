package ai.ingobia.voice;

/**
 * What the screen reader found, as a value he can be shown before anything becomes a record.
 *
 * The result always carries the text that was actually read, because the screen he sees next must show it: he
 * accepts the amount or corrects it, and that press is the only thing that turns it into a record. A screen with
 * nothing readable is a sentence, not an empty plan pretending to be a reading.
 */
public final class ReadScreen {

    public static final String NOTHING = "مفيش كلام مقروء على الشاشة";
    public static final String NO_AMOUNT = "قريت اللي على الشاشة بس مفيش مبلغ واضح";

    public static final class Result {
        /** What was read, word for word. Empty when nothing was readable. */
        public final String text;
        /** The plan the text makes, or null when there is no amount to plan. */
        public final Records.Plan plan;
        /** What to say when there is no plan. Empty when there is one. */
        public final String reason;

        Result(String text, Records.Plan plan, String reason) {
            this.text = text == null ? "" : text;
            this.plan = plan;
            this.reason = reason == null ? "" : reason;
        }

        /** A reading only counts when there is a plan AND an amount in it: a line with no amount is not one. */
        public boolean ok() { return plan != null && !plan.empty() && reason.length() == 0; }
    }

    private ReadScreen() { }

    /** Reads one screen: text first, and only then does it mean anything. */
    public static Result read(Screen screen, long now) {
        String text = ScreenText.of(screen);
        if (!ScreenText.enough(text)) return new Result(text, null, NOTHING);
        Records.Plan plan = BillText.plan(text, now);
        /* خطة فيها سطر من غير مبلغ مش قراءة: المبلغ هو اللي بنقراه، ولو مش موجود بنقوله بدل ما نخترعه */
        boolean anyAmount = false;
        if (plan != null) {
            for (Records.Line l : plan.lines) if (l.piastres > 0) { anyAmount = true; break; }
        }
        if (plan == null || plan.empty() || !anyAmount) return new Result(text, plan, NO_AMOUNT);
        return new Result(text, plan, "");
    }

    /** The first lines of what was read, for the confirmation screen: proof, not a summary. */
    public static String preview(String text, int lines, int chars) {
        if (text == null || text.length() == 0) return "";
        String[] all = text.split("\n");
        StringBuilder out = new StringBuilder();
        int n = 0;
        for (String l : all) {
            if (n >= lines) break;
            String w = l.trim();
            if (w.length() == 0) continue;
            if (out.length() > 0) out.append(" · ");
            out.append(w.length() > chars ? w.substring(0, chars) + "…" : w);
            n++;
        }
        return out.toString();
    }
}
