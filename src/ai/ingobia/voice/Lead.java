package ai.ingobia.voice;

/**
 * A word in front that carries nothing: «خلاص ابحث عن ورشة» is the request «ابحث عن ورشة».
 *
 * <p>Measured, 16 December: 65 of the 175 rows the app still asked about began with a filler word - «خلاص»، «معلش»،
 * «طب»، «بص» - and with it in front the app did nothing at all. Silence is the worst answer, and the word in front
 * carries no meaning, so it comes off before anything reads the sentence.
 *
 * <p>Two guards: only the front of the sentence is touched, and only when a request is left behind. «خلاص» on its own
 * is him closing a subject, and nothing here turns that into work.
 */
public final class Lead {

    /** Words he puts in front of a request without adding anything to it. */
    static final String[] FILLERS = {"خلاص", "معلش", "طب", "بص", "طيب", "كده", "يعني", "لو سمحت", "من فضلك",
        "لو ينفع", "بعد اذنك", "بعد إذنك", "يا انجوبيا", "انجوبيا", "يا انجوبيه", "يا انجوبية"};

    private Lead() { }

    /**
     * The sentence with the words in front taken off, when a request is left behind.
     *
     * <p>Measured 16 December, and this is why the end of the sentence is not touched: stripping a softener from the end
     * («من فضلك»، «لو سمحت») fixes «ابحث عن ورشة من فضلك» and costs five rows on the second held-out set (428 right
     * became 423), so it is a net loss and it is not shipped. The end needs the same rule the «و» got - take it off
     * only when the sentence as heard leads nowhere - and that is its own row.
     */
    public static String strip(String said) {
        return strip(said, "");
    }

    /** The same, and his chosen name in front is taken off like the app's own name. */
    public static String strip(String said, String chosen) {
        if (said == null) return "";
        String s = said.trim();
        String mine = AiSettingsPlan.cleanName(chosen);
        if (mine.length() > 1) s = dropName(s, mine);
        for (int pass = 0; pass < 3; pass++) {
            String cut = once(s);
            if (cut.equals(s)) break;
            s = cut;
        }
        return s;
    }

    /** «يا أحمد» in front of a sentence that still says something is not part of the request. */
    static String dropName(String said, String name) {
        String n = Cover.norm(said);
        String want = Cover.norm(name);
        if (want.length() == 0) return said;
        String withYa = Cover.norm("يا " + name);
        int cut = -1;
        if (n.startsWith(withYa + " ")) cut = ("يا " + name).length();
        else if (n.startsWith(want + " ")) cut = name.length();
        if (cut < 0 || said.length() <= cut) return said;
        String rest = said.substring(cut).trim();
        // the name on its own is him calling, not a request: nothing is taken off
        if (rest.split("\\s+").length < 1) return said;
        return rest;
    }

    static final String[] TAILS = {"من فضلك", "لو سمحت", "لو ينفع", "بعد اذنك", "بعد إذنك",
        "بسرعة", "بسرعه", "حالا", "حالًا", "دلوقتي", "دلوقت"};

    /**
     * The sentence with the softeners off the end. It goes round until nothing more comes off: «ابحث عن ورشة حالا لو
     * ينفع» has two of them, and one pass left it silent (measured 16 December).
     */
    public static String tail(String s) {
        String out = s == null ? "" : s.trim();
        for (int pass = 0; pass < 4; pass++) {
            String cut = tailOnce(out);
            if (cut.equals(out)) break;
            out = cut;
        }
        return out;
    }

    static String tailOnce(String s) {
        String n = Cover.norm(s == null ? "" : s);
        for (int i = 0; i < TAILS.length; i++) {
            String f = Cover.norm(TAILS[i]);
            if (f.length() == 0 || n.length() <= f.length()) continue;
            if (!n.endsWith(f)) continue;
            if (n.charAt(n.length() - f.length() - 1) != ' ') continue;
            String rest = s.substring(0, s.length() - TAILS[i].length()).trim();
            if (rest.split("\\s+").length < 2) return s;
            return rest;
        }
        return s;
    }

    /** Words that turn a sentence around: taken off the front, what is left is not what he asked for. */
    static final String[] NEGATIONS = {"مش", "ما", "مات", "لا", "لأ", "لاء", "بلاش", "مبت", "غير", "بدون", "دون"};

    /**
     * The sentence with one word, then two, taken off the front.
     *
     * <p>For a reading that leads nowhere and a word in front that no list knows. Main's rule, 23 December: a list of
     * exception words is a chase - every week brings a word nobody wrote down - and a rule that works on any word is
     * the fix. «كويس كام ٤ زايد ٤» needs nobody to have written «كويس» anywhere.
     *
     * <p>The caller decides what "reads as a command" means; the guards live here. A negation is never taken off, and
     * nothing is taken off when the first word is one, so «مش عايز أحسب» cannot become «عايز أحسب». At most two words
     * come off: a sentence that needs three is not a command with a word in front of it.
     */
    public static String[] peeled(String said, int max) {
        if (said == null) return new String[0];
        String s = said.trim();
        String[] w = s.split("\\s+");
        if (w.length < 2) return new String[0];
        if (negation(w[0])) return new String[0];
        // no String.join here: it is API 26 and the app runs below that, and the suite's API test says so
        java.util.List<String> out = new java.util.ArrayList<String>();
        int upto = Math.min(max, w.length - 1);
        for (int k = 1; k <= upto; k++) {
            StringBuilder sb = new StringBuilder();
            for (int j = k; j < w.length; j++) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(w[j]);
            }
            String rest = sb.toString().trim();
            if (rest.length() == 0) break;
            out.add(rest);
        }
        return out.toArray(new String[0]);
    }

    /** Whether the word says no: a negation is never taken off the front of a sentence. */
    public static boolean negation(String w) {
        String n = Cover.norm(w == null ? "" : w);
        for (int i = 0; i < NEGATIONS.length; i++) if (n.equals(Cover.norm(NEGATIONS[i]))) return true;
        return false;
    }

    static String once(String s) {
        String n = Cover.norm(s);
        for (int i = 0; i < FILLERS.length; i++) {
            String f = Cover.norm(FILLERS[i]);
            if (f.length() == 0 || n.length() <= f.length()) continue;
            if (!n.startsWith(f)) continue;
            char after = n.charAt(f.length());
            if (after != ' ') continue;
            String rest = s.substring(FILLERS[i].length()).trim();
            // a filler with nothing behind it is not a request: he is closing a subject, not asking
            if (rest.split("\\s+").length < 2) return s;
            return rest;
        }
        return s;
    }
}
