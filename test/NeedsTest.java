import ai.ingobia.voice.Needs;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Silence is the failure this holds the line on: every sentence it heard and did not understand gets a question.
 */
public class NeedsTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    public static void main(String[] a) throws Exception {
        ok("a call with nobody named asks who", Needs.ask("كلمه").contains("مين"));
        ok("a message with nobody named asks who and what", Needs.ask("ابعتله").contains("لمين"));
        ok("an open with nothing named asks what", Needs.ask("افتحه").contains("إيه"));
        ok("an alarm with no time asks what time", Needs.ask("نبهني").contains("كام"));
        ok("a reminder with nothing in it asks what and when", Needs.ask("فكرني").contains("إمتى"));
        ok("a search with nothing to look for asks what", Needs.ask("دور").contains("إيه"));
        ok("a sentence with no verb it knows still answers", Needs.ask("بعدين").length() > 0);
        ok("and says plainly that it did not understand", Needs.ask("خلاص").equals(Needs.GENERIC));
        ok("nothing heard is answered too", Needs.ask("").length() > 0);
        ok("never empty, whatever it is given", Needs.ask(null).length() > 0);
        // the corpus holds the same verbs with letters stretched or dropped, and pronouns that name nobody
        ok("a doubled letter in the verb still asks what to open", Needs.ask("شغلليها").contains("إيه"));
        ok("a pronoun that names nobody asks who to tell", Needs.ask("قولهم اني جاي").contains("لمين"));
        ok("«حط» alone asks what to put", Needs.ask("حط").contains("إيه"));
        ok("a misspelt reminder still asks when", Needs.ask("محتاج تذرني الأحد الجاي").contains("إمتى"));
        ok("a misspelt alarm still asks the hour", Needs.ask("أنا عايز تصحينني الأحد الجاي").contains("كام"));
        ok("an alarm with the article still asks the hour", Needs.ask("النبه الأحد الجاي").contains("كام"));
        ok("a misspelt sum still asks what to add up", Needs.ask("احسلي ٨ على ٨").contains("إيه"));

        // the whole ambiguous set in the understanding corpus: not one may end in silence
        int silent = 0, specific = 0, n = 0;
        for (String line : Files.readAllLines(Paths.get("data/corpus/understanding.tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 3 || !"ambiguous".equals(f[0].trim())) continue;
            n++;
            String q = Needs.ask(f[2].trim());
            if (q == null || q.trim().length() == 0) silent++;
            if (Needs.specific(q)) specific++;
        }
        ok("every ambiguous sentence in the set gets an answer: " + n, n > 0 && silent == 0);
        ok("and most of them name the missing thing, not just «مفهمتش»: " + specific + " of " + n, specific >= n - 2);

        // the person he named is the one to tell: the question asks what to say, and names him back
        // (owner's seventh set, V03, 20 December)
        String tell = Needs.ask("يعني أنا كنت عايز أقولك إن محمود قال لي إنه هيتأخر، قوله");
        ok("the tell question names محمود: «" + tell + "»", tell.indexOf("محمود") >= 0);
        ok("and asks what to say, not who: «" + tell + "»", tell.indexOf("إيه") >= 0 && tell.indexOf("لمين") < 0);
        String noName = Needs.ask("قوله");
        ok("with no name it still asks who: «" + noName + "»", noName.indexOf("لمين") >= 0);

        // THE NAME SHAPE (main, 25 December): a phrase carrying a function word is a sentence he said, not a program
        // name, and the app answers «مفهمتش» without naming anything. A phrase with none of them can be a name, and
        // then the app says which name it could not find.
        String notName = Needs.ask("كلام ملوش معنى");
        ok("«كلام ملوش معنى» is not a program name: «" + notName + "»", notName.equals(Needs.GENERIC));
        ok("and it names nothing", notName.indexOf("برنامج") < 0);
        String bare = Needs.ask("سي أي بي");
        ok("«سي أي بي» is name-shaped and the line names it: «" + bare + "»", bare.indexOf("سي أي بي") >= 0);
        // «بعت» is the same request as «ابعت»: the name and the verb are both in the sentence
        String past = Needs.ask("عايز ابعت واتس لـهدير");
        ok("a send with a past-form verb still asks about the send: «" + past + "»", past.indexOf("أبعت") >= 0);

        System.out.println("NeedsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
