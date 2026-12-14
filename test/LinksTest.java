import ai.ingobia.voice.Links;

import java.util.ArrayList;
import java.util.List;

/**
 * Relations from the pages themselves, with counts, and the three rules that keep them from becoming rumour.
 *
 * <p>The wall this crosses was measured: asked about «الذكاء الاصطناعي», the useful link «تعلم الآلة» shares no
 * word with the request. One page that mentions both is not evidence; several are. And a relation may rank, never
 * authorise, and it must be able to say it does not know.
 */
public class LinksTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        Links l = new Links();

        // one page that mentions both: a sighting, but too light to move on
        l.learn("الذكاء الاصطناعي فرع من علوم الحاسب وفيه تعلم الآلة والشبكات العصبية");
        t(l.count("الذكاء الاصطناعي", "تعلم الآلة") == 1, "one page is one sighting");
        t(l.relate("الذكاء الاصطناعي", "تعلم الآلة") == 1, "and it relates them");
        t(l.beside("الذكاء الاصطناعي").isEmpty(), "but one sighting is not enough to move on: " + l.beside("الذكاء الاصطناعي"));

        // three more pages: now the relation is heavy enough to rank
        l.learn("تعلم الآلة جزء من الذكاء الاصطناعي ويستخدم البيانات");
        l.learn("الشبكات العصبية هي قلب الذكاء الاصطناعي الحديث");
        l.learn("الذكاء الاصطناعي وتعلم الآلة مصطلحان متقاربان");
        int heavy = l.relate("الذكاء الاصطناعي", "تعلم الآلة");
        t(heavy >= 2, "several pages make it heavy: " + heavy);
        t(l.relate("الذكاء الاصطناعي", "تعلم الآلة") > l.relate("الذكاء الاصطناعي", "الطبخ"),
                "a related link outweighs an unrelated one");
        t(!l.beside("الذكاء الاصطناعي").isEmpty(), "and now it may rank: " + l.beside("الذكاء الاصطناعي"));

        // a pair has one key whichever way round it is written
        Links one = new Links();
        one.learn("الذكاء الاصطناعي تعلم الآلة");
        one.learn("تعلم الآلة الذكاء الاصطناعي");
        t(one.count("تعلم الآلة", "الذكاء الاصطناعي") == 2, "the same pair twice is two sightings, either way round");

        // rule 3: what the web said is a suggestion; only a step that worked on his phone confirms it
        Links c = new Links();
        c.learn("الذكاء الاصطناعي تعلم الآلة");
        t(c.confirmedCount("الذكاء الاصطناعي", "تعلم الآلة") == 0, "nothing from the web is confirmed");
        c.worked("الذكاء الاصطناعي", "تعلم الآلة");
        t(c.confirmedCount("الذكاء الاصطناعي", "تعلم الآلة") == 1, "a step that worked on his phone confirms one");
        t(c.count("الذكاء الاصطناعي", "تعلم الآلة") == 2, "and the count carries both kinds");

        // rule 2: it can say it does not know
        Links empty = new Links();
        t(empty.relate("الذكاء الاصطناعي", "تعلم الآلة") == 0, "an empty store relates nothing");
        t(empty.beside("الذكاء الاصطناعي").isEmpty(), "and offers nothing");
        t(empty.relate("", "تعلم الآلة") == 0, "no request, no relation");

        // the words that say nothing are not terms
        t(Links.terms("من في على عن الذكاء").size() == 1, "empty words are not terms: " + Links.terms("من في على عن الذكاء"));
        t(Links.terms("the of and machine").size() == 1, "and neither are the English ones");

        // the title says what the page is about; a long body of furniture must not push it out
        Links titled = new Links();
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 200; i++) body.append("زر تحرير نقاش مساعدة اعدادات قائمة اخرى ").append(i).append(' ');
        titled.learn("تعلم الآلة", java.util.Arrays.asList("الشبكات العصبية"), body.toString());
        t(titled.count("تعلم الآلة", "الشبكات العصبية") >= 1,
                "the title and the heading are counted even when the body is 200 lines of furniture");
        t(titled.count("تعلم الآلة", "الشبكات العصبية") == 1, "exactly one sighting: the title is not weighted");
        t(titled.count("تعلم الآلة", "199") == 0,
                "and a word past the body cap is not counted, so furniture cannot fill the page's meaning");

        // keeping it between runs: a damaged line is counted, not invented
        List<String> lines = l.toLines();
        Links back = new Links();
        t(back.fromLines(lines) == 0, "what was written reads back clean");
        t(back.count("الذكاء الاصطناعي", "تعلم الآلة") == l.count("الذكاء الاصطناعي", "تعلم الآلة"),
                "with the same counts");
        List<String> broken = new ArrayList<String>(lines);
        broken.add("s garbage");
        broken.add("c a|b notanumber");
        t(back.fromLines(broken) == 2, "a damaged line is counted, not invented");

        // and the sentence it is spoken with carries the count
        t(Links.says("الذكاء الاصطناعي", "تعلم الآلة", 7).contains("7"), "the sentence carries the count");

        System.out.println(bad == 0 ? "PASS LinksTest" : "FAIL LinksTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
