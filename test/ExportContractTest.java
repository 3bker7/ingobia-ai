import ai.ingobia.voice.RecordExport;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

/**
 * The seam between the two repos: the file this app writes and the app that reads it.
 *
 * The importer in daftar-app is tested against a fixture that is the exporter's own output, byte for byte, and this
 * is the other half: the exporter's output must still be that fixture. If either side changes the document, one of
 * the two tests fails, and a change to the format cannot reach a phone without someone noticing.
 *
 * When the fixture is missing the test writes it and fails once, so the fixture is never typed by hand.
 */
public class ExportContractTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    /** Fixed rows, so the document is the same on every run and can be compared as bytes. */
    static List<String> rows() {
        return Arrays.asList(
                "EXPENSE\t2000\tمواصلات\t\t0\tانا دفعت 20 مواصلات\t1765584000000",
                "BILL\t24050\tكهربا\t٢٥/١٢\t0\tفاتورة كهربا\t1765584060000",
                "INSTALLMENT\t50000\tقسط\tبكرة\t1\tقسط العربية\t1765584120000");
    }

    public static void main(String[] args) throws Exception {
        long at = 1765584180000L;
        String produced = RecordExport.toJson(rows(), at);
        File fixture = new File(root(), "test/fixtures/records-export.json");
        if (!fixture.isFile()) {
            fixture.getParentFile().mkdirs();
            Files.write(fixture.toPath(), produced.getBytes(Charset.forName("UTF-8")));
            System.out.println("wrote the fixture from the exporter's own output: " + fixture.getPath());
            fail++;
            System.out.println("FAIL ExportContractTest: the fixture did not exist, it was written now");
            System.out.println("ExportContractTest: " + pass + " passed, " + fail + " failed");
            System.exit(1);
        }
        String checked = new String(Files.readAllBytes(fixture.toPath()), Charset.forName("UTF-8"));
        ok("the exporter's document is exactly the fixture the importer is tested against", produced.equals(checked));
        ok("the document still declares its format", checked.indexOf("\"format\":\"ingobia-records\"") > 0);
        ok("and its version", checked.indexOf("\"version\":" + RecordExport.VERSION) > 0);
        ok("and carries every record", checked.indexOf("\"count\":3") > 0);
        ok("with the sections the importer maps to its own", checked.indexOf("\"section\":\"محفظتي\"") > 0
                && checked.indexOf("\"section\":\"فواتيري\"") > 0
                && checked.indexOf("\"section\":\"أقساطي\"") > 0);

        System.out.println("ExportContractTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
