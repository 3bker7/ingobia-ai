import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;

/**
 * The files that decide what the app says are the ones that ship inside it, and until now nothing recorded what they
 * were supposed to be. The vulnerability scan (plan row 27, docs/VULN-SCAN.md) put it plainly: the scan cannot show
 * that the model on his phone is the model we trained.
 *
 * <p>This test is that record. Each hash below was computed from the file in the tree when the row was closed, and a
 * file that changes without this test changing is a build that cannot say where its own model came from.
 */
public final class AssetProvenanceTest {

    static int pass = 0, fail = 0;

    /** path, sha256, bytes. Update deliberately, in the same commit that changes the file. */
    static final String[][] PINNED = {
            {"assets/model.bin", "801f16ffe75784a26f58355d9096dd321fbf3983679d8f6566b05038c968941b", "577206"},
            {"assets/digit-net.bin", "e4833488975ef3cf91ffcc8e0184f93f4a803285cc82847f88cddd3d0abd6a96", "89111"},
            {"assets/digit-net.bin.json", "0d280aabd5346257e95192b24cd923e5e742390e3a296b524e3dea606e2224bd", ""},
    };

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

    static String sha(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(Files.readAllBytes(f.toPath()));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                String h = Integer.toHexString(b & 0xff);
                if (h.length() == 1) sb.append('0');
                sb.append(h);
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static void main(String[] a) {
        for (int i = 0; i < PINNED.length; i++) {
            File f = new File(root(), PINNED[i][0]);
            ok(PINNED[i][0] + " is in the tree", f.isFile());
            if (!f.isFile()) continue;
            ok(PINNED[i][0] + " is the file this record was made from", PINNED[i][1].equals(sha(f)));
            if (PINNED[i][2].length() > 0) {
                ok(PINNED[i][0] + " is the size it was recorded at", PINNED[i][2].equals(String.valueOf(f.length())));
            }
        }
        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
