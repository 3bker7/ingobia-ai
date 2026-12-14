package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The recorded steps as something the app can look things up in: a vector per step, and the nearest steps for a
 * question.
 *
 * <p>The document (`docs/INGOBIA-BRAIN-AR.md` §5-6) fixes the shape: one description per step, the vector computed
 * from that description, and the retrieval is a nearest-first walk over the vectors. It also fixes the rule this
 * class exists to honour: <b>no key</b>. So the vector is the document's own fallback - word weights hashed into
 * {@link #DIMS} numbers - which finds words, not meanings, and is honest about that. When the small embedding pack
 * arrives it replaces the arithmetic and nothing else changes, because the text is the original and the vector is
 * derived from it.
 *
 * <p>Two rules, and they are the reason this class can be trusted with a decision:
 * <ol>
 *   <li>a nearest step is evidence, never an instruction - it says «last time, on a screen like this, this was
 *       chosen and this happened», and the gate still decides what may be pressed;</li>
 *   <li>below {@link #MIN} it says it does not know, in words, instead of returning the closest thing it has. The
 *       closest thing is how a memory turns into a rumour.</li>
 * </ol>
 */
public final class Memory {

    /** 384 numbers per step, as the document specifies. */
    public static final int DIMS = 384;

    /** Below this similarity a step is not evidence. One shared word is a coincidence, not a memory. */
    public static final double MIN = 0.20;

    private Memory() { }

    /** One recorded step, as the memory sees it: the line it came from and its vector. */
    public static final class Item {
        public final String line;
        public final String description;
        public final double[] vector;
        Item(String line, String description, double[] vector) {
            this.line = line;
            this.description = description;
            this.vector = vector;
        }
    }

    /** The description the document specifies: one sentence per step, before any arithmetic. */
    public static String describe(String pkg, String read, List<String> options, String choice, String outcome) {
        StringBuilder sb = new StringBuilder();
        sb.append("في تطبيق ").append(pkg == null || pkg.length() == 0 ? "غير معروف" : pkg).append("، ");
        sb.append("على شاشة فيها ").append(shorten(read, 200)).append("، ");
        sb.append("كان قدامه ");
        if (options == null || options.isEmpty()) sb.append("مفيش حاجة تتلمس");
        else {
            for (int i = 0; i < options.size() && i < 8; i++) {
                if (i > 0) sb.append(" و");
                sb.append(options.get(i));
            }
        }
        sb.append("، اختار ").append(choice == null || choice.length() == 0 ? "ولا حاجة" : choice);
        sb.append("، وحصل ").append(outcome == null || outcome.length() == 0 ? "ولا حاجة" : outcome);
        return sb.toString();
    }

    static String shorten(String s, int max) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() <= max ? t : t.substring(0, max);
    }

    /**
     * A vector for a piece of text: every word hashed to a dimension and weighted, then the whole thing normalised.
     *
     * <p>Weighting is the plain kind - a longer, rarer-looking word counts more than a two-letter one - because a
     * real IDF needs a corpus and this must work on the first day. The arithmetic is deliberately simple enough to
     * explain to him in one sentence: «كل كلمة بتروح خانة، والكلام اللي كلماته زي كلام تاني بيبقى قريب منه».
     */
    public static double[] vector(String text) {
        double[] v = new double[DIMS];
        if (text == null || text.length() == 0) return v;
        String[] words = Walker.norm(text).split(" ");
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.length() < 2) continue;
            String stem = Links.stem(w);
            int h = hash(stem.length() >= 3 ? stem : w);
            double weight = 1.0 + Math.min(3, w.length()) / 3.0;
            v[Math.abs(h % DIMS)] += weight;
        }
        return normalise(v);
    }

    static int hash(String s) {
        int h = 7;
        for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i);
        return h;
    }

    static double[] normalise(double[] v) {
        double sum = 0;
        for (int i = 0; i < v.length; i++) sum += v[i] * v[i];
        if (sum <= 0) return v;
        double len = Math.sqrt(sum);
        for (int i = 0; i < v.length; i++) v[i] /= len;
        return v;
    }

    /** How close two vectors are, 0 to 1. */
    public static double cosine(double[] a, double[] b) {
        if (a == null || b == null || a.length != b.length) return 0;
        double dot = 0;
        for (int i = 0; i < a.length; i++) dot += a[i] * b[i];
        return dot;      // both are normalised, so the dot product is the cosine
    }

    /** Build the index from the lines on disk. A line that cannot be read is skipped, never guessed at. */
    public static List<Item> index(List<String> lines) {
        List<Item> out = new ArrayList<Item>();
        if (lines == null) return out;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line == null || !line.startsWith("{")) continue;
            String pkg = Words.field(line, "pkg");
            String read = Words.field(line, "read");
            String choice = Words.field(line, "choice");
            String outcome = Words.field(line, "outcome");
            List<String> options = new ArrayList<String>();
            int at = line.indexOf("\"options\":[");
            if (at >= 0) {
                int end = line.indexOf(']', at);
                if (end > at) {
                    String inner = line.substring(at + 11, end);
                    String[] parts = inner.split("\",\"");
                    for (int j = 0; j < parts.length && options.size() < 8; j++) {
                        String o = parts[j].replace("\"", "").trim();
                        if (o.length() > 0) options.add(o);
                    }
                }
            }
            String description = describe(pkg, read, options, choice, outcome);
            out.add(new Item(line, description, vector(description)));
        }
        return out;
    }

    /** The steps nearest to a question, heaviest first, never more than {@code k}. */
    public static List<Item> nearest(List<Item> index, String question, int k) {
        List<Item> out = new ArrayList<Item>();
        if (index == null || index.isEmpty()) return out;
        double[] q = vector(question);
        double[] score = new double[index.size()];
        Integer[] order = new Integer[index.size()];
        for (int i = 0; i < index.size(); i++) {
            score[i] = cosine(q, index.get(i).vector);
            order[i] = Integer.valueOf(i);
        }
        java.util.Arrays.sort(order, new java.util.Comparator<Integer>() {
            public int compare(Integer a, Integer b) { return Double.compare(score[b.intValue()], score[a.intValue()]); }
        });
        for (int i = 0; i < order.length && out.size() < k; i++) {
            int idx = order[i].intValue();
            if (score[idx] < MIN) break;
            out.add(index.get(idx));
        }
        return out;
    }

    /** What the memory says, in one sentence, with the similarity behind it - or that it does not know. */
    public static String recall(List<Item> index, String question) {
        List<Item> found = nearest(index, question, 1);
        if (found.isEmpty()) return "مالقيتش حاجة زي ده في ذاكرتي";
        Item it = found.get(0);
        double score = cosine(vector(question), it.vector);
        return "قرب من ده قبل كده (تشابه " + Math.round(score * 100) + "٪): " + it.description;
    }
}
