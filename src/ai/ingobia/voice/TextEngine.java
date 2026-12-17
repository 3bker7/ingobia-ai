package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The text engine in the shape the merged algorithm asks for, tier by tier.
 *
 * <p>One tier generates candidates and it is small: 1,298 words, the ones with a count of 20 or more in the
 * shipped corpus, indexed by their deletions so a near miss finds them without an edit-distance sweep. The
 * full 16,215-word lexicon is a second tier that only answers "is this a real word" by binary search; it never
 * proposes a candidate, because a word out of that long tail is a word the app has no business putting in a
 * sentence he did not say.
 *
 * <p>Edit-1 variants are generated exactly, but only for short tokens. A token longer than {@link #LONG}
 * characters that the lexicon does not know is not corrected at all: at that length the nearest word is
 * usually a different word, and a wrong correction is worse than a visible mistake.
 *
 * <p>The last tier is the sentence. Candidates are ranked cheaply, only the top few are built into whole
 * sentences and scored against the bigram model, and ties are broken by the word itself so the answer never
 * depends on hash order.
 */
public final class TextEngine {

    /** The lowest count a half of a split may have; see the note in split() for where 50 comes from. */
    static final int SPLIT_FLOOR = 50;

    /** The count at or above which a word may generate a candidate. */
    public static final int HOT_MIN_COUNT = 20;
    /**
     * Longer than this and an unknown token is left exactly as it was heard. Not a tight guard: Arabic words
     * run long, and a dropped letter inside an eight-letter word is still a repair, not a rewrite. What keeps a
     * long token safe is the distance rule below, not the length.
     */
    public static final int LONG = 12;
    /** Short enough to also get exact edit-1 variants, not only the deletion index. */
    public static final int SHORT = 5;
    /** Shorter than this and a token is left alone: at two letters every neighbour is a real word. */
    public static final int MIN = 3;
    /** How many candidate sentences are scored in full. */
    public static final int TOP = 3;
    /**
     * A rewrite needs a common replacement, not merely a nearer word: this many corpus hits at least. It is the
     * bar that stops the engine editing a sentence he said correctly.
     */
    public static final int MIN_REWRITE_COUNT = 50;
    /**
     * And a real gain in the whole sentence, in nats, over leaving the token exactly as it was heard. Small gains
     * are noise from a small corpus; a rewrite has to earn its place.
     */
    public static final double MIN_GAIN = 2.0;

    private final String[] words;
    private final int[] counts;
    private final Map<String, Integer> hot;
    private final Map<String, List<String>> index;
    private final String[] bigramKeys;
    private final int[] bigramCounts;
    private final char[] alphabet;

    public DeviceWords device = null;

    private int lastCandidates = 0;

    /**
     * The last token the engine refused to touch because it was critical, with the reason. The caller writes it
     * into the stage record, so a name that came through untouched reads as protected rather than as missed.
     */
    private String protectedNow = "";

    public String lastProtected() { return protectedNow; }

    private TextEngine(String[] words, int[] counts, Map<String, Integer> hot,
                       Map<String, List<String>> index, String[] bigramKeys, int[] bigramCounts, char[] alphabet) {
        this.words = words;
        this.counts = counts;
        this.hot = hot;
        this.index = index;
        this.bigramKeys = bigramKeys;
        this.bigramCounts = bigramCounts;
        this.alphabet = alphabet;
    }

    public static TextEngine load(String wordsPath, String bigramPath, String hotPath, String hotIndexPath)
            throws IOException {
        List<String> wl = new ArrayList<String>();
        List<Integer> cl = new ArrayList<Integer>();
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(wordsPath), StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() == 0) continue;
                int tab = line.lastIndexOf('\t');
                if (tab <= 0) continue;
                try {
                    wl.add(line.substring(0, tab));
                    cl.add(Integer.valueOf(Integer.parseInt(line.substring(tab + 1).trim())));
                } catch (NumberFormatException ignored) { }
            }
        } finally { r.close(); }
        String[] words = wl.toArray(new String[0]);
        int[] counts = new int[words.length];
        for (int i = 0; i < counts.length; i++) counts[i] = cl.get(i).intValue();

        Map<String, Integer> hot = new HashMap<String, Integer>();
        Set<Character> letters = new HashSet<Character>();
        r = new BufferedReader(new InputStreamReader(new FileInputStream(hotPath), StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() == 0) continue;
                int tab = line.lastIndexOf('\t');
                if (tab <= 0) continue;
                String w = line.substring(0, tab);
                try { hot.put(w, Integer.valueOf(Integer.parseInt(line.substring(tab + 1).trim()))); }
                catch (NumberFormatException ignored) { continue; }
                for (int i = 0; i < w.length(); i++) letters.add(Character.valueOf(w.charAt(i)));
            }
        } finally { r.close(); }

        Map<String, List<String>> index = new HashMap<String, List<String>>();
        r = new BufferedReader(new InputStreamReader(new FileInputStream(hotIndexPath), StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() == 0) continue;
                int tab = line.lastIndexOf('\t');
                if (tab <= 0) continue;
                String key = line.substring(0, tab);
                List<String> l = index.get(key);
                if (l == null) { l = new ArrayList<String>(2); index.put(key, l); }
                l.add(line.substring(tab + 1));
            }
        } finally { r.close(); }

        // the bigrams as a sorted key table: binary search instead of a hash map, which is less memory and a
        // shorter load on a phone with 3 GB of it
        List<String> bk = new ArrayList<String>();
        List<Integer> bc = new ArrayList<Integer>();
        r = new BufferedReader(new InputStreamReader(new FileInputStream(bigramPath), StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() == 0 || line.charAt(0) == '#') continue;
                int tab = line.lastIndexOf('\t');
                if (tab <= 0) continue;
                String k = line.substring(0, tab);
                try { bk.add(k); bc.add(Integer.valueOf(Integer.parseInt(line.substring(tab + 1).trim()))); }
                catch (NumberFormatException ignored) { }
            }
        } finally { r.close(); }
        String[] bigramKeys = bk.toArray(new String[0]);
        int[] bigramCounts = new int[bigramKeys.length];
        for (int i = 0; i < bigramCounts.length; i++) bigramCounts[i] = bc.get(i).intValue();

        char[] alpha = new char[letters.size()];
        int k = 0;
        for (Character c : letters) alpha[k++] = c.charValue();
        java.util.Arrays.sort(alpha);

        TextEngine e = new TextEngine(words, counts, hot, index, bigramKeys, bigramCounts, alpha);
        e.setAppWords(readAppWordsQuietly());
        return e;
    }

    public int wordCount() { return words.length; }
    public int hotCount() { return hot.size(); }
    public int indexKeys() { return index.size(); }
    public int lastCandidates() { return lastCandidates; }

    /** How often the full lexicon knows this word, 0 when it does not. The only thing the long tail is for. */
    public int count(String w) {
        if (w == null) return 0;
        String n = IngobiaModel.norm(w).trim();
        int lo = 0, hi = words.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int c = words[mid].compareTo(n);
            if (c == 0) return counts[mid];
            if (c < 0) lo = mid + 1; else hi = mid - 1;
        }
        return 0;
    }

    private int bigram(String a, String b) {
        if (a == null || b == null) return 0;
        String key = a + " " + b;
        int lo = 0, hi = bigramKeys.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int c = bigramKeys[mid].compareTo(key);
            if (c == 0) return bigramCounts[mid];
            if (c < 0) lo = mid + 1; else hi = mid - 1;
        }
        return 0;
    }

    public String correct(String sentence) {
        // The mark at the end of a sentence is part of what he said, not noise. The trainer's normalisation drops
        // it (and must: the model's feature hashes were built on that form), so it is lifted here and put back on
        // the way out. Two things follow, both measured: a question stays a question, and a mark glued to the last
        // word no longer makes that word unknown, which is what turned «جاي؟» into «جاي».
        String mark = trailingMark(sentence);
        String body = mark.length() == 0 ? sentence
                : sentence.substring(0, sentence.length() - mark.length());
        String n = IngobiaModel.norm(body);
        if (n.length() == 0) return mark;
        // He gets his own spelling back for every word the engine did not repair. The tables are keyed on the
        // normalised form (ة folded to ه, for one), so a sentence with a single repaired token used to come back
        // entirely normalised: «بكرة» was written «بكره» because something else in the sentence moved. And a token
        // that normalisation turns into more than one word is not a word at all — «19:54» becomes «19 54» — so it
        // is carried through untouched instead of being looked up: a time he said is data, not spelling.
        String[] own = body.trim().length() == 0 ? new String[0] : body.trim().split("\\s+");
        List<String> tokList = new ArrayList<String>(own.length);
        List<String> ownList = new ArrayList<String>(own.length);
        List<Boolean> opaque = new ArrayList<Boolean>(own.length);
        for (int i = 0; i < own.length; i++) {
            String t = IngobiaModel.norm(own[i]);
            if (t.length() == 0) continue;                  // punctuation only; the mark is handled above
            boolean notOneWord = t.indexOf(' ') > 0;
            // a name the recogniser split in two is rejoined when the join is one of his own words
            if (!notOneWord && device != null && i + 1 < own.length) {
                String next = IngobiaModel.norm(own[i + 1]);
                if (next.length() > 0 && next.indexOf(' ') < 0 && device.match(t + next) != null) {
                    tokList.add(t + next);
                    ownList.add(own[i] + " " + own[i + 1]);
                    opaque.add(Boolean.FALSE);
                    i++;
                    continue;
                }
            }
            tokList.add(t);
            ownList.add(own[i]);
            opaque.add(Boolean.valueOf(notOneWord));
        }
        String[] tok = tokList.toArray(new String[0]);
        List<String> out = new ArrayList<String>(tok.length);
        boolean changed = false;
        lastCandidates = 0;
        protectedNow = "";
        for (int i = 0; i < tok.length; i++) {
            String t = tok[i];
            String said = ownList.get(i);
            if (opaque.get(i).booleanValue()) { out.add(said); changed = true; continue; }
            if (device != null) {
                String ownName = device.match(t);
                if (ownName != null) { out.add(ownName); changed = true; continue; }
            }
            // a word the corpus knows is left exactly as it was heard, unless the corpus only knows it because
            // its own damage put it there (see Untrusted): then the repair path below gets its turn
            // a word the corpus has ever seen is a word somebody says, and the corpus is small enough that its
            // rare words are his everyday ones («فاضل» twice, «بيحمل» twice). The one exception is a token whose
            // count is the damage itself, which is exactly what the curated list names (see Untrusted)
            if (count(t) > 0 && !Untrusted.has(t)) { out.add(said); continue; }
            // an affixed form of a word it knows is a word he said, not a mishearing: recognition, no rewrite
            if (affixed(t)) { out.add(said); continue; }
            // critical tokens are never touched: the name is who gets called, the number is who gets dialled, the
            // negation is whether it happens, the recipient is where it goes
            String why = Protect.why(tok, i, device);
            if (why.length() > 0) { protectedNow = t + ":" + why; out.add(said); continue; }
            // a word the hot tier can repair is repaired first: that is the common mishearing, and it must not be
            // displaced by a join or a split that happens to be legal
            if (t.length() <= LONG && t.length() >= MIN) {
                List<String> cands = candidates(t);
                if (!cands.isEmpty()) {
                    String fixed = pick(tok, i, cands);
                    if (fixed != null && !fixed.equals(t)) { out.add(fixed); changed = true; continue; }
                }
            }
            // then the shapes no 1-to-1 replacement can ever repair: a recogniser drops and adds spaces, and the
            // joined form of "open WhatsApp" is exactly what his speech arrives as
            String joined = joinWithNext(tok, i);
            if (joined != null) { out.add(joined); i++; changed = true; continue; }
            String[] split = splitToken(t);
            if (split != null) { out.add(split[0]); out.add(split[1]); changed = true; continue; }
            out.add(said);
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < out.size(); i++) { if (i > 0) b.append(' '); b.append(out.get(i)); }
        // if the engine changed nothing, he gets his sentence back exactly as it arrived
        return (changed ? b.toString() : body) + mark;
    }

    /** The sentence-final punctuation, as one string: «؟», «?», «!», «.» and a run of them. */
    static String trailingMark(String sentence) {
        if (sentence == null) return "";
        int end = sentence.length();
        int at = end;
        while (at > 0) {
            char c = sentence.charAt(at - 1);
            if (c == '?' || c == '\u061F' || c == '!' || c == '.' || c == '\u061B' || c == '\u060C'
                    || c == '\u2026') { at--; continue; }
            break;
        }
        return at == end ? "" : sentence.substring(at, end);
    }

    /** Candidates come from the hot tier only, and every one of them is checked against the full lexicon. */
    private List<String> candidates(String t) {
        Set<String> c = new LinkedHashSet<String>();
        List<String> a = index.get(t);
        if (a != null) c.addAll(a);
        for (String d : deletes(t)) {
            List<String> b = index.get(d);
            if (b != null) c.addAll(b);
            // and the delete itself, when it is a word of the hot tier. The index maps a delete-key to the words
            // it came from, so a word is never found through its own delete: «اللمنبه» lost a doubled letter and
            // became «المنبه», and that candidate was never generated for any token longer than five letters.
            // Measured on the second held-out set, 15 December: 128 of 148 one-letter sentences were left alone.
            // except for a token the curated list already names as corpus damage: those have a two-edit target
            // («واتسب» is «واتساب»), and a one-edit truncation («واتس») must not take their place
            if (!Untrusted.has(t) && hot.containsKey(d) && !pronounTail(t, d)) c.add(d);
        }
        if (t.length() <= SHORT) {
            for (String v : editOne(t)) if (hot.containsKey(v)) c.add(v);
        }
        // one edit for a long token, two for a short one: a long word bent by two letters is a different word
        // one edit, whatever the length. Two edits on a four- or five-letter word is how «اديهم» became «ناديه»
        // and «فاضل» became «فضلك»: at that length two letters is a different word, not a misspelling. The one
        // exception is a token the curated list already names as corpus damage: those are the shapes we know are
        // misspellings of a word we want back, and «واتسب» reaches «واتساب» only in two edits
        int max = Untrusted.has(t) && t.length() > 3 ? 2 : 1;
        List<String> out = new ArrayList<String>();
        for (String w : c) {
            if (w.length() < MIN) continue;    // never repair into a two-letter word: واص must not become وا
            if (Math.abs(w.length() - t.length()) > max) continue;
            if (dist(w, t, max) > max) continue;
            if (count(w) <= 0) continue;      // a real word, or nothing
            out.add(w);
        }
        // a token that is a strict prefix of a common word is far more often a word the recogniser cut short than
        // a different word: واتص is واتساب with the end missing, not واتس. Those go first, so they win the tie.
        for (String w : hot.keySet()) {
            if (w.length() <= t.length() + 1 || !w.startsWith(t)) continue;
            if (w.length() - t.length() > 2) continue;
            if (count(w) < 100) continue;
            if (!out.contains(w)) out.add(w);
        }
        lastCandidates = out.size();
        return out;
    }

    /**
     * True when the shorter word is the token with a pronoun or possessive on the end: «واتسابو» is «واتساب» said
     * with «و» at the end, not a doubled letter. Those words come through whole (HisSpellingTest holds it), and
     * only the doubled and dropped letters are the repair's business.
     */
    static boolean pronounTail(String t, String shorter) {
        if (t.length() != shorter.length() + 1) return false;
        if (!t.startsWith(shorter)) return false;
        char last = t.charAt(t.length() - 1);
        return last == 'و' || last == 'ه' || last == 'ي' || last == 'ك' || last == 'ة' || last == 'ا';
    }

    /** The top few by a cheap score, then the whole sentence scored properly. Deterministic on ties. */
    private String pick(String[] tok, int at, List<String> cands) {
        String prev = at > 0 ? tok[at - 1] : null;
        String next = at + 1 < tok.length ? tok[at + 1] : null;
        String[] best = new String[TOP];
        double[] bestScore = new double[TOP];
        int held = 0;
        for (int i = 0; i < cands.size(); i++) {
            String w = cands.get(i);
            double s = count(w) + 0.5 * bigram(prev, w) + 0.5 * bigram(w, next);
            // a word the token is a prefix of outranks the rest: it is the same word cut short, not a neighbour
            if (w.length() > tok[at].length() && w.startsWith(tok[at])) s += 1000000;
            int slot = -1;
            for (int k = 0; k < held; k++) {
                if (s > bestScore[k] || (s == bestScore[k] && w.compareTo(best[k]) < 0)) { slot = k; break; }
            }
            if (slot < 0) { if (held < TOP) slot = held++; else continue; }
            for (int k = Math.min(held - 1, TOP - 1); k > slot; k--) { best[k] = best[k - 1]; bestScore[k] = bestScore[k - 1]; }
            best[slot] = w;
            bestScore[slot] = s;
        }
        if (held == 0) return tok[at];
        double baseScore = sentenceScore(tok);      // the sentence exactly as it was heard
        String chosen = null;
        double chosenScore = Double.NEGATIVE_INFINITY;
        for (int k = 0; k < held; k++) {
            String[] trial = tok.clone();
            trial[at] = best[k];
            double s = sentenceScore(trial);
            if (chosen == null || s > chosenScore || (s == chosenScore && best[k].compareTo(chosen) < 0)) {
                chosen = best[k];
                chosenScore = s;
            }
        }
        // the bar: a common replacement, and a gain big enough to be evidence rather than noise
        if (chosen == null) return tok[at];
        // and never a spelling swap: حالة and حاله are the same word said the same way, and rewriting one into
        // the other changes what he sees without changing what he said
        if (fold(chosen).equals(fold(tok[at]))) return tok[at];
        // and never a change that needs grammar: a feminine form is not turned into its masculine, and the person
        // of the verb does not move, however much better the sentence scores afterwards (see Inflection)
        if (Inflection.refuses(tok[at], chosen)) return tok[at];
        if (count(chosen) < MIN_REWRITE_COUNT) return tok[at];
        // the gain bar is measured on counts the corpus supplies, so it cannot be trusted for a token whose count
        // is itself the damage (see Untrusted): for those, a common replacement is enough
        if (chosenScore - baseScore < MIN_GAIN && !Untrusted.has(tok[at])) return tok[at];
        return chosen;
    }

    private double sentenceScore(String[] tok) {
        double s = 0;
        for (int i = 0; i < tok.length; i++) {
            String w = tok[i];
            if (i == 0) {
                s += Math.log((count(w) + 0.1) / (words.length + 1.0));
                continue;
            }
            String prev = tok[i - 1];
            int c = bigram(prev, w);
            s += Math.log((c + 0.1) / (count(prev) + 1.0));
        }
        return s;
    }

    /** The orthographic variants that are the same word: ة/ه, أإآ/ا, ى/ي, ؤ/و, ئ/ي, and the tatweel. */
    static String fold(String w) {
        StringBuilder b = new StringBuilder(w.length());
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c == '\u0640') continue;
            if (c == '\u0629') c = '\u0647';
            else if (c == '\u0623' || c == '\u0625' || c == '\u0622' || c == '\u0671') c = '\u0627';
            else if (c == '\u0649') c = '\u064A';
            else if (c == '\u0624') c = '\u0648';
            else if (c == '\u0626') c = '\u064A';
            b.append(c);
        }
        return b.toString();
    }

    /** Bounded Damerau-Levenshtein (optimal string alignment): a swapped pair of letters is one edit, not two,
     * because that is what a recogniser does when it hears two letters in the wrong order. Stops as soon as the
     * answer is already worse than max.
     */
    static int dist(String a, String b, int max) {
        if (a.equals(b)) return 0;
        if (Math.abs(a.length() - b.length()) > max) return max + 1;
        int[] prev2 = null;
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            cur[0] = i;
            int best = cur[0];
            for (int j = 1; j <= b.length(); j++) {
                int v = Math.min(prev[j] + 1, Math.min(cur[j - 1] + 1,
                        prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1)));
                if (i > 1 && j > 1 && prev2 != null
                        && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    v = Math.min(v, prev2[j - 2] + 1);
                }
                cur[j] = v;
                if (v < best) best = v;
            }
            if (best > max) return max + 1;
            prev2 = prev;
            prev = cur;
        }
        return prev[b.length()];
    }

    /** Two tokens that are one word when run together: ال + صوت, وا + تس. Only when the join is a real word. */
    private String joinWithNext(String[] tok, int i) {
        if (i + 1 >= tok.length) return null;
        String a = tok[i], b = tok[i + 1];
        if (a.length() < 2 || b.length() < 2) return null;
        String both = a + b;
        if (count(both) >= 3) return both;
        return null;
    }

    /**
     * One token that is two words: افتحالواتساب. The boundary is chosen by what makes two real words, with the
     * Egyptian proclitics preferred when more than one split works, because ال and و are what get glued on.
     */
    private String[] splitToken(String t) {
        if (t.length() < 5) return null;
        // an app name is never a split candidate, and neither is a token one edit away from one: the app words
        // are the words he uses most and the ones the recogniser bends hardest, so «واتسابو» must not become
        // «واتس ابو» just because both halves clear the floor
        if (isAppWord(t)) return null;
        String bestLeft = null, bestRight = null;
        long best = -1;
        for (int i = 2; i <= t.length() - 2; i++) {
            String l = t.substring(0, i), r = t.substring(i);
            int cl = count(l), cr = count(r);
            // the floor is measured, not chosen: the worst damage cases are قريبه (قري 26, به 230) and تقولها
            // (تقول 25, ها 34), and مصروف (مصر 102, وف 21) is below both. The ceiling is a legitimate split that
            // must survive, الفاتوره at 44. So the window that refuses all of them and keeps it is 27 to 44.
            if (cl < SPLIT_FLOOR || cr < SPLIT_FLOOR) continue;
            // and never cut at a clitic: «بعتلها» is a verb with its preposition and pronoun, not «بعت» and a
            // separate «لها». The floor cannot see this, because «لها» is a common word in its own right
            if (clitic(r)) continue;
            long score = (long) cl * (long) cr;
            if (isProclitic(l)) score *= 4;      // ال، و، ف، ب، ل، ك، وال، بال are the ones that get glued on
            if (score > best) { best = score; bestLeft = l; bestRight = r; }
        }
        return bestLeft == null ? null : new String[]{bestLeft, bestRight};
    }

    /** The app words, and every one-edit form of them: a name is not a word to be taken apart. */
    static java.util.Set<String> APP_WORDS = new java.util.HashSet<String>();
    static java.util.Set<String> APP_NEAR = new java.util.HashSet<String>();

    /** Load the app names the app already knows, so the splitter leaves them alone. */
    /**
     * How many near-name spellings the engine keeps. The list is bounded on purpose: {@link #editOne} makes about
     * eighty strings for every letter of every name, so a table that grows past a few thousand names used to grow this
     * set past what the phone's heap holds - measured on 17 December, when the app list was widened and the whole
     * path died with `OutOfMemoryError: Java heap space` inside this method, before a single sentence was read.
     */
    static final int NEAR_CAP = 200000;

    public void setAppWords(java.util.Collection<String> words) {
        APP_WORDS = new java.util.HashSet<String>();
        APP_NEAR = new java.util.HashSet<String>();
        if (words == null) return;
        for (String w : words) {
            if (w == null) continue;
            String f = fold(w.trim());
            if (f.length() < 3) continue;
            APP_WORDS.add(f);
            if (APP_NEAR.size() >= NEAR_CAP) break;
            for (String v : deletes(f)) APP_NEAR.add(v);
            for (String v : editOne(f)) APP_NEAR.add(v);
        }
    }

    /** How many near-name spellings are held, for the test that keeps the list from growing without a ceiling. */
    public static int nearSize() { return APP_NEAR == null ? 0 : APP_NEAR.size(); }

    /** Best effort for the tests and the phone: assets/apps.tsv carries the Arabic names and their variants. */
    static java.util.List<String> readAppWordsQuietly() {
        java.io.File f = new java.io.File("assets/apps.tsv");
        if (!f.isFile()) return new ArrayList<String>();
        java.util.List<String> words = new ArrayList<String>();
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(f), java.nio.charset.StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.length() == 0 || line.charAt(0) == '#') continue;
                    String[] c = line.split("\t");
                    if (c.length > 1 && c[1].trim().length() > 0) words.add(c[1].trim());
                    if (c.length > 5 && c[5].trim().length() > 0) words.add(c[5].trim());
                }
            } finally { r.close(); }
        } catch (java.io.IOException ignored) { return words; }
        return words;
    }

    boolean isAppWord(String t) {
        String f = fold(t);
        if (APP_WORDS.contains(f) || APP_NEAR.contains(f)) return true;
        return false;
    }

    static boolean isProclitic(String w) {
        return w.equals("ال") || w.equals("و") || w.equals("ف") || w.equals("ب") || w.equals("ل")
                || w.equals("ك") || w.equals("وال") || w.equals("بال") || w.equals("فال")
                || w.equals("لل") || w.equals("ول");
    }

    /** The clitics and pronouns that get glued onto an Egyptian word, so an affixed form is still recognisable. */
    static final String[] PREFIX = {"بي", "وال", "بال", "كال", "فال", "ال", "لل", "ه", "و", "ف", "ب", "ل", "ك"};
    static final String[] SUFFIX = {"هم", "هن", "ها", "كم", "كن", "نا", "ات", "توا", "تم", "تو", "وا",
            "ه", "ك", "ي", "ت"};

    /**
     * The pronouns that attach to a verb or a noun, alone or behind a preposition: «بعتلها» is «بعت» + «لها»,
     * «شوفتها» is «شوفت» + «ها», «عليها» is a preposition with its pronoun. A clitic is bound morphology: it is
     * not a word he said on its own, so nothing may cut it off. Only the three-letter and longer forms are listed,
     * because a two-letter right half never clears the split floor and the two-letter ones are already in SUFFIX.
     */
    static final String[] PRONOUN = {"لها", "لهم", "لهن", "لكم", "لكن", "لنا", "ليه", "ليها", "ليهم",
            "بيه", "بيها", "بيهم", "منه", "منها", "منهم", "عنه", "عنها", "عنهم", "فيه", "فيها", "فيهم",
            "عليه", "عليها", "عليهم"};

    /** Everything that can be glued to the end of a word he says: the person endings and the pronouns. */
    static final String[] CLITIC = clitics();

    private static String[] clitics() {
        String[] all = new String[SUFFIX.length + PRONOUN.length];
        System.arraycopy(SUFFIX, 0, all, 0, SUFFIX.length);
        System.arraycopy(PRONOUN, 0, all, SUFFIX.length, PRONOUN.length);
        return all;
    }

    /** True when this token is a clitic on its own, so it cannot be one half of a split. */
    static boolean clitic(String t) {
        if (t == null) return false;
        for (int i = 0; i < CLITIC.length; i++) if (CLITIC[i].equals(t)) return true;
        return false;
    }

    /**
     * How common the stem of an affixed word has to be before the affix reading is trusted. 40 rather than 50
     * because «اتص» is 39 and «تساب» is 8: at 40 «هدخل» is recognised as a word wearing its future ه, while
     * «واتص» still repairs into «واتساب». 26 would also fix «داخلي» but it makes «اتص» a stem and takes his own
     * misspelling out of reach, and at 20 his examples drop to 6 of 8.
     */
    static final int AFFIX_STEM = 40;

    /**
     * A token the corpus does not have as written but does have as a stem: بالواتساب is واتساب with two clitics
     * on it, and the engine has no business treating it as a mishearing. Recognition only; nothing is rewritten.
     */
    boolean affixed(String t) {
        if (t == null || t.length() < 4) return false;
        for (int p = 0; p < PREFIX.length; p++) {
            if (!t.startsWith(PREFIX[p]) || t.length() - PREFIX[p].length() < 3) continue;
            String rest = t.substring(PREFIX[p].length());
            if (count(rest) >= AFFIX_STEM) return true;
            for (int s = 0; s < CLITIC.length; s++) {
                if (!rest.endsWith(CLITIC[s]) || rest.length() - CLITIC[s].length() < 3) continue;
                if (count(rest.substring(0, rest.length() - CLITIC[s].length())) >= AFFIX_STEM) return true;
            }
        }
        // A suffix with no prefix in front of it is the commonest shape of all in his speech: شوفت, عرفت, عملت.
        // The loop above only ever looked at a suffix when a prefix had matched, so none of those was recognised
        // and every one of them was repaired to its bare stem.
        for (int s = 0; s < CLITIC.length; s++) {
            if (!t.endsWith(CLITIC[s]) || t.length() - CLITIC[s].length() < 3) continue;
            if (count(t.substring(0, t.length() - CLITIC[s].length())) >= AFFIX_STEM) return true;
        }
        return false;
    }

    private Set<String> deletes(String w) {
        Set<String> s = new HashSet<String>();
        for (int i = 0; i < w.length(); i++) s.add(w.substring(0, i) + w.substring(i + 1));
        return s;
    }

    /** Exact edit-1: every deletion, transposition, substitution and insertion. Short tokens only. */
    private Set<String> editOne(String w) {
        Set<String> s = new HashSet<String>();
        for (int i = 0; i < w.length(); i++) {
            s.add(w.substring(0, i) + w.substring(i + 1));
            if (i + 1 < w.length()) {
                s.add(w.substring(0, i) + w.charAt(i + 1) + w.charAt(i) + w.substring(i + 2));
            }
            for (int k = 0; k < alphabet.length; k++) {
                if (alphabet[k] == w.charAt(i)) continue;
                s.add(w.substring(0, i) + alphabet[k] + w.substring(i + 1));
            }
        }
        for (int i = 0; i <= w.length(); i++) {
            for (int k = 0; k < alphabet.length; k++) {
                s.add(w.substring(0, i) + alphabet[k] + w.substring(i));
            }
        }
        return s;
    }
}
