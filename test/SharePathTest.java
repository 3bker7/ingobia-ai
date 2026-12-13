import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The contract of the one press that hands the export to Ingobia, checked against the files that ship.
 *
 * This is not a phone test: it cannot press the button. What it can do is refuse the mistakes that would make
 * the button lie, which are the ones this repo has actually made before: a provider registered as exported, an
 * authority that does not match what the code builds, a file type the other app does not take, or a button
 * shown without checking that anything on the phone accepts it.
 */
public class SharePathTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String read(String path) {
        try {
            return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    public static void main(String[] args) {
        String manifest = read("AndroidManifest.xml");
        String share = read("src/ai/ingobia/voice/Share.java");
        String provider = read("src/ai/ingobia/voice/ExportProvider.java");
        String store = read("src/ai/ingobia/voice/RecordStore.java");
        String list = read("src/ai/ingobia/voice/RecordList.java");

        // --- the provider exists, serves one folder, and is not open to other apps
        ok("the export provider is registered", manifest.contains("ai.ingobia.voice.ExportProvider")
                || manifest.contains(".ExportProvider"));
        ok("its authority is the one the code builds",
                manifest.contains("android:authorities=\"ai.ingobia.voice.exports\"")
                        && provider.contains(".exports"));
        ok("it is not exported", manifest.contains("android:exported=\"false\""));
        ok("it can grant a read on one file", manifest.contains("android:grantUriPermissions=\"true\""));
        ok("it only ever opens for reading",
                provider.contains("ParcelFileDescriptor.MODE_READ_ONLY"));
        ok("a name with a slash cannot name a file", provider.contains("contains(\"/\")"));
        ok("a name with .. cannot climb out", provider.contains("contains(\"..\")"));
        ok("it serves one folder and no other", provider.contains("getExternalFilesDir(DIR)"));
        ok("what it serves is JSON", provider.contains("\"application/json\""));

        // --- the share is addressed to Ingobia and carries the type Ingobia accepts
        ok("the share goes to Ingobia's package", share.contains("com.daftar.app"));
        ok("the share carries JSON", share.contains("application/json"));
        ok("the file the phone stores is the same type",
                store.contains("\"application/json\""));
        ok("the read grant travels with the intent",
                share.contains("FLAG_GRANT_READ_URI_PERMISSION"));
        ok("it is an explicit send, not a chooser", share.contains("setPackage(INGOBIA)")
                && !share.contains("createChooser"));
        ok("availability is checked before the button exists",
                share.contains("queryIntentActivities") && list.contains("Share.available(this)"));
        ok("availability is checked again before sending", share.contains("if (!available(c))"));
        ok("a failure never says it was sent",
                share.contains("\"الملف ماتكتبش\"") && share.contains("مش قادر أفتح إنجوبيا"));
        ok("it never saves anything on the other side",
                !share.contains("insert(") && !share.contains("commit("));

        // --- the old paths are still there: the file and the sentence about where it is
        ok("the download export still exists", list.contains("طلع ملف السجل"));
        ok("the sentence about where the file is still says Downloads",
                list.contains("هتلاقيه في التنزيلات"));

        System.out.println("SharePathTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
