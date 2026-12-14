import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The one piece of outside work in this app carries its notice, in the repository and on the screen.
 *
 * <p>Apache 2.0 section 4 requires the licence and the notices to travel with a redistribution. The OCR model is the
 * only thing here we did not make (plan row 27, docs/VULN-SCAN.md), so this test is what keeps the notice from
 * quietly disappearing: the licence text must be in the tree, the notices must name the project, and the app must
 * have a line it can show.
 */
public final class ThirdPartyNoticeTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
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

    static String read(String rel) {
        try {
            return new String(Files.readAllBytes(new File(root(), rel).toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) {
            return "";
        }
    }

    public static void main(String[] a) {
        String licence = read("docs/THIRD-PARTY-APACHE-2.0.txt");
        ok("the Apache 2.0 text ships with the app", licence.indexOf("Apache License") >= 0
                && licence.indexOf("Version 2.0") >= 0);
        String notices = read("docs/THIRD-PARTY-NOTICES.md");
        ok("the notices name the project the model comes from",
                notices.indexOf("tesseract-ocr/tessdata_fast") >= 0);
        ok("and say what the app does with it", notices.indexOf("PictureRead") >= 0);
        String picture = read("src/ai/ingobia/voice/PictureRead.java");
        ok("the app has a line it can show him", picture.indexOf("OCR_ATTRIBUTION") >= 0);
        ok("and that line names the project and the licence",
                picture.indexOf("Tesseract") >= 0 && picture.indexOf("Apache") >= 0);
        ok("and the app actually shows it where the engine is offered",
                read("src/ai/ingobia/voice/RecordList.java").indexOf("PictureRead.OCR_ATTRIBUTION") >= 0);
        ok("no licence was added for the app's own code on his behalf",
                !new File(root(), "LICENSE").isFile());

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
