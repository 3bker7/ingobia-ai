import ai.ingobia.voice.Inside;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Sections;

/**
 * A place inside an app, and who it is about.
 *
 * <p>Ahmed asked for it by name: «افتح ستوري عمر على الانستجرام» has an app, a section and a person in it, and the
 * app was opening Instagram and dropping the other two. The three parts are read here, and the path is said back
 * in his words before anything moves.
 *
 * <p>The guard is as important: a section with nobody in it is not a person, «ستوري» is not an app, and a
 * sentence with no section comes back empty rather than guessed at.
 */
public class InsideTest {

    static int bad = 0;
    static Sections sec;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static Inside.Place p(String said) { return Inside.of(said, sec); }

    public static void main(String[] a) throws Exception {
        KnownApps.load("assets/apps.tsv");
        sec = Sections.shipped();
        t(sec != null && sec.size() >= 10, "the section table loaded: " + (sec == null ? 0 : sec.size()));

        Inside.Place one = p("افتح ستوري عمر على الانستجرام");
        t(one.section.equals("status"), "«ستوري» is the status section: " + one.section);
        t(one.person.equals("عمر"), "and the person is عمر: «" + one.person + "»");
        t(one.app.length() > 0, "and the app is named: «" + one.app + "»");

        Inside.Place two = p("شوف بوست عمر");
        t(two.section.equals("post"), "«بوست» is the post section: " + two.section);
        t(two.person.equals("عمر"), "with عمر in it: «" + two.person + "»");

        Inside.Place three = p("ابعت شات لمحمود على الواتساب");
        t(three.section.equals("chat"), "«شات» is the chat section: " + three.section);
        t(three.app.length() > 0, "on WhatsApp: «" + three.app + "»");

        t(p("افتح الستوري").person.length() == 0, "a section with nobody in it has no person");
        t(p("افتح الستوري").complete(), "but it is still a place");
        t(!p("افتح الواتساب").complete(), "an app alone is not a place inside one");
        t(p("الستوري").section.equals("status"), "the section word alone is read");
        t(p("افتح الكاميرا").person.length() == 0, "no section, no person");

        // the path is said back to him in one place, SectionPath.ask, and these are the two properties the removed
        // second copy used to hold: every part he said is in the line, and a person he did not name is not
        String say = ai.ingobia.voice.SectionPath.ask(one.app, ai.ingobia.voice.SectionPath.placeWord(null, one.section), one.person);
        t(say.indexOf(one.person) > 0 && say.indexOf("أفتح؟") > 0,
                "the path is said back in his words and asks: " + say);
        t(ai.ingobia.voice.SectionPath.ask("انستجرام", "ستوري", "").equals("هفتح انستجرام، وأدور على ستوري. أفتح؟"),
                "a person he did not name is not said, and nothing is left hanging where he would have been");

        // the article is not part of the word: the table listed «جروبات» and he says «الجروبات», so the place was
        // invisible to Inside and the place-inside-app path never ran for it (decision 164, 19 December)
        t(p("وريني الجروبات في الالة الحاسبة").section.equals("group"), "«الجروبات» with the article is the group place");
        t(p("افتح الجروبات في تيك تيك").complete(), "and it is a place inside the app he named");

        // «وريني» is show-me, and it is an open only with an app the shipped table knows behind it: the row
        // «وريني الجروبات في الالة الحاسبة» asked «أفتح إيه؟» while «افتح …» opened (decision 162, 19 December).
        // The subject stays a subject: «وريني أخبار النهاردة» is not an app called اخبار النهاردة.
        t(ai.ingobia.voice.CommandParser.parse("وريني الجروبات في الالة الحاسبة").type
                == ai.ingobia.voice.Command.OPEN_APP, "«وريني الجروبات في الالة الحاسبة» opens the app");
        t(ai.ingobia.voice.CommandParser.parse("وريني الالة الحاسبة").type
                == ai.ingobia.voice.Command.OPEN_APP, "«وريني الالة الحاسبة» opens the app");
        t(ai.ingobia.voice.CommandParser.parse("وريني أخبار النهاردة").type
                != ai.ingobia.voice.Command.OPEN_APP, "«وريني أخبار النهاردة» is not an app");
        t(ai.ingobia.voice.CommandParser.parse("وريني").type != ai.ingobia.voice.Command.OPEN_APP,
                "«وريني» alone is not an app");

        // an app's own name is not a verb: «جهات الاتصال» holds the call word «الاتصال», and reading it as one made
        // «افتح جهات الاتصال» a call with nobody in it and «وريني الجروبات في جهات الاتصال» a question about which app
        // (measured 20 December). The name is read whole before any verb inside it.
        ai.ingobia.voice.Command contacts = ai.ingobia.voice.CommandParser.parse("افتح جهات الاتصال");
        t(contacts.type == ai.ingobia.voice.Command.OPEN_APP, "«افتح جهات الاتصال» opens an app, not a call: " + contacts.typeName());
        t(contacts.target != null && contacts.target.equals("جهات الاتصال"), "and the name is whole: «" + contacts.target + "»");
        t(ai.ingobia.voice.CommandParser.parse("وريني جهات الاتصال").type == ai.ingobia.voice.Command.OPEN_APP,
                "«وريني جهات الاتصال» opens it too");
        t(ai.ingobia.voice.CommandParser.parse("وريني الجروبات في جهات الاتصال").type == ai.ingobia.voice.Command.OPEN_APP,
                "and so does the section inside it");
        t(ai.ingobia.voice.CommandParser.parse("كلم جهات الاتصال").type == ai.ingobia.voice.Command.CALL,
                "a call verb at the front is still a call");
        // and a mangled name after «وريني» stays with the corrector: «وريني الانستتجرام» is one letter from the app and
        // the app opens it, so the parser must not claim it as a name and hand it to the phone (measured 20 December)
        t(ai.ingobia.voice.CommandParser.parse("وريني الانستتجرام").type != ai.ingobia.voice.Command.OPEN_APP,
                "a name one letter off is left to the corrector");

        // a place inside an app whose words look like something else (20 December, sweeping every section word inside
        // the apps he uses): «رسالة خاصة» was read as a message to a contact called «خاصة», and «مكالمة» was refused
        // as the speaker switch
        t(ai.ingobia.voice.CommandParser.parse("افتح رسالة خاصة في الواتساب").type == ai.ingobia.voice.Command.OPEN_APP,
                "«افتح رسالة خاصة في الواتساب» is a place inside the app, not a message");
        t(ai.ingobia.voice.CommandParser.parse("ابعت رسالة خاصة").type == ai.ingobia.voice.Command.WA_MESSAGE,
                "and «ابعت رسالة خاصة» is still a message");
        t(!ai.ingobia.voice.Cannot.is("افتح مكالمة في الواتساب"), "a place inside an app is not the phone's own switch");
        t(ai.ingobia.voice.Cannot.is("اقفل المكالمة"), "and the phone's own switch is still a refusal");

        // the app's name with a letter damaged is still the app, and it beats the section: «الالة اللحاسبة» is the
        // calculator with one letter doubled, and «الالة» is also one letter from the status section - so the app was
        // not found, «الالة» became a place inside an app, and the calculator's own name was read as a person to look
        // up inside it. Three of the five wrong rows of the sixth held-out seed (21 December).
        t(!p("وريني الالة اللحاسبة").needsPath("وريني الالة اللحاسبة"), "a damaged calculator name is not a place inside an app");
        t(!p("افتح الالة الءحاسبة").needsPath("افتح الالة الءحاسبة"), "and a letter inserted in it is the same");
        t(!p("وريني الالة احلاسبة").needsPath("وريني الالة احلاسبة"), "and two letters swapped in it");
        t(p("وريني الالة الحاسبة").section.length() == 0, "the clean name still names the app and no place inside it");
        t(p("افتح ستوري عمر على الانستجرام").needsPath("افتح ستوري عمر على الانستجرام"),
                "a real place inside a real app, with a person in it, still asks");

        // a place inside an app needs the app. «افتح كول اوف ديوتي» and «افتح الرسائل اشوفها» named no app, and the
        // words left after a section word were read as a person to look for inside an app that was never named - both
        // rows went INSIDE on the set written by somebody else (21 December)
        t(!p("افتح كول اوف ديوتي").needsPath("افتح كول اوف ديوتي"), "a game name is not a place inside an app");
        t(!p("افتح الرسائل اشوفها").needsPath("افتح الرسائل اشوفها"), "and neither is the messages app with a wish after it");
        t(p("افتح كول اوف ديوتي").app.length() == 0, "no app was named in it at all");

        System.out.println(bad == 0 ? "INSIDE: PASS" : "INSIDE: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
