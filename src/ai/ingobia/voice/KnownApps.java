package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

/**
 * Whether what he said after «شوف» is an app or a subject.
 *
 * <p>Ahmed's correction, 15 December: «شوف الواتساب» means open WhatsApp - he said the opposite earlier and corrected
 * himself. So «شوف» plus an app name opens it, and «شوف» plus a subject is a search. Telling the two apart needs the
 * app list, and this is the pure one: the same assets/apps.tsv the phone ships, every name and every variant of it.
 *
 * <p>Pure, so the decision is measured on a computer without a device.
 */
public final class KnownApps {

    private static Set<String> names;
    /** a name with the long vowels taken out -> the one name that owns that shape, built at load */
    private static java.util.Map<String, String> foldedMap;
    /** the first word of a two-word name -> the one app that owns it, built at load («سناب» is «سناب شات») */
    private static java.util.Map<String, String> firstWordMap;
    /** One name per app, the name the list itself gives it: what a mangled name is corrected to. */
    private static java.util.List<String> canon;
    /** Every name and variant -> the package the list gives it. Empty for a name the list has no id for. */
    private static java.util.Map<String, String> pkgOfName;

    private KnownApps() { }

    /** Load the shipped app list. Called once; later calls keep the first answer. */
    public static synchronized void load(String path) throws IOException {
        if (names != null) return;
        load(new FileInputStream(path));
    }

    /** Load from an open stream, for the tests. */
    public static synchronized void load(InputStream in) throws IOException {
        Set<String> set = new HashSet<String>();
        java.util.Map<String, String> pkgOf = new java.util.HashMap<String, String>();
        java.util.LinkedHashSet<String> one = new java.util.LinkedHashSet<String>();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        String line;
        while ((line = r.readLine()) != null) {
            if (line.length() == 0 || line.charAt(0) == '#') continue;
            String[] cells = line.split("\t");
            if (cells.length < 5) continue;
            // the seed's package, corrected where the hand tables say it is wrong (AppPkg.SEED_FIX): the corpus is
            // frozen and the generator picks names by package, so the correction lives in the resolver, not the file
            String pkg = AppPkg.corrected(ScreenNames.trimSpace(cells[1]), cells[0].trim());
            for (int i = 1; i < cells.length; i++) {
                String w = key(cells[i]);
                if (w.length() > 0) { set.add(w); if (!pkgOf.containsKey(w)) pkgOf.put(w, pkg); }
            }
            // the app's own name is the second column; the rest are the variants he says it by
            String own = ScreenNames.trimSpace(cells[1]);
            if (key(own).length() > 0) one.add(own);
        }
        r.close();
        names = set;
        pkgOfName = pkgOf;
        canon = new java.util.ArrayList<String>(one);
        // he says «بينتريست» and the table writes «بينترست»: the long vowels are the same name, kept only when one
        // name owns the shape so a fold can never choose between two apps (19 December)
        java.util.Map<String, String> fold = new java.util.HashMap<String, String>();
        java.util.Set<String> blocked = new java.util.HashSet<String>();
        for (String w : set) {
            String b = folded(w);
            if (b.length() < 3) continue;
            if (blocked.contains(b)) continue;
            String old = fold.get(b);
            if (old == null) { fold.put(b, w); continue; }
            // several spellings of one app are not an ambiguity: «بنترست» and «بانترست» are both Pinterest, and
            // only two different apps sharing a shape make the fold answer nothing (19 December)
            String p1 = pkgOf.get(old), p2 = pkgOf.get(w);
            if (p1 != null && p1.length() > 0 && p1.equals(p2)) continue;
            fold.remove(b);
            blocked.add(b);
        }
        foldedMap = fold;
        // «سناب» for «سناب شات»: he says the first word of a two-word name on its own. Only when one app owns that
        // first word, so «جوجل» (which starts كروم ودرايف وماب) opens nothing (measured 19 December)
        java.util.Map<String, String> firsts = new java.util.HashMap<String, String>();
        java.util.Set<String> blockedFirst = new java.util.HashSet<String>();
        for (String w : set) {
            String[] tok = w.split("\\s+");
            if (tok.length < 2 || tok[0].length() < 4) continue;
            String f = tok[0];
            if (blockedFirst.contains(f)) continue;
            String old = firsts.get(f);
            if (old == null) { firsts.put(f, w); continue; }
            // several spellings of one app are not an ambiguity, the same rule as the fold
            String pa = pkgOf.get(old), pb = pkgOf.get(w);
            if (pa != null && pa.length() > 0 && pa.equals(pb)) continue;
            firsts.remove(f);
            blockedFirst.add(f);
        }
        firstWordMap = firsts;
    }

