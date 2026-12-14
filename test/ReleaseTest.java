import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.security.MessageDigest;

/**
 * The version file and the binary have to agree, before any push.
 *
 * <p>On 14 December a commit went out with a version.json naming the new sha beside the old APK, because the
 * step that cleans build artefacts before a push reverted the APK that had just been built. Nothing failed:
 * the suite was green, the page looked right, and the only way to see it was to download the file and hash it.
 * A person installing from that page would have got the previous version while the page told him it was the
 * new one.
 *
 * <p>So the two are checked against each other here, by the same method the owner uses - hash the file, read
 * the number - and the suite fails when they disagree. This is the guard the note in PLAN.md describes; the
 * note alone would not have caught it.
 */
public class ReleaseTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String sha256(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] all = Files.readAllBytes(f.toPath());
            byte[] d = md.digest(all);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < d.length; i++) sb.append(String.format("%02x", d[i]));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static void main(String[] a) {
        String json = "";
        try { json = new String(Files.readAllBytes(new File("version.json").toPath()), Charset.forName("UTF-8")); }
        catch (Throwable t) { }
        t(json.length() > 0, "version.json exists");

        File apk = new File("ingobia-ai.apk");
        t(apk.isFile() && apk.length() > 0, "the binary that ships is in the tree");
        String real = sha256(apk);
        t(real.length() == 64, "the binary was hashed: " + real);

        int at = json.indexOf("\"sha256\"");
        String declared = "";
        if (at > 0) {
            int q1 = json.indexOf('"', json.indexOf(':', at));
            int q2 = q1 < 0 ? -1 : json.indexOf('"', q1 + 1);
            if (q1 > 0 && q2 > q1) declared = json.substring(q1 + 1, q2);
        }
        t(declared.length() == 64, "version.json names a sha: " + declared);
        t(declared.equals(real), "the sha in version.json is the sha of the binary on disk"
                + (declared.equals(real) ? "" : " (says " + declared + ", file is " + real + ")"));

        t(json.contains("\"versionCode\"") && json.contains("\"versionName\""), "it names a version");
        t(json.contains("ingobia-ai.apk"), "and points at the file that is here");
        // the way back must be named too: a version with no previous is a version nobody can undo
        t(json.indexOf("\"previous\"") > 0 && json.indexOf("ingobia-ai-5.") > 0, "it names a way back");

        System.out.println(bad == 0 ? "PASS ReleaseTest" : "FAIL ReleaseTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
