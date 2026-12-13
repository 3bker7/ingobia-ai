import ai.ingobia.voice.RecordExport;
import ai.ingobia.voice.RecordFile;
import ai.ingobia.voice.RecordRow;
import ai.ingobia.voice.Records;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The path a record actually takes: the engine builds the row, the store writes it, the reader reads it back.
 *
 * The defects this holds shut both lived between those steps. The store used to flatten every tab to a space while
 * writing, so nothing that was saved could be read back, and the list used to find a record by its position in a
 * list that had already dropped the unreadable lines, so one bad line made every press edit the wrong record.
 *
 * The rows here are built by the engine from his own sentences, not written by hand, because a hand-built row is
 * exactly what let both defects pass.
 */
public class RecordsPathTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] args) {
        long now = 1765584000000L;

        // --- the row the engine builds, through the store's own write transform, reads back with every field
        Records.Plan plan = Records.parse("انا دفعت 20 مواصلات");
        ok("the engine understands his sentence", plan != null && plan.lines.size() == 1);
        String row = plan == null ? "" : plan.row(0);
        ok("the row is tab separated", row.indexOf('\t') > 0);
        String stored = RecordFile.oneLine(row + "\t" + now);
        ok("the store keeps the row one line", stored.indexOf('\n') < 0);
        ok("and does not flatten its fields", stored.indexOf('\t') > 0);
        RecordRow back = RecordRow.parse(stored);
        ok("the reader reads it back", back != null);
        ok("with its amount", back != null && back.piastres == 2000);
        ok("its name in his word", back != null && back.category.equals("مواصلات"));
        ok("the sentence he said", back != null && back.source.equals("انا دفعت 20 مواصلات"));
        ok("when it was saved", back != null && back.at == now);
        ok("and the section it belongs to", back != null && back.section.equals("محفظتي"));

        // --- the ledger the list and the summary read sees the same row
        List<String> file = new ArrayList<String>();
        file.add(stored);
        Records.Ledger ledger = Records.Ledger.of(file);
        ok("the summary sees one movement", ledger.recent(50).size() == 1);
        ok("with the right amount in it", ledger.total() == 2000);
        ok("and the export writes it rather than skipping it",
                RecordExport.toJson(file, now).indexOf("\"count\":1") > 0);

        // --- a fractional amount survives the whole path too
        Records.Plan half = Records.parse("دفعت 25.50 اكل");
        String halfStored = RecordFile.oneLine(half.row(0) + "\t" + now);
        RecordRow halfBack = RecordRow.parse(halfStored);
        ok("a fractional amount reads back as itself", halfBack != null && halfBack.piastres == 2550);

        // --- a line the reader cannot parse does not shift the rows below it
        String good1 = stored;
        String bad = "not a record at all";
        String good2 = RecordFile.oneLine(Records.parse("دفعت 40 شحن").row(0) + "\t" + (now + 1000));
        Records.Ledger mixed = Records.Ledger.of(Arrays.asList(good1, bad, good2));
        List<Records.Line> shown = mixed.recent(50);
        ok("the unreadable line is not shown", shown.size() == 2);
        ok("the newest record is the one that was newest", shown.get(0).raw.equals(good2));
        ok("and the older one keeps its own line", shown.get(1).raw.equals(good1));
        ok("each record carries the line it came from", shown.get(0).piastres == 4000 && shown.get(1).piastres == 2000);

        // --- and the row he presses is the row that changes
        ok("the line on the record is the line the store holds",
                RecordFile.replace(tempFile(Arrays.asList(good1, good2)), good2,
                        RecordRow.parse(good2).with(4500, "شحن").line()));

        System.out.println("RecordsPathTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static java.io.File tempFile(List<String> rows) {
        try {
            java.io.File f = java.io.File.createTempFile("records", ".tsv");
            f.deleteOnExit();
            java.io.FileOutputStream o = new java.io.FileOutputStream(f, false);
            for (int i = 0; i < rows.size(); i++) { o.write(rows.get(i).getBytes("UTF-8")); o.write('\n'); }
            o.close();
            return f;
        } catch (Throwable t) {
            return null;
        }
    }
}
