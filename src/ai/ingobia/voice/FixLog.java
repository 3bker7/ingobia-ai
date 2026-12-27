package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The file of sentences he corrected, with a count each: what the app hears wrong, in his own words.
 *
 * <p>main, 27 December: «يتسجل كجملة غلط في ملف يتقرا بعدين عشان نعرف إيه اللي بيتفهم غلط أكتر من غيره. الملف أعداد
 * وجمل مصححة، ومفيش حاجة بتطلع من التليفون». So: one line per correction, the same pair counted rather than repeated,
 * newest first, and the whole thing lives in this app's own directory on this phone.
 *
 * <p>Pure on purpose (java.io and text only): the counting and the order are the part worth a test, and the phone only
 * has to read and write the list.
 */
public final class FixLog {

    /** The most pairs the file keeps: it is read by a person later, not by a machine. */
    public static final int MAX = 200;

    private FixLog() { }

    /** The lines after adding this correction: the same pair goes up by one and moves to the top. */
    public static List<String> add(List<String> lines, String kind, String wrong, String right) {
        String key = FixPair.line(kind, wrong, right);
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        Map<String, String> order = new LinkedHashMap<String, String>();
        List<String> out = new ArrayList<String>();
        if (lines != null) {
            for (int i = 0; i < lines.size(); i++) {
                String ln = lines.get(i);
                if (ln == null || ln.trim().length() == 0) continue;
                String[] f = ln.split("\t");
                if (f.length < 4) continue;
                String k = f[0] + "\t" + f[1] + "\t" + f[2];
                int n;
                try { n = Integer.parseInt(f[3].trim()); } catch (Throwable t) { n = 1; }
                counts.put(k, n);
                order.put(k, ln);
            }
        }
        Integer had = counts.get(key);
        counts.remove(key);
        Map<String, Integer> bumped = new LinkedHashMap<String, Integer>();
        bumped.put(key, (had == null ? 0 : had.intValue()) + 1);
        bumped.putAll(counts);
        for (Map.Entry<String, Integer> e : bumped.entrySet()) {
            String[] f = e.getKey().split("\t");
            out.add(f[0] + "\t" + f[1] + "\t" + f[2] + "\t" + e.getValue().intValue());
            if (out.size() >= MAX) break;
        }
        return out;
    }

    /** How many times each kind was corrected: the count he reads first. */
    public static Map<String, Integer> byKind(List<String> lines) {
        Map<String, Integer> m = new LinkedHashMap<String, Integer>();
        if (lines == null) return m;
        for (int i = 0; i < lines.size(); i++) {
            String[] f = (lines.get(i) == null ? "" : lines.get(i)).split("\t");
            if (f.length < 4) continue;
            int n;
            try { n = Integer.parseInt(f[3].trim()); } catch (Throwable t) { continue; }
            Integer had = m.get(f[0]);
            m.put(f[0], (had == null ? 0 : had.intValue()) + n);
        }
        return m;
    }
}
