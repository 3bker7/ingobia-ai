import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Split;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The words of a status are the words he said, and a second request is not part of them.
 *
 * <p>The phone, 22 December, rows 69-73: «انشر بالتوفيق للجميع في الحالة وشغل الانستجرام» posted a WhatsApp status
 * whose text was «وشغل الانستجرام» - the second request as the status body - and dropped the open. Two defects in one
 * sentence: the body came before the status word and was thrown away, and everything after it was taken as the body.
 * A status that has left the phone cannot be taken back, so the body is read on both sides of the status word, cut
 * where a second request begins, and left empty (which asks «أنشر إيه؟») when the app cannot tell them apart.
 */
public class StatusBodyTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    static String text(String said) {
        Command c = CommandParser.parse(said);
        return c == null || c.text == null ? "" : c.text.trim();
    }

    public static void main(String[] args) throws Exception {
        // 1. the four rows the phone measured: the second request is never the body
        String[] family = {
                "انشر بالتوفيق للجميع في الحالة وشغل الانستجرام",
                "انشر تصبح على خير في الحالة وشغل لينكد ان",
                "انشر ربنا يحفظكم في الحالة وشغل الماسنجر",
                "انشر يوم سعيد في الحالة وشغل فيسبوك لايت"};
        for (int i = 0; i < family.length; i++) {
            String s = family[i];
            String body = text(s);
            ok("two requests are seen as two: «" + s + "»", Split.secondRequest(s));
            ok("the second request is not the status body: «" + s + "» -> «" + body + "»",
                    !body.contains("شغل") && !body.contains("انستجرام") && !body.contains("لينكد")
                            && !body.contains("ماسنجر") && !body.contains("فيسبوك"));
        }

        // 2. the body before the status word is the body, and it is no longer lost
        ok("the body before the status word is read: «انشر بالتوفيق للجميع في الحالة»",
                "بالتوفيق للجميع".equals(text("انشر بالتوفيق للجميع في الحالة")));
        // 3. and the shape that always worked still works
        ok("the body after the status word is read: «انشر حالة بالتوفيق للجميع»",
                "بالتوفيق للجميع".equals(text("انشر حالة بالتوفيق للجميع")));
        // 3b. the second request can be the first word of the stretch after the status word
        ok("a request joined to the status word is not the body: «انشر في الحالة وشغل الانستجرام»",
                text("انشر في الحالة وشغل الانستجرام").length() == 0);
        // 3c. and the words of the first request are never taken as the body of the status in the second
        ok("the first request is not the status body: «افتح واتساب وانشر الحالة صلي على النبي»",
                "صلي على النبي".equals(text("افتح واتساب وانشر الحالة صلي على النبي")));
        // 4. a status with no words at all still asks instead of posting an empty one
        ok("a status with nothing to post is empty, and the app asks: «انشر حالة في الواتساب»",
                text("انشر حالة في الواتساب").length() == 0);

        // 5. the corpus: no status body in any row carries a second request
        int statuses = 0, carrying = 0;
        java.util.List<String> lines = Files.readAllLines(Paths.get("data/corpus/heldout.tsv"), StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String said = f[2].trim();
            Command c = CommandParser.parse(said);
            if (c == null || c.type != Command.WA_STATUS) continue;
            statuses++;
            String body = c.text == null ? "" : c.text.trim();
            if (body.length() == 0) continue;
            // the body must be the words of the status, so a second request cannot be inside it
            String cut = Split.beforeSecond(body);
            if (!cut.equals(body)) {
                carrying++;
                System.out.println("SECOND REQUEST IN THE BODY, row " + (i + 1) + ": «" + said + "» -> «" + body + "»");
            }
        }
        ok("no status body in the corpus carries a second request (" + statuses + " status rows)", carrying == 0);
        ok("the corpus has status rows to check", statuses > 10);

        System.out.println("StatusBodyTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
