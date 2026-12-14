import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The elder screen is closed and the icon still opens the app.
 *
 * <p>Two things have to stay true together, and either one alone is a defect. If the elder screen is open to
 * other apps, any app he installs can put its own words in front of his father inside the app's own confirm
 * shape. If the icon cannot open the app, he has no way in at all - which is worse than the first problem,
 * because it is the whole app that is gone and not one screen.
 *
 * <p>The answer is a door: exported, bare, reads no extras, draws nothing, starts the real screen and goes.
 * This test holds all three parts of that: the activity stays closed, the door stays bare, and the launcher
 * still points at a door that leads to the screen.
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

        int at = manifest.indexOf("android:name=\".ElderActivity\"");
        String elderBlock = at < 0 ? "" : manifest.substring(at, Math.min(manifest.length(), at + 300));
        t(at > 0, "the elder activity is in the manifest");
        t(elderBlock.contains("android:exported=\"false\""),
                "no other app can start the elder screen: " + elderBlock.replace('\n', ' '));

        int dt = manifest.indexOf("android:name=\".ElderDoor\"");
        String doorBlock = dt < 0 ? "" : manifest.substring(dt, Math.min(manifest.length(), dt + 300));
        t(dt > 0, "the door is in the manifest");
        t(doorBlock.contains("android:exported=\"true\""), "the door is the way in from the icon");
        t(doorBlock.contains("Theme.NoDisplay"), "the door draws nothing of its own");

        int alias = manifest.indexOf("android:name=\".ElderIcon\"");
        String aliasBlock = alias < 0 ? "" : manifest.substring(alias, Math.min(manifest.length(), alias + 400));
        t(alias > 0 && aliasBlock.contains("android:targetActivity=\".ElderDoor\""),
                "the launcher icon points at the door, not at the closed screen");
        t(aliasBlock.contains("android.intent.category.LAUNCHER"), "and it is still a launcher entry");

        t(door.length() > 0, "the door has a body");
        t(door.contains("ElderActivity.intent(this)"), "the door opens the elder screen");
        t(!door.contains("getStringExtra") && !door.contains("getIntent()") && !door.contains("getData()"),
                "the door reads nothing from whoever opened it, so nothing it shows can be written by another app");
        t(!door.contains("setContentView"), "the door draws nothing");

        System.out.println(bad == 0 ? "PASS ElderDoorTest" : "FAIL ElderDoorTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
