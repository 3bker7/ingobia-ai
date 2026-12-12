package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What a cloud call is allowed to say about the apps on his phone.
 *
 * It used to say everything: forty labels in Arabic, on every call, whether his sentence named an app or
 * not. That is his installed-app list leaving the phone, and it was going out for a question that often
 * did not need it. The rule now:
 *
 *   - if his sentence already names an app, nothing about his apps is added. He said the name; the model
 *     gets his words and nothing more.
 *   - if it names none and the model has to choose, only the labels that share a word with what he said
 *     go, at most MAX of them, never the list.
 *   - if none of them share a word, a count goes instead of any name.
 *
 * The decision is pure, so the test can pin it without a phone.
 */
public final class CloudApps {

    public static final int NONE = 0;      // the sentence alone
    public static final int MATCHED = 1;   // the sentence plus a few names that fit what he said
    public static final int COUNT = 2;     // the sentence plus how many apps there are, no names

    /** How many names may ride along, ever. */
    public static final int MAX = 3;

    public static final class Out {
        public final int kind;
        public final List<String> labels;
        public final int total;
        Out(int kind, List<String> labels, int total) {
            this.kind = kind;
            this.labels = labels == null ? new ArrayList<String>() : labels;
            this.total = total;
        }
    }

    private CloudApps() { }

    public static Out choose(String said, List<String> all) { return choose(said, all, MAX); }

    public static Out choose(String said, List<String> all, int max) {
        List<String> none = new ArrayList<String>();
        int total = all == null ? 0 : all.size();
        if (said == null || said.trim().length() == 0) return new Out(NONE, none, total);
        if (all == null || all.isEmpty()) return new Out(NONE, none, 0);
        // he already said which app: his own words carry the name, and nothing of his list goes with them
        for (int i = 0; i < all.size(); i++) {
            String label = all.get(i);
            if (label == null || label.trim().length() == 0) continue;
            if (Labels.hit(said, new String[]{label})) return new Out(NONE, none, total);
        }
        List<String> matched = new ArrayList<String>();
        for (int i = 0; i < all.size() && matched.size() < max; i++) {
            String label = all.get(i);
            if (label == null || label.trim().length() == 0) continue;
            String[] words = Labels.fold(label).split(" ");
            for (int k = 0; k < words.length; k++) {
                if (words[k].length() < 3) continue;
                // exact, not near: «الحاجة» must not pull «الحاسبة» into a request about his apps. A name
                // that only nearly matches sends nothing, and a count goes instead.
                if (saidHasWord(said, words[k])) { matched.add(label.trim()); break; }
            }
        }
        if (matched.isEmpty()) return new Out(COUNT, none, total);
        return new Out(MATCHED, matched, total);
    }

    /** True when he said this word exactly, once the article and the spelling are folded. */
    static boolean saidHasWord(String said, String word) {
        String w = Labels.fold(word);
        String b = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
        String[] mine = Labels.fold(said).split(" ");
        for (int i = 0; i < mine.length; i++) {
            String m = mine[i];
            String mb = m.startsWith("ال") && m.length() > 3 ? m.substring(2) : m;
            if (mb.equals(b)) return true;
        }
        return false;
    }

    /** The line his own log carries, so what left the phone can be checked. */
    public static String line(int kind) {
        if (kind == MATCHED) return "السحابة: الجملة + أسماء برامج";
        if (kind == COUNT) return "السحابة: الجملة + عدد البرامج";
        return "السحابة: الجملة بس";
    }

    /** The same, as a code for the machine log. */
    public static String code(int kind) {
        if (kind == MATCHED) return "SENTENCE_APPS";
        if (kind == COUNT) return "SENTENCE_APPCOUNT";
        return "SENTENCE";
    }
}
