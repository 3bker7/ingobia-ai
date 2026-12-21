import ai.ingobia.voice.Command;
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.Entry;
import ai.ingobia.voice.KnownApps;

/**
 * A name the recogniser mangled by a letter or two is still the app he ships, and a real word of his is still a subject
 * to search.
 *
 * <p>Measured, 16 December: all four wrong rows on the second held-out set were one defect - a mangled «ديسكورد» went to
 * the web instead of opening the app. And the first attempt at the fix opened an app for «أشوف أخبار الأهلي», because
 * «اخبار» is one letter from an app name; the vocabulary is what tells the two apart.
 */
public class AppCloseTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        KnownApps.load("assets/apps.tsv");
        Corrector cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");

        // the four that went to the web now open the app
        String[] mangled = {"محتاج أشوف الدديسكورد", "محتاج أشوف الدسكورد",
            "محتاج أشوف الديسكوفرد", "محتاج أشوف الديسوكرد"};
        for (int i = 0; i < mangled.length; i++) {
            Command c = Entry.command(mangled[i], cor);
            t(c != null && c.type == Command.OPEN_APP, "opens the app: «" + mangled[i] + "»");
            t(c != null && "ديسكورد".equals(c.target), "and it is the app's own name: " + (c == null ? "null" : c.target));
        }

        // a real word of his stays a subject, even when an app name is one letter away
        Command news = Entry.command("أشوف أخبار الأهلي", cor);
        t(news != null && news.type == Command.SEARCH_IN, "«أخبار الأهلي» is still a search");
        Command weather = Entry.command("أشوف الجو", cor);
        t(weather != null && weather.type == Command.SEARCH_IN, "«الجو» is still a search");

        // and a name he says properly still opens it, the same way
        Command wa = Entry.command("شوف الواتساب", cor);
        t(wa != null && wa.type == Command.OPEN_APP, "a proper name opens the app");

        // nothing is guessed from a short word or a word with no app near it
        t(KnownApps.close("ابو").length() == 0, "a short word is never a mangled app name");
        t(KnownApps.close("محمود").length() == 0, "a name that is not near an app is left alone");
        t(KnownApps.close("الدديسكورد").equals("ديسكورد"), "and the mangled name comes back as the app's own name");
        // a letter that slipped inside the article itself: «ارلماسنجر» is «الماسنجر» with one letter inserted, and
        // against the name without its article it is three letters away, so «محتاج أشوف ارلماسنجر» searched the web
        // for the word instead of opening the app (found 21 December on a fifth held-out seed, its one wrong row)
        t(KnownApps.close("ارلماسنجر").equals("ماسنجر"), "a letter inside the article is still the app");
        t(Entry.command("محتاج أشوف ارلماسنجر", cor).type == Command.OPEN_APP, "and «أشوف» opens it instead of searching");
        // the guards that keep a word from being an app still hold with the new shape
        t(KnownApps.close("الحساب").length() == 0, "«الحساب» is not the calculator");
        t(KnownApps.close("التلاجات").length() == 0, "«التلاجات» is not the fridge");

        // the distance itself: one letter, and two
        t(KnownApps.dist("ديسكورد", "ديسكورد") == 0, "the same word is zero letters apart");
        t(KnownApps.dist("ديسكورد", "ديسوكرد") == 2, "a swapped pair is two letters apart");
        System.out.println(bad == 0 ? "APPCLOSE: PASS" : "APPCLOSE: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
