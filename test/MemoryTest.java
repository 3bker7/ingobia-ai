import ai.ingobia.voice.BrainStep;
import ai.ingobia.voice.Memory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The memory: a vector per recorded step, the nearest steps for a question, and the honest «مالقيتش» when nothing is
 * close enough.
 */
public class MemoryTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String line(String pkg, String read, String choice, String outcome, String... options) {
        BrainStep s = new BrainStep("chain-1", 1, 1000L, pkg, "sig");
        s.read(read).chose(choice, "").outcome(outcome, "");
        for (int i = 0; i < options.length; i++) s.option(options[i]);
        return s.json();
    }

    public static void main(String[] a) {
        List<String> lines = new ArrayList<String>();
        lines.add(line("com.android.chrome", "صفحة بحث فيها كلمة الذكاء الاصطناعي", "تعلم الآلة",
                BrainStep.CONFIRMED, "تعلم الآلة", "الشبكات العصبية"));
        lines.add(line("com.whatsapp", "محادثة فيها زر ارسال", "ارسال", BrainStep.CONFIRMED, "ارسال"));
        lines.add(line("com.android.chrome", "صفحة فيها خانة كتابة", "اكتب", BrainStep.FAILED, "اكتب"));

        List<Memory.Item> index = Memory.index(lines);
        t(index.size() == 3, "every recorded step is indexed: " + index.size());
        t(index.get(0).description.startsWith("في تطبيق com.android.chrome"), "the description is the document's shape");

        // a question about the same thing finds the step, and says how close
        String recall = Memory.recall(index, "متصفح صفحة بحث الذكاء الاصطناعي تعلم الآلة");
        t(recall.contains("تعلم الآلة"), "it recalls the browser step: " + recall);
        t(recall.contains("تشابه"), "and says how close it was");
        t(!recall.contains("واتساب"), "and it is not the messaging step");

        // a question about something never recorded says so
        String none = Memory.recall(index, "مباراة الكورة في الاستاد");
        t(none.contains("مالقيتش"), "a question with nothing near it says so: " + none);

        // the nearest list respects the threshold and the count
        t(Memory.nearest(index, "ارسال رسالة واتساب", 3).size() <= 3, "at most what was asked for");
        t(Memory.nearest(index, "xyzzy", 3).isEmpty(), "and nothing below the threshold is returned");

        // a vector is normalised, so the comparison is a cosine
        double[] v = Memory.vector("كلمة كلمة تانية");
        double len = 0;
        for (int i = 0; i < v.length; i++) len += v[i] * v[i];
        t(Math.abs(Math.sqrt(len) - 1.0) < 0.001, "a vector has length one: " + Math.sqrt(len));
        t(v.length == Memory.DIMS, "and it has the document's 384 numbers");

        // the same words in a different order are the same vector
        t(Memory.cosine(Memory.vector("تعلم الآلة الذكاء"), Memory.vector("الذكاء تعلم الآلة")) > 0.99,
                "word order does not change what it is close to");

        // a damaged line is skipped, not indexed as nothing
        List<String> mixed = new ArrayList<String>(lines);
        mixed.add("not json at all");
        t(Memory.index(mixed).size() == 3, "a damaged line is skipped");

        System.out.println(bad == 0 ? "PASS MemoryTest" : "FAIL MemoryTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
