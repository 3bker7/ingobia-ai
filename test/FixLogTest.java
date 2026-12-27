import ai.ingobia.voice.FixLog;
import ai.ingobia.voice.FixPair;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What he got wrong when he says «لأ، قلت كذا»: a program, a person, or the verb - and only two of them are saved.
 *
 * <p>main, 27 December: «لو غلط في اسم البرنامج يتعلمه، لو غلط في اسم الشخص يتعلمه، ولو غلط في الفعل نفسه («قفل» بدل
 * «شغل») فده مش حفظ — ده يتسجل كجملة غلط في ملف يتقرا بعدين». A verb saved as a name would teach the app that a wrong
 * sentence is a right one, so the verb only goes into the counted file.
 */
public class FixLogTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        // 1. which word changed
        t(FixPair.changedWord("افتح واتساب", "افتح الفيسبوك").equals("واتساب\tالفيسبوك"),
                "the word that changed is found, with what he meant beside it");
        t(FixPair.changedWord("قفل النور", "شغل النور").equals("قفل\tشغل"), "a changed verb is found too");
        t(FixPair.changedWord("افتح واتساب", "افتح  واتساب").equals(""),
                "spacing is not a correction");

        // 2. the three kinds
        t(FixPair.kind("واتساب", "الفيسبوك", false).equals(FixPair.APP), "a program name is the app case");
        t(FixPair.kind("هيدر", "هدير", true).equals(FixPair.PERSON), "a name the phone knows is the person case");
        t(FixPair.kind("قفل", "شغل", false).equals(FixPair.VERB), "a verb is the verb case, and it is not saved");

        // 3. the file: the same pair counts up and moves to the top
        List<String> lines = new ArrayList<String>();
        lines = FixLog.add(lines, FixPair.VERB, "قفل النور", "شغل النور");
        t(lines.size() == 1 && lines.get(0).endsWith("\t1"), "the first correction is one line with a count of one");
        lines = FixLog.add(lines, FixPair.APP, "افتح واتساب", "افتح الفيسبوك");
        t(lines.size() == 2 && lines.get(0).contains("الفيسبوك"), "a new correction goes to the top");
        lines = FixLog.add(lines, FixPair.VERB, "قفل النور", "شغل النور");
        t(lines.size() == 2 && lines.get(0).contains("قفل النور") && lines.get(0).endsWith("\t2"),
                "the same correction counts to two and comes back to the top - got «" + lines.get(0) + "»");

        // 4. the counts by kind: the number he reads first
        Map<String, Integer> kinds = FixLog.byKind(lines);
        t(kinds.containsKey(FixPair.VERB) && kinds.get(FixPair.VERB).intValue() == 2, "two verb corrections are counted");
        t(kinds.containsKey(FixPair.APP) && kinds.get(FixPair.APP).intValue() == 1, "and one app correction");

        // 5. the file is bounded: it is read by a person, not by a machine
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 260; i++) many = FixLog.add(many, FixPair.VERB, "جملة " + i, "جملة " + (i + 1));
        t(many.size() <= FixLog.MAX, "the file stops at its limit (" + many.size() + ")");

        // 6. a tab or a newline in what he said cannot break the file
        List<String> odd = FixLog.add(new ArrayList<String>(), FixPair.VERB, "قفل\tالنور", "شغل\nالنور");
        t(odd.size() == 1 && odd.get(0).split("\t").length == 4, "a tab or a newline in the sentence does not add a column");

        System.out.println(bad == 0 ? "PASS FixLogTest" : "FAIL FixLogTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
