package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The sentence the app says before it moves inside an app, and the sentence it says when it does not arrive.
 *
 * <p>Main's three constraints, 23 December, all of them from how Ahmed talks:
 *
 * <ol>
 *   <li><b>One breath.</b> «هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟» is the length. Anything longer loses a man who
 *       cannot see the screen, and the question at the end is answered with one word - «أيوه» or «لأ».</li>
 *   <li><b>No dead ends.</b> «مش لاقي «الحالات» في واتساب» on its own leaves him with nothing to do. A failure says
 *       what it found and offers the nearest thing it can do («أفتح واتساب نفسه؟»). A failure with no offer is not a
 *       sentence, it is a wall.</li>
 *   <li><b>A failed row is recorded, never deleted.</b> The table keeps the row and the count of how often its word
 *       failed, because a wrong row that is removed is a wrong row we forget we had.</li>
 * </ol>
 */
public final class SectionPath {

    /** One breath: the longest line the app says before it moves. */
    public static final int MAX_WORDS = 14;

    private SectionPath() { }

    /** «هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟» - app, then the place, then whose. */
    public static String ask(String appName, String sectionWord, String person) {
        String app = appName == null || appName.trim().length() == 0 ? "البرنامج" : appName.trim();
        String place = sectionWord == null || sectionWord.trim().length() == 0 ? "اللي إنت عايزه" : sectionWord.trim();
        String who = person == null ? "" : person.trim();
        String look = who.length() == 0 ? place : place + " " + who;
        return "هفتح " + app + "، وأدور على " + look + ". أفتح؟";
    }

    /** True when the line can be said in one breath and ends in a question one word can answer. */
    public static boolean oneBreath(String line) {
        if (line == null) return false;
        String t = line.trim();
        if (t.length() == 0) return false;
        if (!t.endsWith("؟")) return false;
        if (t.indexOf('؟') != t.lastIndexOf('؟')) return false;      // one question, at the end
        String[] w = t.split("\\s+");
        return w.length <= MAX_WORDS;
    }

    /** True when a line that reports a failure still offers him something to do. */
    public static boolean offersSomething(String line) {
        if (line == null) return false;
        String t = line.trim();
        if (!t.endsWith("؟")) return false;
        return t.indexOf("أفتح") >= 0 || t.indexOf("أجرب") >= 0 || t.indexOf("تحب") >= 0;
    }

    /**
     * What the app says when it arrived somewhere that is not the place it was looking for: the missing word, what it
     * did find, and the nearest thing it can do - as one line, ending in the question that one word answers.
     */
    public static String missed(String appName, AppSections.Row row, List<String> screenLabels) {
        String app = appName == null || appName.trim().length() == 0 ? "البرنامج" : appName.trim();
        String look = row == null ? "" : (row.anchor.length() > 0 ? row.anchor : (row.words.length > 0 ? row.words[0] : ""));
        StringBuilder seen = new StringBuilder();
        List<String> labels = screenLabels == null ? new ArrayList<String>() : screenLabels;
        for (int i = 0; i < labels.size() && i < 3; i++) {
            if (seen.length() > 0) seen.append("، ");
            seen.append("«").append(labels.get(i).trim()).append("»");
        }
        String found = seen.length() == 0 ? "مفيش حاجة مقروءة على الشاشة" : seen.toString();
        return "مش لاقي «" + look + "» في " + app + "، اللي لاقيته " + found + ". أفتح " + app + " نفسه؟";
    }

    /** How often each app's word failed to arrive. Kept so a wrong row is repaired, never quietly removed. */
    private static final Map<String, Integer> FAILS = new LinkedHashMap<String, Integer>();

    private static String key(String pkg, String word) {
        return (pkg == null ? "" : pkg.trim()) + "|" + (word == null ? "" : word.trim());
    }

    public static synchronized void failed(String pkg, String word) {
        String k = key(pkg, word);
        Integer had = FAILS.get(k);
        FAILS.put(k, had == null ? 1 : had.intValue() + 1);
    }

    public static synchronized int failures(String pkg, String word) {
        Integer had = FAILS.get(key(pkg, word));
        return had == null ? 0 : had.intValue();
    }

    public static synchronized List<String> failedRows() {
        return new ArrayList<String>(FAILS.keySet());
    }

    public static synchronized void clearFails() {
        FAILS.clear();
    }
}
