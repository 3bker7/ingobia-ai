package ai.ingobia.voice;

/**
 * The words he adds after the request: «رن على أمينة وقولي لما يرد», «كلم حسين من التليفون ده», «افتح يوتيوب من
 * فضلك». They say how he wants it, not what he wants, and teaching them as vocabulary made an outside-the-domain
 * sentence a call (measured 17 December: 3 of 16 acted on). They are taken off before the sentence is read instead.
 *
 * <p>Measured 17 December: nine held-out sentences («أنا عايز تسجل اشتري لبس حالا لو ينفع») were refused and six
 * more («أنا عايز تشغل الواتساب حالا لو ينفع») were answered as a call, because the hedge at the end - «حالا لو
 * ينفع» - was read as part of the request.
 *
 * <p>Whole phrases only, longest first, and only at the end or the start of the sentence: «من» in the middle of a
 * sentence is part of what he asked for.
 */
public final class Tail {

    private Tail() { }

    /** The trailing phrases, longest first so a shorter one never leaves half a phrase behind. */
    static final String[] END = {
            "وقولي لما يرد", "وقولي لما ترد", "وقول لي لما يرد", "ولما يرد قولي", "وقولي لما يرد عليا",
            "من التليفون ده", "من الموبايل ده", "من التليفون دا", "من الموبايل دا", "من التليفون",
            "حالا لو ينفع", "حالا لو ينفع كده", "دلوقتي لو ينفع", "لو ينفع حالا",
            "لو سمحت", "من فضلك", "بعد اذنك", "بعد إذنك", "لو تكرمت", "لو ينفع"
    };

    /** The sentence without them, or the same sentence when it has none. */
    public static String strip(String said) {
        if (said == null) return "";
        String t = said.trim().replaceAll("\\s+", " ");
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = 0; i < END.length; i++) {
                String tail = END[i];
                if (t.endsWith(" " + tail)) { t = t.substring(0, t.length() - tail.length()).trim(); changed = true; }
                else if (t.equals(tail)) { t = ""; changed = true; }
            }
        }
        return t;
    }
}
