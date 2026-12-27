import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The manifest's first fallback is the release right before this one, and every release archives itself.
 *
 * <p>main, 27 December: 8.144 was named in previous with no file behind it, so the patch gate compared a release with
 * the one before the one before. ReleaseTest only asked that some way back existed; this asks that previous[0] is
 * exactly the version this one replaced, and that the release step archives its own APK under its own name.
 */
public class PrevArchiveTest {
    static int pass = 0, fail = 0;
    static void ok(String what, boolean good) {
        if (good) pass++; else { fail++; System.out.println("FAIL " + what); }
    }
    static String read(String p) {
        try { return new String(Files.readAllBytes(new File(p).toPath()), StandardCharsets.UTF_8); }
        catch (Throwable t) { return ""; }
    }
    public static void main(String[] a) {
        String v = read("version.json");
        int code = -1;
        Matcher m = Pattern.compile("\"versionCode\"\\s*:\\s*(\\d+)").matcher(v);
        if (m.find()) code = Integer.parseInt(m.group(1));
        String prev0 = "";
        Matcher p0 = Pattern.compile("\"previous\"\\s*:\\s*\\[\\s*\"([^\"]+)\"").matcher(v);
        if (p0.find()) prev0 = p0.group(1);
        ok("version.json says which version this is and what came before", code > 0 && prev0.endsWith(".apk"));
        ok("previous[0] is not the plain address, it is a version's own name",
                prev0.indexOf("ingobia-ai-") > 0 && prev0.indexOf("ingobia-ai.apk") < 0);
        // the version right before this one: when the window still holds its patch, the manifest already names it
        String beforeName = null;
        Matcher pm = Pattern.compile("\\{\\s*\"fromCode\"\\s*:\\s*(\\d+),\\s*\"fromName\"\\s*:\\s*\"([^\"]+)\"")
                .matcher(v);
        while (pm.find()) {
            if (Integer.parseInt(pm.group(1)) == code - 1) beforeName = pm.group(2);
        }
        if (beforeName != null) {
            ok("previous[0] is exactly the release before this one (" + beforeName + ")",
                    prev0.endsWith("/ingobia-ai-" + beforeName + ".apk"));
        } else {
            ok("no patch from the release before this one, so its archive has to be here instead",
                    new File("ingobia-ai-" + prev0.substring(prev0.lastIndexOf("ingobia-ai-") + 11)).isFile());
        }
        // and the release archives itself, then checks that the archive is really served
        String pub = read("tools/publish_site.sh");
        ok("the publish archives this release through the step that writes its own name",
                pub.indexOf("tools/archive_release.py") > 0 && pub.indexOf("$VN") > 0);
        ok("and checks the archive and previous[0] are served, with the right bytes, before it finishes",
                pub.indexOf("PYVERIFY") > 0 && pub.indexOf("previous'][0]") > 0 && pub.indexOf("want_sha") > 0);
        ok("the archive step rehearses itself on a throwaway site in the gate",
                read("test/run.sh").indexOf("archive_release.py --rehearse") > 0);
        System.out.println("PrevArchiveTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
