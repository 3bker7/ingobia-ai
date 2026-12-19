import ai.ingobia.voice.Reply;
import ai.ingobia.voice.ShippedPath;

/**
 * A greeting gets an answer.
 *
 * <p>Owner's seventh set, U01 and U02 (19 December): «صباح الخير» and «إيه الأخبار» came back as questions. A man saying good
 * morning to it is the first thing anyone says, and the app has answers for «انت مين» and «بتعرف تعمل إيه» already.
 */
public final class GreetingTest {

    static int pass = 0, fail = 0;

    static void says(String said, String want) {
        String got = Reply.to(said);
        if (got.length() > 0 && got.indexOf(want) >= 0) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» should answer with " + want + ", was «" + got + "»");
    }

    static void replies(String said) {
        String got = ShippedPath.act(said, true, true, new String[1]);
        if ("SAY".equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» should be answered, was " + got);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        says("صباح الخير", "صباح النور");
        says("مساء الخير", "مساء النور");
        says("إيه الأخبار", "الحمد لله");
        says("إزيك", "تمام");
        says("شكرا", "العفو");
        replies("صباح الخير");
        replies("إيه الأخبار");
        // and a greeting is not a request: nothing is opened, called or written
        if ("SAY".equals(ShippedPath.act("صباح الخير يا ابني", true, true, new String[1]))) pass++;
        else { fail++; System.out.println("FAIL «صباح الخير يا ابني» should be answered"); }

        // «never mind» is answered and nothing is done (seventh set, V05)
        says("خلاص مفيش داعي", "تمام");
        replies("خلاص مفيش داعي، أنا عملته بنفسي");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
