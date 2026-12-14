import ai.ingobia.voice.RecordEdit;
import ai.ingobia.voice.RecordFile;
import ai.ingobia.voice.RecordRow;
import ai.ingobia.voice.Records;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Correcting one record he already saved, and removing one, with nothing touched before he confirms.
 *
 * A wrong number saved is the first thing he would hit, so the rules matter more here than at recording time: the
 * amount is still never invented, a correction keeps the sentence the record came from, the row that changes is
 * the row he pressed (matched on the row, not on a position in a list that is shown in another order), and a
 * failed write leaves the file exactly as it was.
 */
public class RecordEditTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String row(String kind, long piastres, String cat, String when, boolean edited, String source, long at) {
        return kind + "\t" + piastres + "\t" + cat + "\t" + when + "\t" + (edited ? "1" : "0") + "\t" + source + "\t" + at;
    }

    static File file(List<String> rows) throws Exception {
        File f = File.createTempFile("records", ".tsv");
        f.deleteOnExit();
        FileOutputStream o = new FileOutputStream(f, false);
        OutputStreamWriter w = new OutputStreamWriter(o, StandardCharsets.UTF_8);
        for (int i = 0; i < rows.size(); i++) { w.write(rows.get(i)); w.write("\n"); }
        w.close();
        return f;
    }

    static List<String> lines(File f) throws Exception {
        java.io.BufferedReader r = new java.io.BufferedReader(
                new java.io.InputStreamReader(new java.io.FileInputStream(f), StandardCharsets.UTF_8));
        List<String> out = new ArrayList<String>();
        String line;
        while ((line = r.readLine()) != null) if (line.trim().length() > 0) out.add(line);
        r.close();
        return out;
    }

    /** The file operations the store uses, which take a File so they can be run without a phone. */
    static boolean replace(File f, String oldLine, String newLine) {
        return RecordFile.replace(f, oldLine, newLine);
    }

    static boolean drop(File f, String line) {
        return RecordFile.drop(f, line);
    }

    public static void main(String[] args) throws Exception {
        long at = 1765584000000L;
        String original = row("EXPENSE", 2000, "مواصلات", "", false, "انا دفعت 20 مواصلات", at);
        RecordRow r = RecordRow.parse(original);
        ok("a stored row reads back", r != null);
        ok("with its amount in piastres", r != null && r.piastres == 2000);
        ok("its name in his word", r != null && r.category.equals("مواصلات"));
        ok("the sentence it came from", r != null && r.source.equals("انا دفعت 20 مواصلات"));
        ok("and when it was saved", r != null && r.at == at);
        ok("and it is not marked edited", r != null && !r.edited);
        ok("the row it came from is written back unchanged", r != null && r.line().equals(original));

        // --- a correction changes the two things he may correct, and nothing else
        RecordEdit.Out fixed = RecordEdit.change(r, 2500, "أكل");
        ok("a correction produces a new row", fixed.ok && fixed.line.length() > 0);
        RecordRow after = RecordRow.parse(fixed.line);
        ok("with the new amount", after != null && after.piastres == 2500);
        ok("the new name", after != null && after.category.equals("أكل"));
        ok("marked as corrected by him", after != null && after.edited);
        ok("keeping the sentence he said", after != null && after.source.equals("انا دفعت 20 مواصلات"));
        ok("keeping when it was saved", after != null && after.at == at);
        ok("keeping what kind of record it is", after != null && after.kind.equals("EXPENSE"));
        ok("and the sentence to confirm names both the old and the new",
                fixed.said.indexOf("٢٥") >= 0 && fixed.said.indexOf("مواصلات") >= 0 && fixed.said.indexOf("أكل") >= 0);

        // --- an amount is still never invented, and a name is still needed
        // the confirmation has to say WHICH row, not what kind of row: «٢٠ جنيه مواصلات» happens three times a
        // week, and a screen with thirty of them cannot ask «تحذف الحركة؟»
        String sentenceOne = RecordEdit.remove(r).said;
        // the same record saved three days later, read from its own stored line the way the screen reads it
        String[] cols = r.line().split("\t", -1);
        cols[6] = String.valueOf(at + 3L * 86400000L);
        RecordRow otherDay = RecordRow.parse(String.join("\t", cols));
        String sentenceTwo = RecordEdit.remove(otherDay).said;
        ok("the sentence he confirms names the row and its day: " + sentenceOne, sentenceOne.contains("مواصلات")
                && sentenceOne.contains(Records.day(at)));
        ok("two rows with the same name on different days read differently",
                !sentenceOne.equals(sentenceTwo));
        ok("an amount of zero is refused", !RecordEdit.change(r, 0, "أكل").ok);
        ok("a negative amount is refused", !RecordEdit.change(r, -5, "أكل").ok);
        ok("a blank name is refused", !RecordEdit.change(r, 2500, "  ").ok);
        ok("a missing row is refused", !RecordEdit.change(null, 2500, "أكل").ok);
        ok("and every refusal says nothing changed", RecordEdit.change(r, 0, "أكل").said.indexOf("مفيش حاجة") >= 0);

        // --- removing one record has its own sentence, and says it cannot be undone
        RecordEdit.Out gone = RecordEdit.remove(r);
        ok("removing is offered", gone.ok);
        ok("with a sentence naming what goes", gone.said.indexOf("مواصلات") >= 0);
        ok("and that it cannot be undone", gone.said.indexOf("مش هينفع") >= 0);
        ok("a missing row cannot be removed", !RecordEdit.remove(null).ok);

        // --- the store: the row he pressed changes, the others do not move
        String a = row("EXPENSE", 2000, "مواصلات", "", false, "انا دفعت 20 مواصلات", at);
        String b = row("BILL", 40000, "كهربا", "الشهر ده", false, "ضيفها فاتورة كهربا", at + 1000);
        String cRow = row("INSTALLMENT", 50000, "قسط", "بكرة", false, "قسط العربية بكرة", at + 2000);
        File f = file(java.util.Arrays.asList(a, b, cRow));
        ok("the file starts with three rows", lines(f).size() == 3);
        ok("a correction lands on the row he pressed", replace(f, b, RecordRow.parse(b).with(42000, "كهربا").line()));
        List<String> now = lines(f);
        ok("and the file still has three rows", now.size() == 3);
        ok("with the other two untouched", now.get(0).equals(a) && now.get(2).equals(cRow));
        RecordRow changed = RecordRow.parse(now.get(1));
        ok("and the corrected amount in place", changed != null && changed.piastres == 42000);
        ok("marked as corrected", changed != null && changed.edited);

        ok("a row that is not there changes nothing", !replace(f, "not a row", "neither"));
        ok("and the file is untouched by it", lines(f).size() == 3);

        ok("removing the row he pressed works", drop(f, a));
        ok("the file is one row shorter", lines(f).size() == 2);
        // b was corrected in the step above, so the row that is left is its corrected form, not the original
        ok("and the right row went", lines(f).get(0).equals(RecordRow.parse(b).with(42000, "كهربا").line()));
        ok("a row that is not there removes nothing", !drop(f, a));
        ok("and the file is still two rows", lines(f).size() == 2);
        ok("an empty file is not a crash", !replace(file(new ArrayList<String>()), a, b));

        // --- the amount he types is read by the engine's parser, so a fractional amount is not multiplied by 100
        ok("a whole amount he types is read", RecordEdit.amount("25") == 2500);
        ok("his numerals too", RecordEdit.amount("٢٥") == 2500);
        ok("a fractional amount keeps its piastres", RecordEdit.amount("٢٥٫٥٠") == 2550);
        ok("with a dot as well", RecordEdit.amount("25.50") == 2550);
        ok("and the text the box is filled with round trips", RecordEdit.amount("٢٥٫٥٠") == 2550);
        ok("nothing typed is a refusal", RecordEdit.amount("") == -1);
        ok("letters are a refusal", RecordEdit.amount("مبلغ") == -1);

        System.out.println("RecordEditTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
