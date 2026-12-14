import ai.ingobia.voice.BrainLog;
import ai.ingobia.voice.BrainStep;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The brain on disk, in the shape `docs/INGOBIA-BRAIN-AR.md` §3 fixes: it survives a restart, a damaged line costs
 * one record, a write that did not land says so, the caps say when they cut, and a secret is never written.
 */
public class BrainLogTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static BrainStep step(int n) {
        return new BrainStep("chain-1", n, 1000L + n, "com.android.chrome", "sig-" + n);
    }

    public static void main(String[] a) throws Exception {
        File dir = Files.createTempDirectory("brain").toFile();
        File f = new File(dir, "brain.jsonl");
        BrainLog log = new BrainLog(f);
        t(log.count() == 0, "a new brain is empty");

        BrainStep one = step(1).read("ذكاء اصطناعي صفحة فيها كلام كتير").his("اقرا عن الذكاء الاصطناعي")
                .touchable("link-1", "تعلم الآلة", "زرار").option("تعلم الآلة (2)").option("الشبكات العصبية")
                .chose("تعلم الآلة", "«بيتعلم» و«تعلم» نفس الجذر")
                .outcome(BrainStep.CONFIRMED, "sig-2").version(89);
        t(log.add(one), "a step is written");

        // a restart reads it back, with the document's fields
        BrainLog again = new BrainLog(f);
        t(again.count() == 1, "after a restart the record is there");
        t(again.damaged() == 0, "and nothing was damaged");
        String line = again.read().get(0);
        String[] need = {"\"chain\":\"chain-1\"", "\"step\":1", "\"pkg\":\"com.android.chrome\"",
                "\"screen\":\"sig-1\"", "\"choice\":\"تعلم الآلة\"", "\"outcome\":\"اتأكد\"",
                "\"after\":\"sig-2\"", "\"ver\":89", "\"cut\":0"};
        for (int i = 0; i < need.length; i++) t(line.contains(need[i]), "the record carries " + need[i]);
        t(line.contains("\"read\":\"ذكاء اصطناعي"), "and the screen as it was read");
        t(line.contains("تعلم الآلة|زرار"), "and the touchable as id|word|role, with no coordinates");
        t(again.countChain("chain-1") == 1, "records can be counted by chain");

        // the caps say when they cut
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 3000; i++) longText.append('ك');
        BrainStep cut = step(2).read(longText.toString()).his(longText.toString());
        t(cut.read.length() == BrainStep.MAX_READ, "the screen is capped: " + cut.read.length());
        t(cut.said.length() == BrainStep.MAX_SAID, "and his words are capped");
        t(cut.json().contains("\"cut\":1"), "and the record says it was cut");

        // forty touchables at most
        BrainStep many = step(3);
        for (int i = 0; i < 60; i++) many.touchable("id" + i, "كلمة" + i, "زرار");
        t(many.nodes.size() == BrainStep.MAX_NODES, "at most forty touchables are kept: " + many.nodes.size());

        // a secret is never written, only its kind
        t(BrainStep.mask("1234", "password").equals("***:password"), "a password becomes a mask and a kind");
        t(!BrainStep.mask("4111111111111111", "card").contains("4111"), "and a card number is not in the line");

        // one damaged line costs one record, not the file
        FileOutputStream out = new FileOutputStream(f, true);
        out.write("this is not json\n".getBytes(StandardCharsets.UTF_8));
        out.close();
        BrainLog withBad = new BrainLog(f);
        t(withBad.count() == 1, "the good record still reads");
        t(withBad.damaged() == 1, "and the bad line is counted");

        // a write that cannot land says so
        BrainLog nowhere = new BrainLog(new File(new File(dir, "no-such-folder"), "brain.jsonl"));
        t(!nowhere.add(one), "a write to a folder that does not exist says it failed");

        // the cap keeps the newest
        BrainLog small = new BrainLog(new File(dir, "small.jsonl"));
        for (int i = 0; i < BrainLog.MAX + 25; i++) small.add(step(i));
        t(small.trim(), "trimming works");
        t(small.count() == BrainLog.MAX, "and keeps the newest: " + small.count());
        t(small.read().get(BrainLog.MAX - 1).contains("\"step\":" + (BrainLog.MAX + 24)), "the last is the last written");

        // one JSON object, no newline inside
        String json = step(4).read("سطر\nجديد").chose("علامة \" و \\", "").json();
        t(!json.contains("\n"), "a newline in the text does not break the line");
        t(json.contains("\\n") && json.contains("\\\""), "it is escaped instead");

        System.out.println(bad == 0 ? "PASS BrainLogTest" : "FAIL BrainLogTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
