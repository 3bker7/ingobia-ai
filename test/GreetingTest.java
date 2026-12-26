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

        // A GREETING THE RECOGNISER MANGLED IS STILL A GREETING (main, 26 December: a sentence that is not a command
        // gets a reply, never the program question). «صباح الخر» is his own example, and the guard is the rule: every
        // sentence the app answers, with one letter dropped, must still be answered. Built from the reply table
        // itself, so a greeting added later is covered.
        int mangled = 0;
        String[][] pairs = ai.ingobia.voice.Reply.PAIRS;
        for (int i = 0; i < pairs.length; i++) {
            String said = pairs[i][0];
            if (said.length() < 5) continue;
            String dropped = said.substring(0, said.length() - 1);
            mangled++;
            if (ai.ingobia.voice.Reply.to(dropped).length() == 0) {
                fail++;
                System.out.println("FAIL a sentence one letter away is still answered: «" + dropped + "»");
            }
        }
        if (mangled > 20) pass++;
        else { fail++; System.out.println("FAIL the mangled-sentence guard ran over the table (" + mangled + ")"); }
        says("صباح الخر", "صباح النور");
        if ("SAY".equals(ShippedPath.act("صباح الخر", true, true, new String[1]))) pass++;
        else { fail++; System.out.println("FAIL «صباح الخر» is answered, not asked about as a program"); }

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
