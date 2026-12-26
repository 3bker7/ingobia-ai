import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.ShippedPath;

/**
 * «ابعت رسالة لماما على واتساب» (main, 26 December): the four sentences the gate read on the real send path.
 *
 * <p>The channel word was the message («واتساب»)، the name after a family word was the message («سامي»)، and a kind
 * of message was the recipient («رابط»، «صوت»). The rule is one: a word that names a channel or a kind of thing is
 * never the person and never the words. The guard walks the app's own channel table, so a word added to it later is
 * covered without a new line here.
 */
public final class SendChannelTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ai.ingobia.voice.KnownApps.load("assets/apps.tsv");

        String[][] four = {
            {"ابعت رسالة لماما على واتساب", "ماما", ""},
            {"ابعت واتساب لعمي سامي", "عمي سامي", ""},
            {"ابعت رابط لمحمد", "محمد", ""},
            {"ابعت صوت لأحمد", "أحمد", ""},
        };
        for (int i = 0; i < four.length; i++) {
            Command c = CommandParser.parse(four[i][0]);
            ok("«" + four[i][0] + "» goes to " + four[i][1] + " (was «" + (c == null ? "" : c.target) + "»)",
                    c != null && four[i][1].equals(c.target));
            ok("and the words are «" + four[i][2] + "» (was «" + (c == null ? "" : c.text) + "»)",
                    c != null && four[i][2].equals(c.text == null ? "" : c.text.trim()));
        }
        // THE REQUEST FORM OF THE SAME VERB (26 December): «ممكن تبعت لطارق رسالة» named its recipient and the app
        // asked «أبعت لمين، وأقول إيه؟» - the trigger table held the bare verb only, so the noun «رسالة» at the end
        // became the trigger and the name search started after it. The recipient and the question are both checked,
        // because finding the name and then asking who it is was the shape of the defect.
        String[] tForms = {
            "ممكن تبعت لطارق رسالة", "عايز تبعت لطارق رسالة", "لو سمحت تبعت لطارق رسالة",
            "ممكن تبعت رسالة لطارق", "ممكن تبعت لـنور رسالة", "ممكن تبعت لـمراتي رسالة",
        };
        for (int i = 0; i < tForms.length; i++) {
            Command c = CommandParser.parse(tForms[i]);
            String to = c == null || c.target == null ? "" : c.target.trim();
            ok("«" + tForms[i] + "» keeps its recipient (was «" + to + "»)",
                    to.length() > 0 && !to.equals("رسالة") && !to.equals("رساله"));
            String[] said = new String[2];
            ShippedPath.act(tForms[i], true, true, said);
            String line = said[0] == null ? "" : said[0].trim();
            String name = c == null || c.target == null ? "" : c.target.trim();
            ok("and asks only for the words it is missing, and names the person it understood (said «" + line + "»)",
                    line.equals("أبعت إيه ل" + name + "؟"));
        }

        Command plain = CommandParser.parse("ابعت رسالة لمحمد فيها اني جاي");
        ok("a plain message keeps its recipient and its words",
                plain != null && "محمد".equals(plain.target) && plain.text != null && plain.text.contains("اني جاي"));

        int checked = 0;
        for (int i = 0; i < CommandParser.CHANNEL.length; i++) {
            String w = CommandParser.CHANNEL[i];
            String[] shapes = {"ابعت " + w + " لمحمد", "ابعت رسالة لمحمد " + w, "ابعت لمحمد " + w};
            for (int k = 0; k < shapes.length; k++) {
                Command c = CommandParser.parse(shapes[k]);
                checked++;
                String to = c == null || c.target == null ? "" : c.target.trim();
                ok("«" + shapes[k] + "» does not make «" + w + "» the person (was «" + to + "»)",
                        !to.equals(w) && !to.endsWith(" " + w));
                String body = c == null || c.text == null ? "" : c.text.trim();
                ok("and does not put it in the words (was «" + body + "»)", !body.equals(w));
            }
        }
        ok("the rule ran over the channel table (" + checked + " checks)", checked > 60);

        System.out.println("SendChannelTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
