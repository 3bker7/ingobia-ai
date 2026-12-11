package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How Egyptians actually say things, applied before anything is understood: letters that stand in for
 * each other (ق/ك، ث/س، ذ/ز، ة/ه)، the same verb in many shapes (اتصل/اطصل/رن/كلم)، and app names said
 * wrong (وتساب، انستقرام، يو تيوب). The tables live in one file, assets/words.json, so they can grow
 * without touching code. Folding never changes what the owner sees: the screen shows what he said, and
 * adds what it understood only when the two differ. Plain Java, tested off the device.
 */
public final class Pronounce {

    private final Map<Character, Character> letters = new LinkedHashMap<Character, Character>();
    private final List<String[]> verbPhrases = new ArrayList<String[]>();   // folded tokens -> verb
    private final List<String[]> namePhrases = new ArrayList<String[]>();   // folded tokens -> canonical

    private Pronounce() { }

    /** Reads the tables. A missing or broken file gives a folding-only table, never an exception. */
    public static Pronounce load(String wordsJson) {
        Pronounce p = new Pronounce();
        Object root = Json.parse(wordsJson);
        Map<String, Object> l = Json.obj(Json.obj(root).get("letters"));
        for (Map.Entry<String, Object> e : l.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (k != null && k.length() == 1 && v instanceof String && ((String) v).length() == 1) {
                p.letters.put(Character.valueOf(k.charAt(0)), Character.valueOf(((String) v).charAt(0)));
            }
        }
        p.collect(Json.obj(Json.obj(root).get("verbs")), p.verbPhrases);
        p.collect(Json.obj(Json.obj(root).get("names")), p.namePhrases);
        return p;
    }

    private void collect(Map<String, Object> table, List<String[]> into) {
        for (Map.Entry<String, Object> e : table.entrySet()) {
            Object v = e.getValue();
            if (!(v instanceof String)) continue;
            String[] from = fold(e.getKey()).split(" ");
            String to = (String) v;
            if (from.length == 0 || from[0].length() == 0) continue;
            into.add(new String[]{String.join(" ", from), to});
        }
        // longest phrase first, so «دور على» wins over «دور» and «فيس بوك لايت» over «فيس»
        java.util.Collections.sort(into, new java.util.Comparator<String[]>() {
            public int compare(String[] a, String[] b) {
                int at = a[0].split(" ").length, bt = b[0].split(" ").length;
                if (at != bt) return bt - at;
                return b[0].length() - a[0].length();
            }
        });
    }

    /** Letters unified, tashkeel dropped, Latin lowercased, one space between words. */
    public String fold(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        boolean space = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x064B && c <= 0x0655) continue;                 // tashkeel
            if (c == 0x0670 || c == 0x0640) continue;                 // dagger alef, tatweel
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\u00a0') { space = sb.length() > 0; continue; }
            if (c == '?' || c == '؟' || c == '!' || c == '.' || c == ',' || c == '،' || c == '؛' || c == ';'
                    || c == ':' || c == '"' || c == '\'' || c == '«' || c == '»' || c == '(' || c == ')'
                    || c == '-' || c == '\u2014' || c == '\u2013') { space = sb.length() > 0; continue; }
            if (space) { sb.append(' '); space = false; }
            Character mapped = letters.get(Character.valueOf(c));
            char out = mapped == null ? c : mapped.charValue();
            sb.append(Character.toLowerCase(out));
        }
        return wordEnds(sb.toString().trim());
    }

    /**
     * At the end of a word ه and ة and ت are the same sound in Egyptian («مرة»/«مره»/«مرت»,
     * «حاسبة»/«حاسبه»). Only at the end: inside a word they are different letters.
     */
    static String wordEnds(String folded) {
        if (folded.length() == 0) return folded;
        String[] words = folded.split(" ");
        StringBuilder out = new StringBuilder(folded.length());
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.length() > 0) {
                char last = w.charAt(w.length() - 1);
                if (last == 'ة' || last == 'ت' || last == 'ه') {
                    w = w.substring(0, w.length() - 1) + 'ه';
                }
            }
            if (out.length() > 0) out.append(' ');
            out.append(w);
        }
        return out.toString();
    }

    /** The canonical app name when the words are a known mispronunciation, otherwise the folded text. */
    public String appName(String folded) {
        String[] t = folded.split(" ");
        for (String[] phrase : namePhrases) {
            String[] from = phrase[0].split(" ");
            int at = find(t, from, 0);
            if (at < 0) continue;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < t.length; i++) {
                if (i == at) {
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(phrase[1]);
                    i += from.length - 1;
                    continue;
                }
                if (sb.length() > 0) sb.append(' ');
                sb.append(t[i]);
            }
            return fold(sb.toString());
        }
        return folded;
    }

    /** CALL / OPEN / SEND / POST / SEARCH / PLAY, or "" when no known verb is in the words. */
    public String verb(String words) {
        String[] t = fold(words).split(" ");
        for (String[] phrase : verbPhrases) {
            if (find(t, phrase[0].split(" "), 0) >= 0) return phrase[1];
        }
        return "";
    }

    /** The words left after the verb, which is what the verb acts on: «اتصل على محمود» -> «محمود». */
    public String rest(String words) {
        String[] t = fold(words).split(" ");
        for (String[] phrase : verbPhrases) {
            String[] from = phrase[0].split(" ");
            int at = find(t, from, 0);
            if (at < 0) continue;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < t.length; i++) {
                if (i >= at && i < at + from.length) continue;
                if (sb.length() > 0) sb.append(' ');
                sb.append(t[i]);
            }
            String out = sb.toString().trim();
            boolean again = true;
            while (again) {
                again = false;
                String[] w = out.split(" ");
                if (w.length > 1 && ("علي".equals(w[0]) || "على".equals(w[0]) || "ل".equals(w[0])
                        || "لي".equals(w[0]) || "الى".equals(w[0]))) {
                    StringBuilder tail = new StringBuilder();
                    for (int i = 1; i < w.length; i++) {
                        if (tail.length() > 0) tail.append(' ');
                        tail.append(w[i]);
                    }
                    out = tail.toString();
                    again = true;
                }
            }
            return out;
        }
        return fold(words);
    }

    /** One line for the log: what he said and what it was taken to mean, when they differ. */
    public String understood(String heard, String folded) {
        String h = fold(heard);
        if (h.equals(folded)) return "";
        return "فهمت: " + folded;
    }

    static int find(String[] tokens, String[] phrase, int from) {
        outer:
        for (int i = from; i + phrase.length <= tokens.length; i++) {
            for (int j = 0; j < phrase.length; j++) {
                if (!tokens[i + j].equals(phrase[j])) continue outer;
            }
            return i;
        }
        return -1;
    }
}
