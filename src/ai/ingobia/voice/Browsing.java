package ai.ingobia.voice;

import java.util.List;

/**
 * One turn of browsing: learn from the page that was read, choose the next step, and record what worked.
 *
 * <p>The order matters and it is the whole design. <b>Learn first</b>, from the page that is on the screen now,
 * because that is the only moment its words are in front of us; then choose, using what the store holds - including
 * what this very page just taught. <b>Record last</b>, and only after the step is proved to have done something:
 * a relation becomes confirmed when a step that used it actually worked on his phone, never because the app wanted
 * it to.
 *
 * <p>The pieces stay separate: {@link Links} holds counts, {@link Walker} ranks by them, {@link SafetyGate} decides
 * safety, {@link StepProof} decides whether anything happened. This class only puts them in the right order.
 */
public final class Browsing {

    private Browsing() { }

    /** What one turn produced: the step, or the sentence that stopped it, and what the page taught. */
    public static final class Turn {
        public final Walker.Out step;
        public final boolean learned;
        public final String said;
        /** Whether the choice was made on the words the control shares with the request, not on a relation. */
        public final boolean byWords;
        Turn(Walker.Out step, boolean learned, String said, boolean byWords) {
            this.step = step;
            this.learned = learned;
            this.said = said == null ? "" : said;
            this.byWords = byWords;
        }
    }

    /**
     * One turn.
     *
     * @param title    the page's title, which is what it says it is about
     * @param headings its headings, which say the same thing more quietly
     * @param pageText the page's own words
     * @param nodes    the screen as {@link PageView} sees it
     * @param goal     what he asked for
     * @param pkg      the app in front
     * @param store    what the pages have taught so far; null means nothing was learned yet
     */
    public static Turn step(String title, List<String> headings, String pageText,
                            List<SafetyGate.Node> nodes, String goal, String pkg, LinkStore store) {
        boolean learned = false;
        if (store != null && pageText != null && pageText.trim().length() > 0) {
            learned = store.learn(title, headings, pageText);
        }
        Links links = store == null ? null : store.links();
        Walker.Out out = Walker.next(goal, nodes, pkg, links);
        boolean byWords = out.go && out.step != null && out.step.plan != null
                && Walker.share(Walker.norm(goal), Walker.norm(out.step.plan.element)) > 0;
        return new Turn(out, learned, out.said, byWords);
    }

    /**
     * What a run is worth, in one sentence.
     *
     * <p>A loop that runs and learns nothing is not a success, and it must not be reported as one: if the store
     * came out of the run with no relations at all, that is the sentence, whatever the run looked like from the
     * outside. A choice is reported with the count behind it, and a stop is reported with its own words.
     */
    public static String verdict(LinkStore store, String chosen, int count, String stoppedSaid) {
        return verdict(store, chosen, count, false, stoppedSaid);
    }

    public static String verdict(LinkStore store, String chosen, int count, boolean byWords, String stoppedSaid) {
        if (store == null || store.links().size() == 0) {
            return "اللفة اشتغلت بس مافيش ولا علاقة اتعلمت — ده مش نجاح";
        }
        if (chosen == null || chosen.trim().length() == 0) {
            return stoppedSaid == null || stoppedSaid.trim().length() == 0
                    ? "وقفت ومش عارف أوصّل الطلب بحاجة على الشاشة" : stoppedSaid.trim();
        }
        if (byWords) {
            // chosen because its own name carries a word of the request: that is a word match, and calling it a
            // relation with a count would claim evidence that was never used
            return "اخترت «" + chosen + "» لأن اسمه فيه كلمة من طلبي — ده تشابه كلام، مش علاقة بعدد";
        }
        if (count < Links.MIN) {
            return "شفت «" + chosen + "» في " + count + " صفحة بس — قليل أوي عشان أختاره، مش هدّعي إنه دليل";
        }
        return "اخترت «" + chosen + "» لأني شفتهم مع بعض في " + count + " صفحة";
    }

    /**
     * The step was executed: record whether it actually worked.
     *
     * <p>Only a proved step confirms the relation it was chosen on. An unproved one is not a failure of the app, it
     * is a relation that has not earned anything yet - and saying so is what keeps the store from turning into a
     * rumour mill.
     */
    public static boolean record(LinkStore store, String goal, String chosen, int proof, boolean onHisPhone) {
        if (store == null || chosen == null || chosen.trim().length() == 0) return false;
        if (proof != StepProof.PROVED) return false;
        // His rule from 11 December, applied here: an emulator's screens are not the screens he will meet, so a
        // success there is a suggestion like a page it read, not a confirmation. Only his own phone confirms.
        if (!onHisPhone) return false;
        return store.worked(goal, chosen);
    }
}
