import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The elder screen cannot be written by another app, and the icon still opens the app.
 *
 * <p>Two things have to stay true together, and either alone is a defect. If the screen renders words that
 * arrive in an intent, any app he installs can put «بعتت الرسالة لمحمود» in front of his father inside the
 * app's own confirm shape. If the icon cannot open the app, he has no way in at all, which is worse.
 *
 * <p>5.56 ships the first half only: the extras are gone, and the activity is still exported because three
 * emulator runs died before the alias question could be asked. ElderDoor - exported, bare, reads nothing,
 * draws nothing, starts the screen and goes - is built and held here for 5.57, when a device has proved the
 * icon opens through it. This test holds whichever shape is in the manifest to the rules that apply to it, so
 * neither half can be quietly undone.
 */
public class ElderDoorTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String read(String path) {
        try { return new String(Files.readAllBytes(new File(path).toPath()), Charset.forName("UTF-8")); }
        catch (Throwable t) { return ""; }
    }

    public static void main(String[] a) {
        String manifest = read("AndroidManifest.xml");
        String door = read("src/ai/ingobia/voice/ElderDoor.java");
        String elder = read("src/ai/ingobia/voice/ElderActivity.java");

        t(elder.length() > 0, "the elder screen has a body");
        t(!elder.contains("getStringExtra"), "the elder screen reads nothing from whoever opened it");
        t(!elder.contains("EXTRA_SHOW") && !elder.contains("EXTRA_TEXT"),
                "and the two extras that let another app write on it are gone");

        int dt = manifest.indexOf("android:name=\".ElderDoor\"");
        String doorBlock = dt < 0 ? "" : manifest.substring(dt, Math.min(manifest.length(), dt + 300));
        t(dt > 0, "the door is in the manifest");
        // 16 December: the door is not open to other apps any more; the icon goes to Home, and the elder
        // screen is reached from inside the app
        t(doorBlock.contains("android:exported=\"false\""), "the door is closed to other apps");
        t(doorBlock.contains("Theme.NoDisplay"), "the door draws nothing of its own");
        t(door.contains("ElderActivity.intent(this)"), "the door opens the elder screen");
        t(!door.contains("getStringExtra") && !door.contains("getIntent()") && !door.contains("getData()"),
                "the door reads nothing, so nothing it shows can be written by another app");
        t(!door.contains("setContentView"), "the door draws nothing");

        // the single icon: exactly one activity in the whole manifest carries the launcher category
        // count the launcher entries inside activity and activity-alias blocks only: the <queries> block at the
        // top of the manifest names the same category to ask the system a question, and counting it would say
        // the app has two icons when it has one
        int filters = 0, scan = 0;
        while ((scan = manifest.indexOf("<activity", scan)) >= 0) {
            int close = manifest.indexOf("</activity", scan);
            if (close < 0) break;
            if (manifest.substring(scan, close).contains("android.intent.category.LAUNCHER")) filters++;
            scan = close;
        }
        t(filters == 1, "the one launcher entry in the app belongs to Home");
        int home = manifest.indexOf("android:name=\".Home\"");
        t(home > 0, "and Home is the screen it opens");

        int alias = manifest.indexOf("android:name=\".ElderIcon\"");
        String aliasBlock = alias < 0 ? "" : manifest.substring(alias, Math.min(manifest.length(), alias + 400));
        // 16 December: one icon only, and it is «إنجوبيا AI». The elder alias lost its launcher entry and is
        // reached from inside the app; the launcher entry that must exist is Home's, and it is checked below.
        t(alias > 0 && !aliasBlock.contains("android.intent.category.LAUNCHER"),
                "the elder screen is not a second icon on his screen");
        t(aliasBlock.contains("android:exported=\"false\""), "and nothing outside can start it");
        boolean throughDoor = aliasBlock.contains("android:targetActivity=\".ElderDoor\"");
        boolean direct = aliasBlock.contains("android:targetActivity=\".ElderActivity\"");
        t(throughDoor || direct, "the icon points at the elder screen, directly or through the door");
        if (direct) {
            int at = manifest.indexOf("android:name=\".ElderActivity\"");
            String block = at < 0 ? "" : manifest.substring(at, Math.min(manifest.length(), at + 300));
            t(block.contains("android:exported=\"true\""),
                    "5.56 shape: the icon goes straight to the screen, so the screen must stay open until the door is proven");
            System.out.println("      shipping shape: the icon goes straight to the elder screen, export open, extras stripped");
        } else {
            int at = manifest.indexOf("android:name=\".ElderActivity\"");
            String block = at < 0 ? "" : manifest.substring(at, Math.min(manifest.length(), at + 300));
            t(block.contains("android:exported=\"false\""), "5.57 shape: the screen is closed and only the door is open");
            System.out.println("      shipping shape: the icon goes through the door, the screen is closed");
        }

        System.out.println(bad == 0 ? "PASS ElderDoorTest" : "FAIL ElderDoorTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
