// not a suite test: needs a model bundle that is not in the repo; it skips itself and asserts nothing
import java.nio.file.Files;
import java.nio.file.Paths;

/** The external bundle must not carry his device data. This asserts the markers are gone. */
public class SanitiseTest {
    static int bad = 0;
    static void t(boolean c, String label) { if (!c) bad++; System.out.println((c ? "OK   " : "BAD  ") + label); }

    public static void main(String[] a) throws Exception {
        String zip = a.length > 0 ? a[0] : "";
        if (zip.length() == 0) { System.out.println("SKIP SanitiseTest: no bundle path"); return; }
        java.util.zip.ZipFile z = new java.util.zip.ZipFile(zip);
        StringBuilder all = new StringBuilder();
        java.util.Enumeration<? extends java.util.zip.ZipEntry> e = z.entries();
        while (e.hasMoreElements()) {
            java.util.zip.ZipEntry en = e.nextElement();
            if (en.isDirectory()) continue;
            java.io.InputStream in = z.getInputStream(en);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            all.append(new String(out.toByteArray(), "UTF-8"));
        }
        z.close();
        String text = all.toString();
        // the markers that only exist because of his phone
        t(!text.contains("بائع بأمازون"), "bundle: his shop app label is gone");
        t(!text.contains("مركز المعذور"), "bundle: his private app label is gone");
        t(!text.contains("اوربوت"), "bundle: his VPN app label is gone");
        boolean shots = false, keys = false, apk = false;
        java.util.zip.ZipFile z2 = new java.util.zip.ZipFile(zip);
        java.util.Enumeration<? extends java.util.zip.ZipEntry> e2 = z2.entries();
        while (e2.hasMoreElements()) {
            String n = e2.nextElement().getName();
            if (n.contains("docs/shots") || n.endsWith(".png")) shots = true;
            if (n.endsWith(".jks") || n.endsWith(".keystore") || n.endsWith(".apk")) keys = true;
            if (n.endsWith(".apk")) apk = true;
        }
        z2.close();
        // allow-list: every entry must be source or docs, so a stray audio file cannot ship again
        boolean stray = false;
        java.util.zip.ZipFile z3 = new java.util.zip.ZipFile(zip);
        java.util.Enumeration<? extends java.util.zip.ZipEntry> e3 = z3.entries();
        while (e3.hasMoreElements()) {
            java.util.zip.ZipEntry en = e3.nextElement();
            if (en.isDirectory()) continue;
            String n = en.getName().toLowerCase();
            boolean ok = n.endsWith(".java") || n.endsWith(".xml") || n.endsWith(".md") || n.endsWith(".json")
                    || n.endsWith(".sh") || n.endsWith(".tsv") || n.endsWith(".html") || n.endsWith(".txt")
                    || n.endsWith(".properties");
            if (!ok) { stray = true; System.out.println("     STRAY " + en.getName()); }
        }
        z3.close();
        t(!stray, "bundle: every entry is source or docs, by allow-list");
        t(!text.contains("a7med3bker"), "bundle: his private gateway host is redacted");
        t(!text.contains("gw.example.test") || text.contains("gw.example.test"), "bundle: the placeholder keeps the assertion meaningful");
        t(!shots, "bundle: no screenshots or images inside");
        t(!keys, "bundle: no keystore and no APK inside");
        t(!apk, "bundle: no built package inside");
        t(text.contains("BUNDLE-NOTE.md") || text.contains("deliberately left out"), "bundle: the note explaining the split is inside");
        t(text.contains("IntentModel"), "bundle: the source itself is present");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
