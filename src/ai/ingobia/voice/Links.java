package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the pages themselves said: two terms that appear on the same page are weakly related, and the relation
 * gets heavier every time it is seen again.
 *
 * <p>This exists because of a wall we hit and measured. Asked to read about «الذكاء الاصطناعي» on a page whose
 * links are «تعلم الآلة» and «الشبكات العصبية», the chooser found nothing, because the right link shares no word
 * with the request. A dictionary of synonyms would fix that page and lie about the next one, and adding the
 * missing word to a list hides the wall instead of crossing it. So the relation comes from the web it reads:
 * co-occurrence, with a count.
 *
 * <p>Three rules, and they are the reason this class has no method that decides anything:
 * <ol>
 *   <li>a relation is evidence with a count, never a fact. It ranks candidates; it never authorises an action,
 *       and it is never spoken as something known without its count;</li>
 *   <li>it must be able to say it does not know. Below {@link #MIN} a relation is too light to move on, and the
 *       answer stays «مش عارف أوصل الطلب ده بحاجة على الشاشة»;</li>
 *   <li>what was read on the web is a suggestion. A relation becomes confirmed only when a step that used it
 *       actually worked on his phone - his rule from 11 December, applied to what the app teaches itself.</li>
 * </ol>
 *
 * <p>Nothing here needs a key, a model or a network at decision time, and it grows every time it browses.
 */
public final class Links {

    /** Below this many sightings, a pair is too light to choose anything. One page is never evidence. */
    public static final int MIN = 2;

    /** How many terms a page contributes. Enough to relate what it is about, small enough to stay honest. */
    public static final int PER_PAGE = 40;

    private final Map<String, Integer> suggested = new HashMap<String, Integer>();
    private final Map<String, Integer> confirmed = new HashMap<String, Integer>();

    /** Terms that say nothing about what a page is about. They would make every pair heavy and mean nothing. */
    static final String[] EMPTY_WORDS = {"من", "في", "على", "علي", "عن", "الى", "إلى", "الي", "مع", "هو", "هي",
            "ده", "دي", "اللي", "هما", "انا", "انت", "احنا", "كانو",
            "او", "أو", "و", "ثم", "لكن", "كل", "بعض", "هذا", "هذه", "ذلك", "التي", "الذي", "ما", "لا", "ان",
            "أن", "إن", "قد", "كان", "كانت", "يكون", "the", "and", "for", "with", "that", "this", "from",
            "are", "was", "were", "not", "you", "his", "her", "they", "which", "what", "when", "how"};

    /** A page was read, with nothing to say about its structure. */
    public void learn(String pageText) {
        learn("", null, pageText);
    }

    /**
     * A page was read, and it says what it is about in its title and its headings.
     *
     * <p>The title and the headings are always counted, however long the page is. The body is capped, because a
     * page has thousands of words and most of them are furniture; taking the first forty of them can keep forty
     * words of navigation and drop the term that names the topic. The body says what the page mentions; the title
     * says what it is.
     *
     * <p>They are not weighted. A weight would let one page count as two, and one page must never be evidence.
     */
    public void learn(String title, List<String> headings, String body) {
        List<String> raw = new ArrayList<String>();
        List<String> terms = raw;
        addAll(terms, terms(title));
        if (headings != null) {
            for (int i = 0; i < headings.size(); i++) addAll(terms, terms(headings.get(i)));
        }
        int bodyRoom = Math.max(0, PER_PAGE - terms.size());
        List<String> rest = terms(body);
        for (int i = 0; i < rest.size() && i < bodyRoom; i++) addAll(terms, rest.subList(i, i + 1));
        // each term is paired as written and without its prefixes: «بيتعلم» has to be able to meet «تعلم»
        List<String> all = new ArrayList<String>();
        for (int i = 0; i < terms.size(); i++) addAll(all, forms(terms.get(i)));
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                add(suggested, key(all.get(i), all.get(j)), 1);
            }
        }
    }

    /** A step that used this relation actually worked on his phone. That is the only way it becomes confirmed. */
    public void worked(String a, String b) {
        // word level, the same shape the page contributed: a phrase that worked confirms the words it was made of
        List<String> x = terms(a);
        List<String> y = terms(b);
        for (int i = 0; i < x.size(); i++) {
            for (int j = 0; j < y.size(); j++) {
                add(confirmed, key(x.get(i), y.get(j)), 1);
            }
        }
    }

    /**
     * How heavy the relation is between two things said in words: the heaviest pair of their own terms.
     *
     * <p>Word level, because a page contributes words. «الذكاء الاصطناعي» is two terms, and what the page
     * recorded is that «الذكاء» and «تعلم» were on it together - so asking about the phrase has to reach the
     * words, or the count would always be zero.
     */
    public int count(String a, String b) {
        List<String> x = terms(a);
        List<String> y = terms(b);
        int best = 0;
        for (int i = 0; i < x.size(); i++) {
            for (int j = 0; j < y.size(); j++) {
                int c = pair(x.get(i), y.get(j));
                if (c > best) best = c;
            }
        }
        return best;
    }

    /** How many relations the store holds at all. Zero is a fact worth saying out loud, not a quiet nothing. */
    public int size() {
        int n = 0;
        for (Map.Entry<String, Integer> e : suggested.entrySet()) if (e.getValue() != null && e.getValue() > 0) n++;
        for (Map.Entry<String, Integer> e : confirmed.entrySet()) if (e.getValue() != null && e.getValue() > 0) n++;
        return n;
    }

    /** How many of those sightings were confirmed on his phone. */
    public int confirmedCount(String a, String b) {
        List<String> x = terms(a);
        List<String> y = terms(b);
        int best = 0;
        for (int i = 0; i < x.size(); i++) {
            for (int j = 0; j < y.size(); j++) {
                Integer n = confirmed.get(key(x.get(i), y.get(j)));
                if (n != null && n > best) best = n;
            }
        }
        return best;
    }

    int pair(String a, String b) {
        String k = key(a, b);
        Integer x = suggested.get(k);
        Integer y = confirmed.get(k);
        return (x == null ? 0 : x) + (y == null ? 0 : y);
    }

    /** Every term the store has seen beside this one, heaviest first. */
    public List<String> beside(String term) {
        List<String> mine = terms(term);
        List<String> out = new ArrayList<String>();
        if (mine.isEmpty()) return out;
        List<String> keys = new ArrayList<String>(suggested.keySet());
        for (int i = 0; i < confirmed.keySet().size(); i++) {
            String k = new ArrayList<String>(confirmed.keySet()).get(i);
            if (!keys.contains(k)) keys.add(k);
        }
        // heaviest first, and never a pair that is too light to move on
        java.util.Collections.sort(keys, new java.util.Comparator<String>() {
            public int compare(String a, String b) { return count(b) - count(a); }
        });
        for (int i = 0; i < keys.size(); i++) {
            String[] parts = keys.get(i).split("\\|");
            if (parts.length != 2) continue;
            if (mine.contains(parts[0]) && count(keys.get(i)) >= MIN && !out.contains(parts[1])) out.add(parts[1]);
            else if (mine.contains(parts[1]) && count(keys.get(i)) >= MIN && !out.contains(parts[0])) out.add(parts[0]);
        }
        return out;
    }

    private int count(String pairKey) {
        Integer x = suggested.get(pairKey);
        Integer y = confirmed.get(pairKey);
        return (x == null ? 0 : x) + (y == null ? 0 : y);
    }

    /**
     * How well a candidate answers a request, as a count.
     *
     * <p>Every content word of the request against every content word of the candidate; the heaviest pair is the
     * answer, because a page called «تعلم الآلة» is related to «الذكاء الاصطناعي» by one strong pair, not by the
     * average of many weak ones.
     */
    public int relate(String request, String candidate) {
        return match(request, candidate).count;
    }

    /** How two things were related, and on which words: the sentence a choice is explained with needs both. */
    public static final class Match {
        public final int count;
        public final String a;
        public final String b;
        /** True when the two words met through their stem and not as the same word written the same way. */
        public final boolean stemmed;
        Match(int count, String a, String b, boolean stemmed) {
            this.count = count;
            this.a = a == null ? "" : a;
            this.b = b == null ? "" : b;
            this.stemmed = stemmed;
        }
    }

    /** The heaviest pair of words between two things said, and how they met. */
    public Match match(String request, String candidate) {
        List<String> want = terms(request);
        List<String> have = terms(candidate);
        int best = 0;
        String ba = "", bb = "";
        boolean stemmed = false;
        for (int i = 0; i < want.size(); i++) {
            for (int j = 0; j < have.size(); j++) {
                int c = count(want.get(i), have.get(j));
                if (c > best) {
                    best = c;
                    ba = want.get(i);
                    bb = have.get(j);
                    // met as different words that share a root: «بيتعلم» reaching «تعلم»
                    stemmed = !ba.equals(bb) && stem(ba).equals(stem(bb));
                }
            }
        }
        return new Match(best, ba, bb, stemmed);
    }

    /** The sentence a stem match is spoken with: the two words, that they share a root, and the count. */
    public static String saysStem(String a, String b, int n) {
        return "«" + a + "» و«" + b + "» نفس الجذر، وشفتهم مع بعض في " + n + " صفحة";
    }

    /** The sentence a relation is spoken with: the count, never the claim alone. */
    public static String says(String a, String b, int n) {
        return "شفت «" + a + "» و«" + b + "» مع بعض في " + n + " صفحة";
    }

    /** What the store holds, in lines, so it can be kept between runs. */
    public List<String> toLines() {
        List<String> out = new ArrayList<String>();
        for (Map.Entry<String, Integer> e : suggested.entrySet()) out.add("s " + e.getKey() + " " + e.getValue());
        for (Map.Entry<String, Integer> e : confirmed.entrySet()) out.add("c " + e.getKey() + " " + e.getValue());
        return out;
    }

    /** Read back what {@link #toLines()} wrote. A damaged line is skipped and counted, not invented. */
    public int fromLines(List<String> lines) {
        if (lines == null) return 0;
        int bad = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line == null) { bad++; continue; }
            String[] parts = line.trim().split(" ");
            if (parts.length != 3) { bad++; continue; }
            int n;
            try { n = Integer.parseInt(parts[2]); } catch (RuntimeException e) { bad++; continue; }
            if (n <= 0) { bad++; continue; }
            if ("s".equals(parts[0])) add(suggested, parts[1], n);
            else if ("c".equals(parts[0])) add(confirmed, parts[1], n);
            else bad++;
        }
        return bad;
    }

    // ---- the words themselves ----

    /** The terms a piece of text is about: its words, minus the ones that say nothing, in order, no repeats. */
    public static List<String> terms(String text) {
        List<String> out = new ArrayList<String>();
        if (text == null) return out;
        String[] words = text.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}\\p{N}]+");
        for (int i = 0; i < words.length && out.size() < PER_PAGE; i++) {
            String w = norm(words[i]);
            if (w.length() < 3) continue;
            if (empty(w)) continue;
            if (!out.contains(w)) out.add(w);
        }
        return out;
    }

    static boolean empty(String w) {
        for (int i = 0; i < EMPTY_WORDS.length; i++) if (EMPTY_WORDS[i].equals(w)) return true;
        return false;
    }

    static String norm(String s) {
        if (s == null) return "";
        return NameSlot.norm(Normalize.of(s)).toLowerCase(java.util.Locale.ROOT).trim();
    }

    /** Prefixes that a word wears without changing what it means: «بيتعلم» and «تعلم» are one word. */
    static final char[] PREFIX = {'ب', 'ي', 'ت', 'ن', 'م', 'ا', 'و', 'ف', 'ل'};

    /**
     * The word without the prefixes it wears.
     *
     * <p>This exists because a replay on two real Arabic pages showed the wall: the request said «بيتعلم» and the
     * page said «تعلم», the store saw two different words, and 1301 relations could not connect them. Arabic puts
     * letters in front of a word; a store that cannot take them off only knows the words it happened to read.
     *
     * <p>Deliberately shallow: «ال», then up to two of ب ي ت ن م ا و ف ل while at least three letters remain. A real
     * stemmer would do more and could not be explained to him; this can.
     */
    static String stem(String w) {
        if (w == null) return "";
        String s = w;
        if (s.length() > 5 && s.startsWith("ال")) s = s.substring(2);
        for (int round = 0; round < 2; round++) {
            // only strip while four letters would remain: «بيتعلم» loses ب then ي and lands on «تعلم», and «تعلم»
            // keeps its ت - a stem that took it would make «تعلم» and «علم» the same word, which they are not
            if (s.length() < 5) break;
            char c = s.charAt(0);
            boolean strip = false;
            for (int i = 0; i < PREFIX.length; i++) if (PREFIX[i] == c) strip = true;
            if (!strip) break;
            s = s.substring(1);
        }
        return s;
    }

    /** A pair has one key whichever way round it is written, or the same sighting would count twice. */
    static String key(String a, String b) {
        String x = norm(a);
        String y = norm(b);
        return x.compareTo(y) <= 0 ? x + "|" + y : y + "|" + x;
    }

    static void addAll(List<String> into, List<String> more) {
        for (int i = 0; i < more.size(); i++) if (!into.contains(more.get(i))) into.add(more.get(i));
    }

    /** Both the word as written and the word without its prefixes, so either form can find the other. */
    static List<String> forms(String w) {
        List<String> out = new ArrayList<String>();
        if (w == null || w.length() == 0) return out;
        out.add(w);
        String s = stem(w);
        if (s.length() >= 3 && !s.equals(w)) out.add(s);
        return out;
    }

    static void add(Map<String, Integer> map, String k, int n) {
        Integer old = map.get(k);
        map.put(k, (old == null ? 0 : old) + n);
    }
}
