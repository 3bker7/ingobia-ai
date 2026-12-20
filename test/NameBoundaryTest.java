import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where a name ends and the message begins.
 *
 * <p>«ابعت لعبد الرحمن إني وصلت» cut the name at its first word: the message went to a contact called «عبد» and the
 * rest of the name became the message - a wrong recipient and wrong words in one breath. «إني» was not in the body
 * markers, so the name had no end and the app took one word (measured 20 December, sweeping every name the mirror
 * knows with one letter dropped, doubled and swapped, in a call and a message: 25 of 298 rows, all the two-word
 * name). The call path was never wrong: «كلم عبد الرحمن» keeps the whole name.
 *
 * <p>And the body keeps his words: «إني» is part of what he wants said, while «يقول» and «نصها» introduce it. The
 * first fix dropped «إني» and sent «وصلت», which is his sentence with a word taken out.
 *
 * <p>The sweep is the second half of this test, not new corpus rows: every name with one letter slipped either
 * keeps the name he said or goes to the phone's own contact search, and never quietly becomes a different person.
 */
public class NameBoundaryTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] PEOPLE = {"محمود", "سارة", "خالد", "أحمد", "منى", "محمد", "يوسف", "حسن", "فاطمة", "كريم",
        "نادية", "عمر", "هدير", "نور", "طارق", "سلمى", "شريف", "رانيا", "إسلام", "سعاد", "عبد الرحمن", "بابا", "ماما"};

    static Command p(String said) { return CommandParser.parse(said); }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        Command one = p("ابعت لعبد الرحمن إني وصلت");
        t("عبد الرحمن".equals(one.target), "a two-word name is the whole name: «" + one.target + "»");
        t("إني وصلت".equals(one.text), "and the message keeps his words: «" + one.text + "»");

        Command two = p("ابعت لمحمود عبد الرحمن إني وصلت");
        t("محمود عبد الرحمن".equals(two.target), "three words are all the name: «" + two.target + "»");
        t("إني وصلت".equals(two.text), "and the body is the body: «" + two.text + "»");

        Command three = p("ابعت لماما إني وصلت");
        t("ماما".equals(three.target) && "إني وصلت".equals(three.text),
                "the one-word name still works: «" + three.target + "» / «" + three.text + "»");

        Command four = p("ابعت لمحمد يقول انا جاي");
        t("محمد".equals(four.target), "«يقول» is an introducer, not part of the name: «" + four.target + "»");
        t("انا جاي".equals(four.text), "and not part of the body either: «" + four.text + "»");

        Command five = p("كلم عبد الرحمن");
        t("عبد الرحمن".equals(five.target), "a call keeps the whole name too: «" + five.target + "»");

        // the sweep: one letter slipped on every name, in a call and a message
        List<String> people = new ArrayList<String>(Arrays.asList(PEOPLE));
        int n = 0, kept = 0, becameOther = 0;
        for (String name : people) {
            for (String m : mangles(name)) {
                for (String shape : new String[]{"كلم ", "ابعت لـ "}) {
                    String said = shape + m + ("كلم ".equals(shape) ? "" : " إني وصلت");
                    Command c = p(said);
                    n++;
                    if (c == null || (c.type != Command.CALL && c.type != Command.WA_MESSAGE)) continue;
                    String target = c.target == null ? "" : c.target.trim();
                    if (target.equals(m)) { kept++; continue; }
                    boolean isOtherPerson = false;
                    for (String q : people) if (q.equals(target) && !q.equals(name)) isOtherPerson = true;
                    if (isOtherPerson) {
                        becameOther++;
                        System.out.println("     «" + said + "» became «" + target + "»");
                    }
                }
            }
        }
        t(becameOther == 0, "no name with a letter slipped becomes a different person: " + becameOther + " of " + n);
        System.out.println("     the sweep: " + n + " sentences, " + kept + " kept the name he said");

        // a title is not the person: «ابعت رسالة لكابتن حسين» was cut at «كابتن», so the note went to a contact called
        // «كابتن» with «حسين» as its text (found 20 December, sweeping every verb he uses with a person)
        String[] titles = {"كابتن", "دكتور", "أستاذ", "مهندس", "مدير"};
        String[] after = {"حسين", "أحمد", "محمود"};
        int cut = 0, n2 = 0;
        for (int i = 0; i < titles.length; i++) {
            for (int j = 0; j < after.length; j++) {
                String said = "ابعت رسالة لـ" + titles[i] + " " + after[j];
                n2++;
                Command c = p(said);
                String target = c.target == null ? "" : c.target.trim();
                if (!target.contains(after[j]) || !target.contains(titles[i])) {
                    cut++;
                    System.out.println("BAD  «" + said + "» went to «" + target + "»");
                }
            }
        }
        t(cut == 0, "a title and the name after it are one name: " + (n2 - cut) + " of " + n2 + " kept both words");
        // and with the name whole the app asks what to send, instead of handing the phone a contact it invented
        String ask = ShippedPath.detail("ابعت رسالة لـكابتن حسين");
        t(ask.contains("أبعت إيه"), "a message with no words asks what to send: " + ask);

        System.out.println(bad == 0 ? "NameBoundaryTest: PASS" : "NameBoundaryTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }

    static List<String> mangles(String w) {
        List<String> out = new ArrayList<String>();
        for (int i = 1; i < w.length() - 1; i++) out.add(w.substring(0, i) + w.substring(i + 1));
        for (int i = 1; i < w.length() - 1; i++) out.add(w.substring(0, i + 1) + w.charAt(i) + w.substring(i + 1));
        for (int i = 1; i < w.length() - 2; i++) {
            out.add(w.substring(0, i) + w.charAt(i + 1) + w.charAt(i) + w.substring(i + 2));
        }
        return out;
    }
}
