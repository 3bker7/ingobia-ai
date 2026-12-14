import ai.ingobia.voice.BrainLog;
import ai.ingobia.voice.BrainStep;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The brain on disk: it survives a restart, a damaged line costs one record, a write that did not land says so, and
 * the file does not grow forever.
 */
public class BrainLogTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        File dir = Files.createTempDirectory("brain").toFile();
        File f = new File(dir, "brain.jsonl");
        BrainLog log = new BrainLog(f);

        t(log.count() == 0, "a new brain is empty");
        BrainStep read = new BrainStep(1000L, BrainStep.READ, "ذكاء اصطناعي", "https://ar.wikipedia.org/x");
        t(log.add(read), "a reading is written");
        BrainStep choose = new BrainStep(2000L, BrainStep.CHOOSE, "ذكاء اصطناعي", "")
                .choice("تعلم الآلة", 2).choice("الشبكات العصبية", 0).chosen("تعلم الآلة")
                .proof("PROVED").note("«بيتعلم» و«تعلم» نفس الجذر");
        t(log.add(choose), "a choice is written");

        // a restart reads the same records back
        BrainLog again = new BrainLog(f);
        t(again.count() == 2, "after a restart both records are there: " + again.count());
        t(again.damaged() == 0, "and nothing was damaged");
        String line = again.read().get(1);
        t(line.contains("\"chosen\":\"تعلم الآلة\""), "the chosen element is in the record");
        t(line.contains("تعلم الآلة (2)"), "and the choices carry their counts");
        t(line.contains("\"proof\":\"PROVED\""), "and what happened after it");
        t(again.countKind(BrainStep.CHOOSE) == 1, "records can be counted by kind");

        // one damaged line costs one record, not the file
        FileOutputStream out = new FileOutputStream(f, true);
        out.write("this is not json\n".getBytes(StandardCharsets.UTF_8));
        out.close();
        BrainLog withBad = new BrainLog(f);
        t(withBad.count() == 2, "the good records still read: " + withBad.count());
        t(withBad.damaged() == 1, "and the bad line is counted: " + withBad.damaged());

        // a write that cannot land says so
        BrainLog nowhere = new BrainLog(new File(new File(dir, "no-such-folder"), "brain.jsonl"));
        t(!nowhere.add(read), "a write to a folder that does not exist says it failed");

        // the cap keeps the newest and loses the oldest
        BrainLog small = new BrainLog(new File(dir, "small.jsonl"));
        for (int i = 0; i < BrainLog.MAX + 25; i++) {
            small.add(new BrainStep(i, BrainStep.READ, "p" + i, ""));
        }
        t(small.count() == BrainLog.MAX + 25, "it holds what was written: " + small.count());
        t(small.trim(), "trimming works");
        t(small.count() == BrainLog.MAX, "and keeps the newest: " + small.count());
        t(small.read().get(BrainLog.MAX - 1).contains("\"page\":\"p" + (BrainLog.MAX + 24) + "\""),
                "the last record is the last written");

        // the line itself is one JSON object with no newline in it
        String json = new BrainStep(1L, BrainStep.ANSWER, "سطر\nجديد", "").note("علامة \" و \\").json();
        t(!json.contains("\n"), "a newline in the text does not break the line");
        t(json.contains("\\n") && json.contains("\\\""), "it is escaped instead");

        System.out.println(bad == 0 ? "PASS BrainLogTest" : "FAIL BrainLogTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
