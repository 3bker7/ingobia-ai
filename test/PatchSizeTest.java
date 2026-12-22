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

    static final long MAX_MB = 100;

    /** The tree without .git and without the published binaries: main's ruling, 21 December, is that this stays
     *  small enough that a release adds a few megabytes, not fifteen. */
    static final long TREE_MAX_MB = 300;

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
        // THE CODE BRANCH KEEPS NO PATCH FILE (the site is published from its own branch), so on a runner every one
        // of them is "missing" and this check made the ci job red for a property that only exists where the release
        // is built. It still bites where the files are: on the release machine a manifest that names a patch the tree
        // does not have is a broken release, and the site itself is checked by patch_gate, which rebuilds every patch.
        boolean anyPatchInTree = new File("patches").isDirectory();
        if (anyPatchInTree) {
            check("every patch the manifest names is on disk (" + named + " named, " + missing + " missing)",
                    missing == 0);
        } else {
            System.out.println("patches: this tree carries no patches/ (" + named + " named in the manifest); the"
                    + " patches are checked where the release is built, and by patch_gate on the site");
        }
        long treeBytes = treeSize(new File("."), 0);
        long treeMb = treeBytes / (1024 * 1024);
        check("the tree without .git is under " + TREE_MAX_MB + " MB (" + treeMb + " MB)", treeMb < TREE_MAX_MB);
        check("no APK is tracked in git (" + trackedApks() + " tracked)", trackedApks() == 0);

        System.out.println("PatchSizeTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static long treeSize(File f, int depth) {
        if (depth > 8) return 0;
        String n = f.getName();
        if (f.isFile()) return n.endsWith(".apk") ? 0 : f.length();
        if (n.equals(".git") || n.equals("patches") || n.endsWith(".apk") || n.equals("out-test")) return 0;
        File[] kids = f.listFiles();
        long t = 0;
        if (kids != null) for (int i = 0; i < kids.length; i++) t += treeSize(kids[i], depth + 1);
        return t;
    }

    static int trackedApks() throws Exception {
        Process p = new ProcessBuilder("git", "ls-tree", "-r", "HEAD", "--name-only").redirectErrorStream(true).start();
        java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
        int n = 0;
        String line;
        while ((line = r.readLine()) != null) if (line.endsWith(".apk") || line.startsWith("patches/")) n++;
        p.waitFor();
        return n;
    }

    static String versionCode(String v) {
        int i = v.indexOf("\"versionCode\"");
        int colon = v.indexOf(':', i);
        int comma = v.indexOf(',', colon);
        return v.substring(colon + 1, comma).trim();
    }
}
