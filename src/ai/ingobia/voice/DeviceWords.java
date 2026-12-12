package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * His own names, kept on his phone and never in the shipped model: the labels of the apps installed on the
 * device and the names in his contact list, built at runtime, used only to protect a word the recogniser
 * mangled from being "corrected" into a word of our corpus.
 *
 * Nothing here is ever written to disk or into a model file. The exported training corpus stays masked, and
 * the model that ships knows no name of his.
 */
public final class DeviceWords {

    private final Map<String, String> exact = new HashMap<String, String>();
    private final List<String> words = new ArrayList<String>();

    /** Called with the installed app labels and the contact display names, already trimmed by the caller. */
    public DeviceWords addAll(Iterable<String> names) {
        if (names == null) return this;
        for (String raw : names) {
            if (raw == null) continue;
            for (String part : IngobiaModel.norm(raw).split(" ")) {
                if (part.length() < 2) continue;
                if (exact.containsKey(part)) continue;
                exact.put(part, part);
                words.add(part);
            }
        }
        return this;
    }

    public int size() { return words.size(); }

    /** The device word this token really is, or null. One edit is allowed: the recogniser drops a letter often. */
    /** A preposition glued to the front is how he actually speaks («لمحمود»، «بهدير»): never strip it. */
    private static boolean glued(String token, String word) {
        if (token.length() != word.length() + 1) return false;
        char c = token.charAt(0);
        return (c == '\u0644' || c == '\u0628' || c == '\u0648' || c == '\u0641' || c == '\u0643')
                && token.substring(1).equals(word);
    }

    public String match(String token) {
        String hit = exact.get(token);
        if (hit != null) return hit;
        if (token.length() < 3) return null;
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            if (Math.abs(w.length() - token.length()) > 1) continue;
            if (glued(token, w)) return null;
            // «لهضير» is «لـ» + a mangled «هدير»: keep the preposition, repair the name, and do it before the
            // plain one-edit rule, which would otherwise swallow the preposition as part of the distance
            char c = token.charAt(0);
            if ((c == '\u0644' || c == '\u0628' || c == '\u0648' || c == '\u0641' || c == '\u0643')
                    && Corrector.within2(token.substring(1), w)) {
                return c + w;
            }
            if (Corrector.within2(token, w)) return w;
        }
        return null;
    }
}
