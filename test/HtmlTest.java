import ai.ingobia.voice.Deep;
import ai.ingobia.voice.Html;

/** What he hears is the page's words: no tags, no entities, and no paragraph read out loud. */
public final class HtmlTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a plain tag goes", Html.strip("<b>نص</b>").trim().equals("نص"));
        ok("a tag whose attribute holds a '>' goes too",
                Html.strip("<a href=\"x>y\" class=\"mw-reflink\">نص</a>").trim().equals("نص"));
        ok("a single-quoted attribute with '>' goes too",
                Html.strip("<span data-mw='{\"a\":\"b>c\"}'>نص</span>").trim().equals("نص"));
        ok("scripts go with their contents", Html.strip("قبل<script>var x=1;</script>بعد").trim().equals("قبل بعد")
                || Html.strip("قبل<script>var x=1;</script>بعد").trim().replaceAll("\\s+", " ").equals("قبل بعد"));
        ok("entities come back as characters", Html.strip("a &amp; b &nbsp; c").contains("a & b"));
        ok("numeric entities too", Html.strip("&#160;x").trim().equals("x") || Html.strip("&#160;x").startsWith(" x"));
        ok("a stray '<' is text", Html.strip("3 < 5").contains("3 < 5"));
        ok("nothing at all is empty", Html.strip(null).equals("") && Html.strip("").equals(""));

        // --- a sentence he hears is not a paragraph
        StringBuilder longSentence = new StringBuilder("الذكاء الاصطناعي هو فرع من فروع علوم الحاسب الحديثة. ");
        for (int i = 0; i < 40; i++) longSentence.append("وكلمة ");
        String cut = Deep.claims(longSentence.toString(), "صفحة", "الذكاء الاصطناعي").isEmpty()
                ? "" : "x";
        ok("a long paragraph still yields a claim", cut.equals("x"));
        String answer = Deep.answer(Deep.claims(longSentence.toString(), "صفحة", "الذكاء الاصطناعي"));
        ok("and the claim is short enough to read: " + answer.length(), answer.length() < 500);

        // --- five sentences, not fifteen: an answer he can listen to
        java.util.List<Deep.Claim> many = new java.util.ArrayList<Deep.Claim>();
        for (int i = 0; i < 12; i++) many.add(new Deep.Claim("جملة رقم " + i + " عن الذكاء الاصطناعي.", "صفحة " + i));
        String capped = Deep.answer(many);
        ok("the answer stops at five sentences: " + capped.length(), capped.split("جملة رقم").length - 1 == 5);
        ok("and it says how much more the pages had: " + capped, capped.contains("جملة تانية"));

        System.out.println("HtmlTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
