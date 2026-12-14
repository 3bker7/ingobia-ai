package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What to do when the screen does not name the control exactly.
 *
 * <p>The route path resolves a step through the map, which matches an exact normalised label and nothing else.
 * That is the proven path and it does not change. The five rules in {@link Match} are more forgiving, and letting
 * them choose would widen what a tap may land on: a near match, an id match, a description that contains the word.
 * On this phone a wrong tap is a message to the wrong person, so the rules never choose.
 *
 * <p>They propose. One proposal is a question with one control and its id, and it is pressed only on his word.
 * Two or more is a question with the choices, and nothing is pressed. That keeps the property the map path has:
 * a tap lands on something the app can name exactly, or on something he named himself.
 *
 * <p>This class is the decision and nothing else. It holds no Android types, so the property can be tested
 * without a phone, which is the only way a rule about pressing can be proved before it presses.
 */
public final class TapAsk {

    /** Nothing to press and nothing to ask: the screen does not offer the control. */
    public static final int NONE = 0;
    /** Exactly one candidate: ask him, naming it. A press is needed before anything happens. */
    public static final int ONE = 1;
    /** More than one: ask which, and never choose. */
    public static final int MANY = 2;

    public final int kind;
    public final Match.Node one;            // set when kind is ONE
    public final Match.Node a, b;           // the first two when kind is MANY
    public final String said;               // his sentence, or "" when there is nothing to say

    private TapAsk(int kind, Match.Node one, Match.Node a, Match.Node b, String said) {
        this.kind = kind;
        this.one = one;
        this.a = a;
        this.b = b;
        this.said = said;
    }

    /**
     * The question for a label the map could not resolve exactly.
     *
     * <p>{@code exactFound} is what the map path answered: when it found the control, this class has no opinion and
     * returns NONE with no sentence, because the caller is about to do what it always did.
     */
    public static TapAsk decide(boolean exactFound, List<Match.Node> nodes, String want) {
        if (exactFound) return new TapAsk(NONE, null, null, null, "");
        String w = want == null ? "" : want.trim();
        if (w.length() == 0) return new TapAsk(NONE, null, null, null, "");
        Match.Pick p = Match.pick(nodes, w);
        if (p == null) return new TapAsk(NONE, null, null, null, "مش لاقي «" + w + "» على الشاشة دي");
        if (p.found()) {
            return new TapAsk(ONE, p.one, null, null,
                    "مش لاقي «" + w + "» بالظبط، بس فيه زرار قريب منه. أدوس عليه؟");
        }
        if (p.tie()) {
            return new TapAsk(MANY, null, p.a, p.b, "فيه أكتر من حاجة تشبه «" + w + "». أنهي واحد؟");
        }
        return new TapAsk(NONE, null, null, null, "مش لاقي «" + w + "» على الشاشة دي");
    }

    /** True only when he has to be asked before anything is pressed. */
    public boolean asks() {
        return kind == ONE || kind == MANY;
    }

    /** The id of the single proposal, or "" when there is nothing to name. */
    public String proposedId() {
        return one == null ? "" : one.viewId;
    }

    /** The choices, in the order they are offered. */
    public List<String> choices() {
        List<String> out = new ArrayList<String>();
        // the label first: these strings are read to him, and a view id read aloud is
        // «com.whatsapp:id/btn_send». The id is the fallback for a control with no label at all
        if (a != null) out.add(a.text.length() > 0 ? a.text : a.viewId);
        if (b != null) out.add(b.text.length() > 0 ? b.text : b.viewId);
        return out;
    }
}
