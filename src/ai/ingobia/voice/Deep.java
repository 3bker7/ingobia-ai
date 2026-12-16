package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * Deep search: a request, a search, a result opened, its page read, one level further in, and an answer gathered
 * from what was actually read.
 *
 * <p>His requirement, 14 December 21:52: «البحث العميق هو اللي بيوصل بيه للمعلومة، مش أول نتيجة». So the loop is not
 * "search and return the first hit". It is: search, open, read, follow the page's own link that is closest to the
 * question, read again, and only then answer - and the answer is made of sentences that were on the pages, each one
 * with the page it came from.
 *
 * <p>What it must never do: invent a sentence. {@link Claim} holds the sentence and its source, and
 * {@link #answer} refuses to build anything when there are no claims - the app says it did not find it rather than
 * composing something that sounds like an answer. That is the same rule as everywhere else in this app: a missing
 * fact degrades to a sentence, never to a guess.
 *
 * <p>No key and no network at decision time: the search is a URL, the pages are read through the screen, and the
 * gathering is word work on text that was read.
 */
public final class Deep {

    private Deep() { }

    /** How many pages one deep search may read. Small on purpose: three pages that were read beat ten that were not. */
    public static final int MAX_PAGES = 3;

    /** How many sentences one answer may carry. */
    public static final int MAX_CLAIMS = 3;

    /** Fast: a conversation with a search assistant, read as a source. Deep: the pages themselves. */
    public static final String FAST = "سريع";
    public static final String DEEP = "عميق";

    /** Words that ask for an explanation rather than a page: they want a conversation, not a document. */
    static final String[] EXPLAIN = {"ليه", "ليش", "ازاي", "إزاي", "اشرح", "اشرحلي", "يعني ايه", "يعني إيه",
            "قارن", "الفرق", "رايك", "رأيك", "why", "how", "explain", "compare", "difference"};

    /**
     * Which mode this request wants, decided from the request itself.
     *
     * <p>His rule, 22:04: the app chooses between them by itself. The choice is not a coin: a question that asks for
     * an explanation, a comparison or a reason is a conversation, and a conversation is what the fast mode is; a
     * question that names a thing wants the pages that are about it, which is the deep mode.
     *
     * <p>And the deep mode can hand over: if it read its pages and found nothing to answer with, {@link #escalate}
     * says the fast mode is next. Falling forward to another source is honest; pretending the pages answered is not.
     */
    public static String mode(String goal) {
        if (goal == null) return DEEP;
        String g = Walker.norm(goal);
        for (int i = 0; i < EXPLAIN.length; i++) {
            String w = Walker.norm(EXPLAIN[i]);
            if (w.length() > 0 && WordMatch.has(g, w)) return FAST;
        }
        return DEEP;
    }

    /** Whether a deep read that found nothing should hand over to the fast mode. */
    public static boolean escalate(int claims) {
        return claims < 2;
    }

    /** The search page for a request. A URL, so nothing is posted and no form is filled. */
    public static String searchUrl(String goal) {
        String q = goal == null ? "" : goal.trim();
        try {
            return "https://ar.wikipedia.org/w/index.php?search=" + java.net.URLEncoder.encode(q, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    /** One sentence that was on a page, and the page it came from. */
    public static final class Claim {
        public final String sentence;
        public final String source;
        public Claim(String sentence, String source) {
            this.sentence = sentence == null ? "" : sentence.trim();
            this.source = source == null ? "" : source.trim();
        }
        public String json() { return sentence; }
    }

    /**
     * The sentences on this page that answer the request: a sentence counts when it carries a content word of the
     * request, and it is kept in reading order.
     *
     * <p>Word against word, never a fragment inside a word - «كام» is not a word of «تكامل» - and the sentence must
     * be long enough to say something: a menu item is not an answer.
     */
    public static List<Claim> claims(String pageText, String title, String goal) {
        List<Claim> out = new ArrayList<Claim>();
        if (pageText == null || goal == null) return out;
        // the page's markup never reaches a sentence he reads, whoever handed the text over
        pageText = Html.strip(pageText);
        String[] want = Walker.norm(goal).split(" ");
        // A sentence ends at a full stop or at the end of a line, and it has to look like one: the first computer run
        // answered with «ذكاء اصطناعي - ويكيبيديا» and then the page's own menu, because a run of chrome long enough
        // to pass a length test is not a sentence. Words and a full stop are what a sentence has.
        String[] sentences = pageText.split("(?<=[.!؟])[ \\t]*\\n?|\\n");
        for (int i = 0; i < sentences.length && out.size() < MAX_CLAIMS; i++) {
            String s = sentences[i].trim();
            if (s.length() < 40) continue;                    // a menu item is not a sentence
            if (s.split("\\s+").length < 6) continue;         // six words or it is a label, not a sentence
            if (!s.matches(".*[.!؟].*")) continue;            // and it has to end like writing, not like a list
            int hits = 0;
            for (int j = 0; j < want.length; j++) {
                String w = want[j];
                if (w.length() < 3 || Walker.isInstruction(w)) continue;
                if (WordMatch.has(s, w)) hits++;
            }
            if (hits == 0) continue;
            out.add(new Claim(shorten(s), title));
        }
        return out;
    }

    /**
     * The answer, from claims that were read.
     *
     * <p>Empty claims are not an empty answer: they are the sentence that says it did not find it. An answer is
     * always the sentences plus the pages they came from, because an answer without its source is the thing he
     * cannot check.
     */
    public static String answer(List<Claim> claims) {
        return answer(claims, MAX_ANSWER_CLAIMS);
    }

    /** The most sentences an answer may carry: five read out loud is an answer, fifteen is a lecture. */
    public static final int MAX_ANSWER_CLAIMS = 5;

    /** The same, with a ceiling on how many sentences he hears. */
    public static String answer(List<Claim> claims, int most) {
        if (claims == null || claims.isEmpty()) {
            return "دوّرت ومالقيتش حاجة أجاوب بيها — مش هألّف إجابة";
        }
        StringBuilder sb = new StringBuilder();
        List<String> sources = new ArrayList<String>();
        int n = Math.min(claims.size(), most <= 0 ? MAX_ANSWER_CLAIMS : most);
        for (int i = 0; i < n; i++) {
            Claim c = claims.get(i);
            if (i > 0) sb.append(' ');
            sb.append(c.sentence);
            if (c.source.length() > 0 && !sources.contains(c.source)) sources.add(c.source);
        }
        if (claims.size() > n) sb.append(" (وفي ").append(Records.arabic(claims.size() - n)).append(" جملة تانية من الصفحات)");
        sb.append(" (المصدر: ");
        for (int i = 0; i < sources.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(sources.get(i));
        }
        sb.append(')');
        return sb.toString();
    }

    /**
     * The answer of a walk: what the pages said, then the path it walked.
     *
     * <p>The walk used to answer with the page titles alone, which is a table of contents - he asked about
     * something and got a list of places instead of what they said (measured on the live web, 17 December:
     * 5 pages, 15 sentences read, and the answer named the titles only). The sentences come first, each with the
     * page it came from; the path follows, because the path is what he can check.
     */
    public static String walked(List<String> path, int pages, List<Claim> claims) {
        StringBuilder sb = new StringBuilder();
        boolean any = claims != null && !claims.isEmpty();
        // the count comes first: how far it got is the first thing he can check, then what it found
        sb.append("قريت ").append(Pages.count(pages));
        if (any) {
            sb.append(". ").append(answer(claims));
        } else {
            sb.append(" ومالقيتش فيهم حاجة أجاوب بيها");
        }
        if (path != null && !path.isEmpty()) {
            sb.append("\nالطريق: ");
            for (int i = 0; i < path.size(); i++) {
                if (i > 0) sb.append(" ← ");
                sb.append(path.get(i));
            }
        }
        return sb.toString();
    }

    /** The longest a sentence he hears may be: a paragraph read out loud is not an answer. */
    public static final int MAX_SENTENCE = 220;

    /** The sentence cut to what a person would say, at a full stop or a word, never mid-word. */
    static String shorten(String s) {
        String t = s == null ? "" : s.trim();
        if (t.length() <= MAX_SENTENCE) return t;
        String head = t.substring(0, MAX_SENTENCE);
        int stop = Math.max(head.lastIndexOf('.'), Math.max(head.lastIndexOf('؟'), head.lastIndexOf('!')));
        if (stop > 80) return head.substring(0, stop + 1);
        int space = head.lastIndexOf(' ');
        return (space > 80 ? head.substring(0, space) : head) + "…";
    }
}
