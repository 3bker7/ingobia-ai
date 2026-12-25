package ai.ingobia.voice;

/**
 * «تقصد الساعة؟» — the question a word two faults away from a name earns.
 *
 * <p>The one-fault rule is the rule for ACTING: a word one letter from a name is that name and the app opens it.
 * Asking is not acting, so it can be looser: when he asks to see something, nothing resolves, and the word is two
 * faults from an app name the phone ships or from a section it knows, the app asks which one he meant instead of
 * searching the web for a broken word or doing something else with it (MAIN INSTRUCTION,
 * 21 December, decision-1077).
 *
 * <p>Narrow on purpose, and quiet when it is not sure:
 * <ul>
 *   <li>only a sentence whose verb asks to SEE something («أشوف»، «وريني»، «شوف»…), and only when that verb has
 *       something after it;</li>
 *   <li>nothing is asked when the word already resolves - a clean name opens, it does not ask;</li>
 *   <li>nothing is asked when no name is near at all: an ordinary word stays an ordinary word;</li>
 *   <li>one question per sentence, and it is the sentence's only action: the caller asks and stops.</li>
 * </ul>
 */
public final class DidYouMean {

    /** The verbs whose object he wants to see. */
    static final String[] SHOW = {"اشوف", "أشوف", "شوف", "وريني", "ورينى", "ورينيه", "ابص", "أبص", "بص", "اعرض"};

    /** A word shorter than this is not asked about: «الجو» and «البيت» are things he looks up, not broken names. */
    static final int MIN_WORD = 4;

    private DidYouMean() { }

    static boolean show(String w) {
        String n = NameSlot.norm(Normalize.of(w));
        for (int i = 0; i < SHOW.length; i++) if (n.equals(NameSlot.norm(Normalize.of(SHOW[i])))) return true;
        return false;
    }

    /** The question, or "" when there is nothing to ask about. */
    public static String ask(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return "";
        String[] w = n.split("\\s+");
        int at = -1;
        for (int i = 0; i < w.length; i++) if (show(w[i])) { at = i; break; }
        if (at < 0 || at + 1 >= w.length) return "";
        // what he asked to see: everything after the verb, and its last word is the name
        StringBuilder b = new StringBuilder();
        for (int i = at + 1; i < w.length; i++) {
            if (b.length() > 0) b.append(' ');
            b.append(w[i]);
        }
        String thing = b.toString();
        String word = w[w.length - 1];
        if (word.length() < MIN_WORD) return "";
        // a sentence that names an app anywhere is not a question: «وريني الجروبات في فيسبوك لايت» names the app, and
        // its last word is part of that name - asking «تقصد ربيت؟» there would be a question about a name he said
        // properly (found 21 December, measuring the first held-out set: two rows moved from right to asked)
        for (int len = 1; len <= 3; len++) {
            for (int i = 0; i + len <= w.length; i++) {
                StringBuilder r = new StringBuilder();
                for (int k = 0; k < len; k++) {
                    if (k > 0) r.append(' ');
                    r.append(w[i + k]);
                }
                if (KnownApps.names(r.toString())) return "";
            }
        }
        // it resolves: a clean name opens, and a clean name is not a question
        if (KnownApps.exact(word) || KnownApps.close(word).length() > 0
                || KnownApps.closeWhole(thing).length() > 0) return "";
        Sections sec = Sections.shipped();
        if (sec != null && sec.resolve(word).length() > 0) return "";
        // two faults from an app the phone ships
        String near = KnownApps.nearWithin(word, 2);
        if (near.length() > 0) {
            // the question keeps the name it asked about: an explicit «أيوه» opens it (main, 25 December - a question
            // with no path is the same defect as a claim with no proof)
            AppAsk.offer(near, System.currentTimeMillis());
            return "تقصد " + near + "؟";
        }
        // or from a place inside an app
        String nearSection = sec == null ? "" : sec.near(word);
        if (nearSection.length() > 0) {
            AppAsk.offer(nearSection, System.currentTimeMillis());
            return "تقصد " + nearSection + "؟";
        }
        return "";
    }
}
