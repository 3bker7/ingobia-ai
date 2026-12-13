import ai.ingobia.voice.RecordExport;
import ai.ingobia.voice.RecordRow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The records as the document Ingobia will be handed.
 *
 * The store here is shaped the way his sections are shaped, and this is the file that carries a record across
 * without losing which section it belongs to, what he said, or whether he corrected it. The import itself is the
 * other app's work; this test is about the document being one an importer can read without guessing.
 */
public class RecordExportTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String row(String kind, long piastres, String cat, String when, boolean edited, String source, long at) {
        return kind + "\t" + piastres + "\t" + cat + "\t" + when + "\t" + (edited ? "1" : "0") + "\t" + source
                + "\t" + at;
    }

    public static void main(String[] args) {


        long at = 1765584000000L;
        // --- where the file goes: the phone's Downloads from Android 10, the app folder below it
        ok("Android 9 keeps the app folder", RecordExport.whereFor(28) == RecordExport.Where.APP_FOLDER);
        ok("Android 10 goes to the phone's Downloads", RecordExport.whereFor(29) == RecordExport.Where.DOWNLOADS);
        ok("Android 13 goes to the phone's Downloads", RecordExport.whereFor(33) == RecordExport.Where.DOWNLOADS);
        ok("Android 14 goes to the phone's Downloads", RecordExport.whereFor(34) == RecordExport.Where.DOWNLOADS);
        ok("his phone (Android 9) never asks for a storage permission",
                RecordExport.whereFor(28) != RecordExport.Where.DOWNLOADS);

        // --- what actually gets written: the bytes the Downloads route hands the phone are the document itself,
        // --- read back and counted, not a string this test made up
        java.util.List<String> exportRows = new ArrayList<String>();
        exportRows.add(row("EXPENSE", 2000, "مواصلات", "", false, "انا دفعت 20 مواصلات", at));
        exportRows.add(row("BILL", 24050, "كهربا", "الشهر ده", false, "فاتورة كهربا", at));
        exportRows.add("سطر مكسور");
        java.io.ByteArrayOutputStream sink = new java.io.ByteArrayOutputStream();
        int written = -1;
        try { written = RecordExport.write(sink, exportRows, at); } catch (Exception e) { }
        String doc = new String(sink.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        ok("the writer produced bytes", written > 0);
        ok("what it wrote is the document, byte for byte", doc.equals(RecordExport.toJson(exportRows, at)));
        ok("the two readable rows are in it", doc.contains("\"count\":2"));
        ok("the row that cannot be read is counted, not invented", doc.contains("\"skipped\":1"));
        ok("the file says where it came from", doc.contains("\"from\":\"ingobia-ai\""));
        ok("the version an importer checks is in it", doc.contains("\"version\":" + RecordExport.VERSION));
        ok("an amount is in piastres, not pounds", doc.contains("\"amount_piastres\":24050"));
        ok("what he said is in it word for word", doc.contains("انا دفعت 20 مواصلات"));
        ok("the bytes reported are the bytes written", written == sink.toByteArray().length);
        ok("a file name is dated the way he reads dates",
                RecordExport.fileName(at).equals("ingobia-ai-records-20251213.json"));

        // --- a record carries the section it belongs to, and an old row gets the same one as a new row
        RecordRow movement = RecordRow.parse(row("EXPENSE", 2000, "مواصلات", "", false, "انا دفعت 20 مواصلات", at));
        RecordRow bill = RecordRow.parse(row("BILL", 24050, "كهربا", "الشهر ده", false, "فاتورة كهربا", at));
        RecordRow installment = RecordRow.parse(row("INSTALLMENT", 50000, "قسط", "بكرة", false, "قسط العربية", at));
        ok("a movement is in the wallet section", movement != null && movement.section.equals("محفظتي"));
        ok("a bill is in the bills section", bill != null && bill.section.equals("فواتيري"));
        ok("an installment is in the installments section", installment != null && installment.section.equals("أقساطي"));
        ok("a row written with a section keeps it",
                RecordRow.parse(row("EXPENSE", 2000, "أكل", "", false, "اكل", at) + "\tمحفظتي") != null);
        RecordRow named = RecordRow.parse(row("EXPENSE", 2000, "أكل", "", false, "اكل", at) + "\tفواتيري");
        ok("and the stored section wins over the kind when it is there",
                named != null && named.section.equals("فواتيري"));
        ok("a correction keeps the section",
                movement != null && movement.with(2500, "أكل").section.equals("محفظتي"));

        // --- the document
        List<String> rows = Arrays.asList(
                row("EXPENSE", 2000, "مواصلات", "", false, "انا دفعت 20 مواصلات", at),
                row("BILL", 24050, "كهربا", "الشهر ده", false, "فاتورة كهربا", at + 1000),
                "this row is not a record");
        String json = RecordExport.toJson(rows, at + 5000);
        ok("it says what it is", json.indexOf("\"format\":\"ingobia-records\"") > 0);
        ok("and which version", json.indexOf("\"version\":" + RecordExport.VERSION) > 0);
        ok("and where it came from", json.indexOf("\"from\":\"ingobia-ai\"") > 0);
        ok("it counts what it wrote", json.indexOf("\"count\":2") > 0);
        ok("and what it could not read, rather than inventing it", json.indexOf("\"skipped\":1") > 0);
        ok("a record carries its section", json.indexOf("\"section\":\"محفظتي\"") > 0
                && json.indexOf("\"section\":\"فواتيري\"") > 0);
        ok("its amount in piastres", json.indexOf("\"amount_piastres\":24050") > 0);
        ok("the sentence he said", json.indexOf("\"source\":\"انا دفعت 20 مواصلات\"") > 0);
        ok("whether he corrected it", json.indexOf("\"edited\":false") > 0);
        ok("and when it was saved", json.indexOf("\"saved_at\":" + at) > 0);
        ok("the unreadable row is not in the document", json.indexOf("this row is not a record") < 0);
        ok("every record has an id", json.indexOf("\"id\":\"") > 0);

        // --- the id is the record's own content, so exporting twice gives an importer the same ids
        String once = RecordExport.toJson(Arrays.asList(rows.get(0)), at);
        String twice = RecordExport.toJson(Arrays.asList(rows.get(0)), at);
        ok("the same record exports to the same id", once.equals(twice));

        // --- nothing to export is still a document an importer can read
        String empty = RecordExport.toJson(new ArrayList<String>(), at);
        ok("an empty export is a document", empty.indexOf("\"count\":0") > 0);
        ok("with an empty list, not a missing one", empty.indexOf("\"records\":[") > 0);
        ok("and no crash on no rows at all", RecordExport.toJson(null, at).length() > 0);

        // --- the text cannot break the document
        String tricky = row("EXPENSE", 100, "قول \"كده\"", "", false, "سطر\nجديد\tوفيه تاب", at);
        String q = RecordExport.toJson(Arrays.asList(tricky), at);
        ok("a quote in his words is escaped", q.indexOf("\\\"") > 0);
        ok("a newline becomes one line", q.indexOf("\"source\":\"سطر\\nجديد وفيه تاب\"") > 0
                || q.indexOf("\\n") > 0);

        // --- the file is named by the day, so two exports in one day do not pile up under one name forever
        String name = RecordExport.fileName(at);
        ok("the file name says what it is", name.startsWith("ingobia-ai-records-"));
        ok("and ends as json", name.endsWith(".json"));

        System.out.println("RecordExportTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