    /** A name with its long vowels taken out: «بينتريست» and «بينترست» are the same name to a listener. */
    public static String folded(String w) {
        StringBuilder b = new StringBuilder(w.length());
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c == '\u0627' || c == '\u0648' || c == '\u064A') continue;
            b.append(c);
        }
        return b.toString();
    }

    /** Whether the shipped list is loaded. Before it is, nothing may be called a subject either. */
    public static synchronized boolean loaded() { return names != null; }

    /**
     * Whether the whole sentence is one app name, exactly - no prefix of it and no near name.
     *
     * <p>{@link #names} answers a prefix on purpose (the recogniser hands back the rest of the sentence with the
     * name), and that made «1 على 8» an app name because its first word matched. A bare name is a whole
     * sentence, so this asks the whole sentence.
     */
    public static boolean exact(String said) {
        if (names == null) return false;
        String w = key(said);
        if (w.length() == 0) return false;
        if (names.contains(w)) return true;
        if (foldedMap != null && foldedMap.containsKey(folded(w))) return true;
        // «جوجل كروم»: the maker's name in front of the app's own name, the same rule the app already applies to a
        // name inside a request (AppNames) - said on its own it asked what to open (measured 19 December)
        String[] maker = {"جوجل", "google", "فيسبوك", "فيس بوك", "مايكروسوفت", "ابل", "apple"};
        for (int i = 0; i < maker.length; i++) {
            String m = key(maker[i]);
            if (!w.startsWith(m + " ") || w.length() <= m.length() + 2) continue;
            String rest = w.substring(m.length()).trim();
            if (names.contains(rest)) return true;
            if (foldedMap != null && foldedMap.containsKey(folded(rest))) return true;
        }
        if (firstWordMap != null && firstWordMap.containsKey(w)) return true;
        return false;
    }

    /**
     * The package the shipped list gives this name, or "" when the list has no id for it (a name it keeps until a
     * device confirms one) and when the list is not loaded.
     *
     * <p>One table for names (main, 26 December: the app names table must reach the program or the sections row).
     * The phone resolved «افتح يوتيوب ميت» through AppTable's fifteen hand-written names while the shipped list had
     * eighty-four, so a name the list knew and the hand list did not answered «مش لاقيها» on the phone and OPEN in
     * the mirror - a mirror that lies, and a name he says that the app does not know. The registry is the table now;
     * AppTable stays as the fallback for the handful the registry has no id for.
     */
    public static synchronized String pkg(String said) {
        if (pkgOfName == null) return "";
        String w = key(said);
        if (w.length() == 0) return "";
        String p = pkgOfName.get(w);
        if (p != null && p.length() > 0) return p;
        // the folded shape, the same rule exact() uses: «بينتريست» and «بينترست» are one name
        if (foldedMap != null) {
            String hit = foldedMap.get(folded(w));
            if (hit != null) {
                String fp = pkgOfName.get(hit);
                if (fp != null && fp.length() > 0) return fp;
            }
        }
        return "";
    }

    /** Whether this word or phrase is one of the app names he says. False until the list is loaded: no guessing. */
    public static boolean names(String said) {
        if (names == null) return false;
        String w = key(said);
        if (w.length() == 0) return false;
        if (names.contains(w)) return true;
        String[] tok = w.split("\\s+");
        for (int n = Math.min(3, tok.length); n >= 1; n--) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) { if (i > 0) sb.append(' '); sb.append(tok[i]); }
            if (names.contains(sb.toString())) return true;
        }
        return false;
    }

    /**
     * The app name that starts at this word and runs up to three words, in the words he said, or "".
     *
     * <p>FOUND 25 December, sweeping the app axis: the app was looked for one word at a time in one place (Signal) and
     * three words at a time in another (Needs), so «تشغل يوتيوب» opened YouTube and «تشغل تيك توك» answered «مش لاقي
     * برنامج اسمه «تشغل تيك توك»» - the same verb, and the length of the name decided the answer. The window rule is
     * one rule, so it lives here and every place that looks for a name in a sentence uses it.
     */
    public static String namedFrom(String[] words, int from) {
        if (words == null || from < 0 || from >= words.length) return "";
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < 3 && from + k < words.length; k++) {
            if (k > 0) b.append(' ');
            b.append(words[from + k]);
            if (names(b.toString())) return b.toString();
        }
        return "";
    }

    /**
     * The name of the shipped app this word is one or two letters away from, or "" when nothing is that close, when
     * two apps are equally close, or when the word is too short to be a mangled name.
     *
     * <p>The recogniser mangles a name it has never heard - «الدديسكورد»، «الدسكورد»، «الديسوكرد» - and the app then
     * searched the web for a name it ships. The answer is the app's own name, so what comes back is a name the list
     * itself recognises, and it is compared against one name per app so the variants of the same app cannot tie with
     * each other. The caller must also know the word is not one of his own words: distance alone said «أخبار» was one
     * letter from an app name.
     */
    public static String close(String said) {
        if (names == null || canon == null) return "";
        String w = key(said);
        if (w.length() == 0) return "";
        String[] tok = w.split("\\s+");
        if (tok.length == 0) return "";
        String word = tok[0];
        if (word.length() < 5) return "";
        String bare = word.startsWith("ال") && word.length() > 5 ? word.substring(2) : word;
        String best = "";
        int bestD = 3, ties = 0;
        // one app can have the same name under two packages (فيسبوك is the app and the messenger), and counting the
        // same name twice made every such name a tie - so «محتاج أشوف الفييسبوك» searched the web for a mangled name
        // instead of opening the app it is one letter away from (17 December)
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (int i = 0; i < canon.size(); i++) {
            String own = canon.get(i);
            String n = key(own);
            if (n.length() < 4) continue;
            if (!seen.add(n)) continue;
            String nb = n.startsWith("ال") && n.length() > 5 ? n.substring(2) : n;
            int d = Math.min(dist(word, nb), dist(bare, nb));
            // a letter that slipped inside the article itself defeats the stripping above: «ارلماسنجر» is
            // «الماسنجر» with one letter inserted, and against the name without its article it is three letters
            // away, so «محتاج أشوف ارلماسنجر» searched the web for the word instead of opening the app (found 21
            // December on a fifth held-out seed, the one wrong row of its 644). The name with its article is the
            // other shape the heard word can be one fault from, and it is the only shape added here.
            d = Math.min(d, dist(word, "ال" + nb));
            // «الحساب» is not «الحاسبة» and «التلاجات» is not «التلاجة»: a word that differs in its last letter,
            // or that is the plural of the name, is a different word, and opening it is a guess (17 December:
            // «افتح الحساب» opened the calculator and «افتح التلاجات» opened the fridge app)
            if (d <= 2 && (differsAtEnd(bare, nb) || isPluralOf(word, nb))) continue;
            if (d < bestD) { bestD = d; best = own; ties = 0; }
            else if (d == bestD) ties++;
        }
        if (bestD > 2 || ties > 0) return "";
        return best;
    }

    /**
     * The whole phrase, not its first word: «واستاب بزنس» is two words and one app, and {@link #close} only ever looks
     * at the first word, so a name of two words could never be found that way (17 December: «محتاج أشوف واستاب بزنس»
     * searched the web for the business app).
     */
    public static String closeWhole(String said) {
        if (names == null || canon == null) return "";
        String w = key(said);
        if (w.length() < 4) return "";
        String bare = bare(w);
        String best = "";
        int bestD = 3, ties = 0;
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (int i = 0; i < canon.size(); i++) {
            String own = canon.get(i);
            String n = key(own);
            if (n.length() < 4) continue;
            if (!seen.add(n)) continue;
            if (n.indexOf(' ') < 0) continue;                 // a one-word name is close()'s business
            String nb = bare(n);
            int d = Math.min(dist(w, nb), dist(bare, nb));
            if (d <= 2 && (differsAtEnd(bare, nb) || isPluralOf(w, nb))) continue;
            if (d < bestD) { bestD = d; best = own; ties = 0; }
            else if (d == bestD) ties++;
        }
        if (bestD > 2 || ties > 0) return "";
        return best;
    }

    /**
     * The app name one or two letters away from this word, or "" when there is none or more than one at the best
     * distance.
     *
     * <p>This is the asking window, not the acting one: acting needs one fault (close()), and a question can be
     * asked about a word two faults away because asking costs him a word and guessing costs him the wrong app
     * (MAIN INSTRUCTION, 21 December, decision-1077). Two names at the same distance
     * is still not a question, it is a coin toss.
     */
    public static String nearWithin(String word, int max) {
        if (names == null || canon == null) return "";
        String w = key(word);
        if (w.length() < 4) return "";
        String best = "";
        int bestD = max + 1, ties = 0;
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (int i = 0; i < canon.size(); i++) {
            String own = canon.get(i);
            String n = key(own);
            if (n.length() < 4 || !seen.add(n)) continue;
            String nb = n.startsWith("ال") && n.length() > 5 ? n.substring(2) : n;
            // counted in faults, where a swap of two neighbours is one - the same count the corpus damages by
            int d = Math.min(Repair.faults(w, n), Math.min(Repair.faults(w, nb), Repair.faults(w, "ال" + nb)));
            if (d < bestD) { bestD = d; best = own; ties = 0; }
            else if (d == bestD) ties++;
        }
        if (bestD > max || ties > 0) return "";
        return best;
    }

    /** The same word except for its last letter: a noun, not a mangled name. */
    static boolean differsAtEnd(String a, String b) {
        if (a.length() != b.length() || a.length() < 4) return false;
        return a.charAt(a.length() - 1) != b.charAt(b.length() - 1)
                && a.substring(0, a.length() - 1).equals(b.substring(0, b.length() - 1));
    }

    /** The plural of the name, which is a class of things and not one of them. */
    static boolean isPluralOf(String word, String name) {
        return word.endsWith("ات") && !name.endsWith("ات") && word.startsWith(name.substring(0, Math.max(2, name.length() - 1)));
    }

    /**
     * The word is the name plus a grammatical ending, or the name is the word plus one: «الحساب» و«الحاسبة»,
     * «التلاجات» و«التلاجة». That is a noun about a class of things, not a mangled name, and opening it is a guess
     * (17 December: «افتح الحساب» opened the calculator and «افتح التلاجات» opened the fridge app).
     */
    public static boolean lookalike(String said) {
        if (names == null || canon == null) return false;
        String w = key(said);
        if (w.length() < 4) return false;
        for (int i = 0; i < canon.size(); i++) {
            String n = key(canon.get(i));
            if (n.length() < 4 || n.equals(w)) continue;
            if (endsOn(w, n) || endsOn(n, w) || pluralEnding(w, n) || pluralEnding(n, w)) return true;
        }
        return false;
    }

    /** The plural of the name: «التلاجات» is a class of things, and «التلاجة» is one of them. */
    public static boolean pluralEnding(String word, String name) {
        String w = key(word), n = key(name);
        if (!w.endsWith("ات") || n.length() < 4) return false;
        String stem = bare(w.substring(0, w.length() - 2));
        String base = bare(n);
        if (base.endsWith("ه") || base.endsWith("ة")) base = base.substring(0, base.length() - 1);
        return base.length() >= 3 && base.equals(stem);
    }

    static String bare(String s) {
        return s.startsWith("ال") && s.length() > 4 ? s.substring(2) : s;
    }

    /** One word is the other with a grammatical ending after it, and nothing else. */
    public static boolean endsOn(String longer, String shorter) {
        if (!longer.startsWith(shorter)) return false;
        String rest = longer.substring(shorter.length());
        return "ة".equals(rest) || "ه".equals(rest) || "ات".equals(rest) || "ين".equals(rest) || "ون".equals(rest);
    }

    /** How many letters have to change for one word to become the other. */
    public static int dist(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int v = Math.min(prev[j] + 1, cur[j - 1] + 1);
                v = Math.min(v, prev[j - 1] + cost);
                cur[j] = v;
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    static String key(String s) {
        if (s == null) return "";
        String n = NameSlot.norm(Normalize.of(s)).trim();
        return n.replaceAll("\\s+", " ");
    }

    /** Only for tests: forget the list. */
    /** Only for tests: forget the list. */
    public static synchronized void reset() { names = null; }
}
