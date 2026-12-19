package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * A lookup: he asks a question, the app finds an answer, and it says it with its source. Nothing acts, so
 * nothing needs a confirmation - that is the whole difference between this and a plan, and it is kept in
 * the code by this class having no Action, no plan and no way to run anything.
 *
 * Two backends, one shape. Without a key: the Wikimedia Action API, free and permitted, one request at a
 * time. With a Tavily key: the extracted text of the first two results. Nothing here scrapes a search
 * engine's site, and no engine is asked to be read by a robot.
 */
public final class SearchAsk {

    public static final String WIKI = "WIKIMEDIA", TAVILY = "TAVILY";

    /** A real user agent that names the app and where to find it: Wikimedia asks for that and means it. */
    public static final String UA = "IngobiaAI/5.33 (Android; +https://3bker7.github.io/ingobia-ai/)";

    /** How much of an answer is spoken. Longer than this is a paragraph, and he asked a question. */
    public static final int SAY_CHARS = 240;

    private SearchAsk() { }

    /** With a key the richer backend answers; without one, the free one does. */
    public static String backend(boolean hasTavilyKey) {
        return hasTavilyKey ? TAVILY : WIKI;
    }

    /** The question words he actually uses. A sentence that starts with one is a question, not an order. */
    static final String[] QUESTION_STARTS = {"مين", "مين هو", "مين هي", "ايه", "إيه", "إيش", "امتى", "إمتى",
            "فين", "ليه", "كام", "هل", "ازاي", "إزاي", "عرفني", "قوللي عن", "ابحث عن", "دور عن", "ابحث لي عن",
            // «دور على وصفة كيك» is a search for «وصفة كيك»: the verb and the preposition are not part of what he wants
            // (owner's seventh set, U32, 19 December)
            "دور على", "دورلي على", "ابحثلي عن", "ابحثلي على"};

    /** True when this is a lookup and nothing else: a question, or an explicit "search for". */
    public static boolean isLookup(String said) {
        String s = norm(said);
        if (s.length() == 0) return false;
        for (int i = 0; i < QUESTION_STARTS.length; i++) {
            String q = norm(QUESTION_STARTS[i]);
            if (s.equals(q)) return false;
            if (s.startsWith(q + " ") || s.startsWith(q + "،")) return true;
        }
        return false;
    }

    /** The question itself, with the question word taken off the front so the search is about the thing. */
    public static String query(String said) {
        String s = said == null ? "" : said.trim();
        for (int i = 0; i < QUESTION_STARTS.length; i++) {
            String q = QUESTION_STARTS[i];
            if (s.startsWith(q + " ")) return s.substring(q.length() + 1).trim();
        }
        return s;
    }

    /** The Wikimedia search, asking for three titles and nothing else. */
    public static String wikiSearchUrl(String q) {
        return "https://ar.wikipedia.org/w/api.php?action=query&list=search&format=json&utf8=1&srlimit=3&srsearch="
                + enc(q);
    }

    /** The intro of one article, plain text, no HTML to strip later. */
    public static String wikiExtractUrl(String title) {
        return "https://ar.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext=1&exintro=1&format=json&utf8=1&redirects=1&titles="
                + enc(title);
    }

    /** Tavily: two results, with their extracted text, which is the shape a model can use and he can hear. */
    public static String tavilyBody(String q, String key) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"api_key\":\"").append(esc(key)).append("\",\"query\":\"").append(esc(q))
          .append("\",\"max_results\":2,\"include_answer\":false,\"include_raw_content\":false,")
          .append("\"search_depth\":\"basic\"}");
        return sb.toString();
    }

    public static final String TAVILY_URL = "https://api.tavily.com/search";

    /** The first article title the search came back with, or "" when there is none. */
    public static String wikiTitle(String json) {
        Object o = Json.parse(json);
        List<Object> hits = Json.arr(Json.obj(Json.obj(o).get("query")).get("search"));
        if (hits.isEmpty()) return "";
        return Json.str(hits.get(0), "title", "").trim();
    }

    /** The plain-text intro of the article, or "" when the API gave none. */
    public static String wikiText(String json) {
        Object o = Json.parse(json);
        java.util.Map<String, Object> pages = Json.obj(Json.obj(Json.obj(o).get("query")).get("pages"));
        for (java.util.Map.Entry<String, Object> e : pages.entrySet()) {
            String text = Json.str(e.getValue(), "extract", "");
            if (text.trim().length() > 0) return text.trim();
        }
        return "";
    }

    /** One result: what it is called, where it is, and the text that came with it. */
    public static final class Hit {
        public final String title, url, text;
        Hit(String title, String url, String text) { this.title = title; this.url = url; this.text = text; }
    }

    public static List<Hit> tavily(String json) {
        List<Hit> out = new ArrayList<Hit>();
        Object o = Json.parse(json);
        List<Object> results = Json.arr(Json.obj(o).get("results"));
        for (int i = 0; i < results.size() && i < 2; i++) {
            Object r = results.get(i);
            String title = Json.str(r, "title", "").trim();
            String url = Json.str(r, "url", "").trim();
            String text = Json.str(r, "content", "").trim();
            if (text.length() == 0) continue;
            out.add(new Hit(title, url, text));
        }
        return out;
    }

    /** The host of a URL, for saying where an answer came from without reading out a whole link. */
    public static String host(String url) {
        if (url == null) return "";
        String u = url.trim();
        int at = u.indexOf("://");
        if (at >= 0) u = u.substring(at + 3);
        int slash = u.indexOf('/');
        if (slash >= 0) u = u.substring(0, slash);
        if (u.startsWith("www.")) u = u.substring(4);
        return u;
    }

    /** The first sentence or so, cut at a word boundary: he hears an answer, not an article. */
    public static String short_(String text) {
        if (text == null) return "";
        String t = text.replaceAll("\\s+", " ").trim();
        if (t.length() == 0) return "";
        // the first sentence long enough to be an answer; three sentences is a paragraph, not an answer
        for (int i = 40; i < t.length() && i < SAY_CHARS; i++) {
            char c = t.charAt(i);
            if (c == '.' || c == '؟' || c == '!' || c == '؛') return t.substring(0, i + 1).trim();
        }
        if (t.length() <= SAY_CHARS) return t;
        int space = t.lastIndexOf(' ', SAY_CHARS);
        return t.substring(0, space > 40 ? space : SAY_CHARS).trim() + "…";
    }

    /** What he hears for a Wikipedia answer: the answer first, then where it came from. */
    public static String wikiSentence(String title, String text) {
        String body = short_(text);
        if (body.length() == 0) return "";
        return body + " — المصدر: ويكيبيديا" + (title == null || title.length() == 0 ? "" : "، «" + title + "»");
    }

    /** What he hears for a Tavily answer: the first result's text, then the site it came from. */
    public static String tavilySentence(List<Hit> hits) {
        if (hits == null || hits.isEmpty()) return "";
        Hit h = hits.get(0);
        String body = short_(h.text);
        if (body.length() == 0) return "";
        String from = host(h.url);
        return body + " — المصدر: " + (from.length() == 0 ? "أول نتيجة" : from);
    }

    /** Said when nothing was found: a fact, not an apology, and no invented answer. */
    public static final String NOTHING = "مالقيتش إجابة واضحة على السؤال ده";

    static String norm(String s) {
        return ArabicText.normText(s == null ? "" : s).trim();
    }

    static String enc(String s) {
        try {
            return java.net.URLEncoder.encode(s == null ? "" : s.trim(), "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    static String esc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\');
            if (c == '\n') { sb.append("\\n"); continue; }
            sb.append(c);
        }
        return sb.toString();
    }
}
