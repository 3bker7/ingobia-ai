import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The patch directory stays small enough for the site to publish.
 *
 * <p>Main's ruling, 21 December: the published site stopped building because every release left its own patch set
 * behind (780 files, 531 MB, and the site passed GitHub Pages' limit with nothing but «Page build failed» to say so).
 * The window lives in tools/patch_window.py; this test makes sure the number it protects stays under the cap, and that
 * every patch the manifest names is actually there.
 */
public class PatchSizeTest {

    static final long MAX_MB = 400;

    static int passed = 0, failed = 0;

    static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        File dir = new File("patches");
        long bytes = 0;
        int files = 0;
        File[] list = dir.listFiles();
        if (list != null) {
            for (int i = 0; i < list.length; i++) {
                if (!list[i].getName().endsWith(".bin")) continue;
                files++;
                bytes += list[i].length();
            }
        }
        long mb = bytes / (1024 * 1024);
        check("the patch directory is under " + MAX_MB + " MB (" + mb + " MB, " + files + " files)", mb < MAX_MB);
        check("the patch matrix is a window, not the whole history (" + files + " files)", files <= 12);

        String v = new String(Files.readAllBytes(Paths.get("version.json")), StandardCharsets.UTF_8);
        int named = 0;
        int missing = 0;
        int from = 0;
        while ((from = v.indexOf("\"fromCode\"", from)) >= 0) {
            int colon = v.indexOf(':', from);
            int comma = v.indexOf(',', colon);
            String code = v.substring(colon + 1, comma).trim();
            named++;
            File f = new File("patches/" + code + "-" + versionCode(v) + ".bin");
            if (!f.exists()) missing++;
            from = comma;
        }
        check("every patch the manifest names is on disk (" + named + " named, " + missing + " missing)", missing == 0);
        System.out.println("PatchSizeTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static String versionCode(String v) {
        int i = v.indexOf("\"versionCode\"");
        int colon = v.indexOf(':', i);
        int comma = v.indexOf(',', colon);
        return v.substring(colon + 1, comma).trim();
    }
}
