import ai.ingobia.voice.Deep;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Deep search's gathering half, on the pages that were recorded tonight: what it claims, where it says the claim came
 * from, and what it does when there is nothing.
 */
public class DeepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String body(String path) throws Exception {
        for (String line : Files.readAllLines(new File(path).toPath(), StandardCharsets.UTF_8)) {
            if (line.startsWith("B\t")) return line.substring(2);
        }
        return "";
    }

    public static void main(String[] a) throws Exception {
        // the search is a URL, so nothing is posted
        String url = Deep.searchUrl("الذكاء الاصطناعي");
        t(url.startsWith("https://ar.wikipedia.org/w/index.php?search="), "the search is a URL: " + url);
        t(url.contains("%D8"), "and the Arabic is encoded, not raw in the URL");

        String wiki = body("test/fixtures/wiki-ai.txt");
        List<Deep.Claim> claims = Deep.claims(wiki, "ذكاء اصطناعي", "ايه هو الذكاء الاصطناعي");
        t(!claims.isEmpty(), "a real article gives claims: " + claims.size());
        t(claims.get(0).sentence.length() >= 40, "and a claim is a sentence, not a menu item");
        t(claims.get(0).source.equals("ذكاء اصطناعي"), "each claim carries the page it came from");

        String answer = Deep.answer(claims);
        t(answer.contains("المصدر"), "the answer names its source");
        t(answer.contains("ذكاء اصطناعي"), "and the source is the page title");
        t(answer.length() > 80, "the answer is made of what was read, not of a summary");

        // nothing read, nothing invented
        List<Deep.Claim> none = Deep.claims(wiki, "ذكاء اصطناعي", "مباراة الكورة بكرة");
        t(none.isEmpty(), "a request that is not on the page gives no claims");
        t(Deep.answer(none).contains("مش هألّف"), "and the answer says it will not invent one: " + Deep.answer(none));
        t(Deep.answer(new ArrayList<Deep.Claim>()).contains("مالقيتش"), "an empty list is the same sentence");
        t(Deep.answer(null).contains("مالقيتش"), "and no list at all is the same sentence");

        // the cap: an answer is a few sentences, not a page
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 40; i++) many.append("الذكاء الاصطناعي فرع من علوم الحاسب وده كلام طويل اوي عن الموضوع ده. ");
        t(Deep.claims(many.toString(), "ص", "الذكاء الاصطناعي").size() <= Deep.MAX_CLAIMS,
                "at most a few claims per page");

        // the two modes, chosen from the request itself
        t(Deep.mode("اشرحلي يعني إيه تعلم الآلة").equals(Deep.FAST), "an explanation wants the fast mode");
        t(Deep.mode("ليه السما زرقا").equals(Deep.FAST), "and so does a why");
        t(Deep.mode("قارن بين تعلم الآلة والشبكات العصبية").equals(Deep.FAST), "and a comparison");
        t(Deep.mode("الذكاء الاصطناعي").equals(Deep.DEEP), "a thing named on its own wants the pages");
        t(Deep.mode("").equals(Deep.DEEP), "and no request at all falls to the pages");
        t(Deep.escalate(0) && Deep.escalate(1), "a deep read that found almost nothing hands over");
        t(!Deep.escalate(2) && !Deep.escalate(3), "and one that found something does not");

        System.out.println(bad == 0 ? "PASS DeepTest" : "FAIL DeepTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
