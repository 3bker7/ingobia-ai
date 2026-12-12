import ai.ingobia.voice.SearchAsk;

import java.util.List;

/**
 * The lookup: what counts as a question, what goes to Wikimedia, what comes back, and the exact sentence he
 * hears. No confirmation anywhere, because nothing here acts.
 */
public class SearchAskTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static boolean has(String hay, String needle) { return hay != null && hay.indexOf(needle) >= 0; }

    public static void main(String[] a) {
        // ---- what is a lookup and what is not ----
        ok("a question is a lookup", SearchAsk.isLookup("مين رئيس مصر"));
        ok("another question word too", SearchAsk.isLookup("ايه عاصمة فرنسا"));
        ok("an explicit search is a lookup", SearchAsk.isLookup("ابحث عن أسعار الذهب"));
        ok("an order is not a lookup", !SearchAsk.isLookup("اتصل على محمود"));
        ok("opening an app is not a lookup", !SearchAsk.isLookup("افتح واتساب"));
        ok("a bare question word is not a lookup", !SearchAsk.isLookup("مين"));
        ok("empty is not a lookup", !SearchAsk.isLookup(""));
        ok("the question word comes off the query", SearchAsk.query("مين رئيس مصر").equals("رئيس مصر"));
        ok("and «ابحث عن» comes off too", SearchAsk.query("ابحث عن أسعار الذهب").equals("أسعار الذهب"));
        ok("a sentence with no question word is left alone", SearchAsk.query("رئيس مصر").equals("رئيس مصر"));

        // ---- the backend follows the key, and only the key ----
        ok("no key means the free backend", SearchAsk.backend(false).equals(SearchAsk.WIKI));
        ok("a key means Tavily", SearchAsk.backend(true).equals(SearchAsk.TAVILY));

        // ---- the requests ----
        String u = SearchAsk.wikiSearchUrl("رئيس مصر");
        ok("the wiki search goes to the Action API", has(u, "action=query") && has(u, "list=search"));
        ok("and it is the Arabic wiki", has(u, "ar.wikipedia.org"));
        ok("and it asks for JSON", has(u, "format=json"));
        ok("and the query is encoded, not raw", !has(u, " "));
        String e = SearchAsk.wikiExtractUrl("مصر");
        ok("the extract asks for plain text", has(e, "explaintext=1") && has(e, "exintro=1"));
        String b = SearchAsk.tavilyBody("رئيس مصر", "tvly-123");
        ok("the tavily body carries the query", has(b, "رئيس مصر"));
        ok("and two results only", has(b, "\"max_results\":2"));
        ok("the user agent names the app", has(SearchAsk.UA, "IngobiaAI") && has(SearchAsk.UA, "https://"));

        // ---- reading the answers ----
        String searchJson = "{\"query\":{\"search\":[{\"title\":\"مصر\"},{\"title\":\"القاهرة\"}]}}";
        ok("the first title is read", SearchAsk.wikiTitle(searchJson).equals("مصر"));
        ok("no hits reads as nothing", SearchAsk.wikiTitle("{\"query\":{\"search\":[]}}").equals(""));
        String extractJson = "{\"query\":{\"pages\":{\"123\":{\"extract\":\"مصر دولة في شمال أفريقيا. عاصمتها القاهرة.\"}}}}";
        ok("the intro is read", has(SearchAsk.wikiText(extractJson), "شمال أفريقيا"));

        String tavilyJson = "{\"results\":[{\"title\":\"سعر الذهب\",\"url\":\"https://www.example.com/gold\","
                + "\"content\":\"سعر الذهب النهاردة ٣٥٠٠ جنيه للجرام. والأسعار بتتغير كل يوم.\"},"
                + "{\"title\":\"تاني\",\"url\":\"https://other.example/x\",\"content\":\"حاجة تانية\"}]}";
        List<SearchAsk.Hit> hits = SearchAsk.tavily(tavilyJson);
        ok("tavily results are read", hits.size() == 2);
        ok("with their text", has(hits.get(0).text, "٣٥٠٠"));
        ok("the host is taken off the url", SearchAsk.host("https://www.example.com/gold").equals("example.com"));
        ok("a url with no scheme still gives a host", SearchAsk.host("example.com/x").equals("example.com"));

        // ---- the sentence he hears, exactly ----
        String wikiSaid = SearchAsk.wikiSentence("مصر", "مصر دولة في شمال أفريقيا. عاصمتها القاهرة. عدد سكانها كبير.");
        ok("the wiki answer is the first sentence", has(wikiSaid, "مصر دولة في شمال أفريقيا."));
        ok("and it does not read the whole article", !has(wikiSaid, "عدد سكانها"));
        ok("and it names the source", has(wikiSaid, "المصدر: ويكيبيديا"));
        ok("and the article", has(wikiSaid, "«مصر»"));
        String tavilySaid = SearchAsk.tavilySentence(hits);
        ok("the tavily answer is the first result's text", has(tavilySaid, "سعر الذهب النهاردة"));
        ok("and it names the site", has(tavilySaid, "المصدر: example.com"));
        ok("nothing found says nothing found", SearchAsk.wikiSentence("مصر", "").length() == 0);
        ok("and the sentence for it is not an apology", has(SearchAsk.NOTHING, "مالقيتش"));
        ok("a very long text is cut", SearchAsk.short_(repeat("كلمة ", 200)).length() <= SearchAsk.SAY_CHARS + 2);

        System.out.println("SearchAskTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static String repeat(String w, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(w);
        return sb.toString();
    }
}
