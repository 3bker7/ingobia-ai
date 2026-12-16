package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The learned self-correction, as the phone runs it: a delete index over the corpus vocabulary, candidates
 * scored by unigram and bigram counts, so a word the recogniser misheard is replaced by the most likely real
 * word of his domain before the intent is decided.
 *
 * Two files, both plain text, both shipped in assets: lexicon.tsv (word, count) and bigrams.tsv (w1, w2, count).
 */
public final class Corrector {

    private final Map<String, Integer> uni = new HashMap<String, Integer>();
    private final Map<String, Integer> bi = new HashMap<String, Integer>();
    private final Map<String, List<String>> index = new HashMap<String, List<String>>();
    private double total = 0;

    public static Corrector load(String lexiconPath, String bigramPath) throws IOException {
        Corrector c = new Corrector();
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(lexiconPath), StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() == 0) continue;
                String[] f = line.split("\t");
                if (f.length < 2) continue;
                int n = Integer.parseInt(f[1].trim());
                c.uni.put(f[0], n);
                c.total += n;
            }
        } finally { r.close(); }
        for (String w : c.uni.keySet()) {
            for (String d : deletes(w)) {
                List<String> l = c.index.get(d);
                if (l == null) { l = new ArrayList<String>(); c.index.put(d, l); }
                l.add(w);
            }
        }
        r = new BufferedReader(new InputStreamReader(new FileInputStream(bigramPath), StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() == 0) continue;
                String[] f = line.split("\t");
                if (f.length < 3) continue;
                c.bi.put(f[0] + "|" + f[1], Integer.parseInt(f[2].trim()));
            }
        } finally { r.close(); }
        return c;
    }

    /** Names from his own phone: a word that is one of them is left alone, whatever the corpus thinks. */
    public DeviceWords device = null;

    /**
     * The tiered engine, when it loaded. It answers first and this class stays as the fallback: if the tiered
     * engine is missing or throws, the flat path below still corrects, so a bad asset never leaves the app with
     * no corrector at all.
     */
    public TextEngine tier = null;

    /**
     * How often this word appears in the shipped corpus, 0 when it is not a word of it. Read-only, additive:
     * it is how the caller decides whether a correction is an improvement or just a different sentence.
     * Kept from the previous port on purpose: the caller depends on it, and the model agent's newer file did
     * not carry it.
     */
    public int count(String word) {
        if (word == null) return 0;
        Integer n = uni.get(IngobiaModel.norm(word).trim());
        return n == null ? 0 : n.intValue();
    }

    /**
     * Whether this word is one of his own words, as the corpus has it.
     *
     * <p>Why it is here: a name the recogniser mangled («الديسوكرد») and a real word of his («اخبار») look the same to a
     * letter-distance test, so the distance alone opened the wrong app for «أشوف أخبار الأهلي» (measured 16 December).
     * The vocabulary is what tells them apart.
     */
    public boolean known(String w) {
        if (w == null) return false;
        String n = IngobiaModel.norm(w);
        if (n.length() == 0) return false;
        Integer c = uni.get(n);
        return c != null && c >= 3;
    }

    public String correct(String sentence) {
        if (tier != null) {
            try {
                tier.device = device;
                return tier.correct(sentence);
            } catch (Throwable ignored) {
                // the flat path below is the fallback, on purpose
            }
        }
        String n = IngobiaModel.norm(sentence);
        if (n.length() == 0) return "";
        String[] raw = n.split(" ");
        List<String> tokList = new ArrayList<String>(raw.length);
        for (int i = 0; i < raw.length; i++) {
            // a name the recogniser split in two («هدي ر») is rejoined when the join is one of his own words
            if (device != null && i + 1 < raw.length) {
                String joined = raw[i] + raw[i + 1];
                if (device.match(joined) != null) { tokList.add(joined); i++; continue; }
            }
            tokList.add(raw[i]);
        }
        String[] tok = tokList.toArray(new String[0]);
        List<String> out = new ArrayList<String>(tok.length);
        for (int i = 0; i < tok.length; i++) {
            String t = tok[i];
            if (device != null) {
                String own = device.match(t);
                if (own != null) { out.add(own); continue; }
            }
            Integer known = uni.get(t);
            if (known != null && known >= 3) { out.add(t); continue; }
            Set<String> cands = new HashSet<String>();
            List<String> a = index.get(t);
            if (a != null) cands.addAll(a);
            for (String d : deletes(t)) {
                List<String> b = index.get(d);
                if (b != null) cands.addAll(b);
            }
            String prev = out.isEmpty() ? null : out.get(out.size() - 1);
            String next = i + 1 < tok.length ? tok[i + 1] : null;
            String best = null;
            double bestScore = Double.NEGATIVE_INFINITY;
            int bestCount = -1;
            // ties are broken by count and then by the word itself, so the answer never depends on hash order
            for (String c : cands) {
                if (!within2(t, c)) continue;
                double s = Math.round(score(c, prev, next) * 1e9) / 1e9;
                int cnt = uni.containsKey(c) ? uni.get(c) : 0;
                if (best == null || s > bestScore || (s == bestScore && (cnt > bestCount || (cnt == bestCount && c.compareTo(best) < 0)))) {
                    bestScore = s; bestCount = cnt; best = c;
                }
            }
            out.add(best == null ? t : best);
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < out.size(); i++) { if (i > 0) b.append(' '); b.append(out.get(i)); }
        return b.toString();
    }

    private double score(String w, String prev, String next) {
        int cw = uni.containsKey(w) ? uni.get(w) : 0;
        double s = Math.log((cw + 0.1) / total);
        if (prev != null) {
            int c = bi.containsKey(prev + "|" + w) ? bi.get(prev + "|" + w) : 0;
            s += 0.6 * Math.log((c + 0.1) / ((uni.containsKey(prev) ? uni.get(prev) : 0) + 1));
        }
        if (next != null) {
            int c = bi.containsKey(w + "|" + next) ? bi.get(w + "|" + next) : 0;
            s += 0.6 * Math.log((c + 0.1) / (cw + 1));
        }
        return s;
    }

    static Set<String> deletes(String w) {
        Set<String> s = new HashSet<String>();
        for (int i = 0; i < w.length(); i++) s.add(w.substring(0, i) + w.substring(i + 1));
        return s;
    }

    static boolean within2(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 2) return false;
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            cur[0] = i;
            int best = cur[0];
            for (int j = 1; j <= b.length(); j++) {
                int v = Math.min(prev[j] + 1, Math.min(cur[j - 1] + 1, prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1)));
                cur[j] = v;
                if (v < best) best = v;
            }
            if (best > 2) return false;
            prev = cur;
        }
        return prev[b.length()] <= 2;
    }
}
