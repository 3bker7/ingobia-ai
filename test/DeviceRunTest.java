import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/**
 * The device run drives the app from adb, and every mistake it made cost a full run: a service the shell cannot
 * start, a sentence adb split into words so the first word became a package name, and a screen-size change that
 * took the emulator offline before the last check. None of that is visible on the phone screen, and none of it is
 * caught by a unit test of the app, so this test reads the workflow itself.
 *
 * 21 December, run 50847955994: `am startservice -a ai.ingobia.voice.SAID --es said "دفعت ٢٠ …"` printed
 * `Starting service: Intent { act=… pkg=٢٠ (has extras) }` and `Error: Not found; no service started`, because the
 * service is exported=false and because the sentence was split. Then `wm size`/`wm density` left the device
 * offline and the icon check failed with "no devices/emulators found".
 */
public class DeviceRunTest {
    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("ok   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        String wf = new String(Files.readAllBytes(Paths.get(".github/workflows/android-device.yml")),
                StandardCharsets.UTF_8);
        String[] lines = wf.split("\n", -1);

        int startService = 0, unquoted = 0, wrongDoor = 0, wmWrite = 0, bareIcon = 0, saidLines = 0;
        for (String raw : lines) {
            String l = raw.trim();
            if (l.startsWith("#")) continue;
            if (l.contains("am startservice")) { startService++; System.out.println("     " + l); }
            if (l.matches(".*wm (size|density) [0-9]+.*")) { wmWrite++; System.out.println("     " + l); }
            if (l.contains("--es said")) {
                saidLines++;
                // the whole command must be one quoted string for adb, with the sentence in single quotes
                boolean quoted = l.matches("adb shell \"[^\"]*--es said '[^']+'\"[^']*");
                if (!quoted) { unquoted++; System.out.println("     " + l); }
                if (!l.contains("--es measure turns")) { wrongDoor++; System.out.println("     " + l); }
            }
            if (l.contains("am start") && l.contains("ai.ingobia.voice/.ElderIcon")
                    && !l.contains("android.intent.category.LAUNCHER")) { bareIcon++; System.out.println("     " + l); }
        }

        t(startService == 0, "no adb line starts a service the shell cannot start (" + startService + ")");
        t(wmWrite == 0, "no adb line changes the screen size or density mid-run (" + wmWrite + ")");
        t(saidLines >= 2, "the run drives real sentences through the app (" + saidLines + ")");
        t(unquoted == 0, "every driven sentence is one quoted argument for adb (" + unquoted + " loose)");
        t(wrongDoor == 0, "every driven sentence goes through the app's own door, --es measure turns (" + wrongDoor + ")");
        t(bareIcon == 0, "no adb line starts the elder screen by name alone, it is not exported (" + bareIcon + ")");

        // every component the run starts by name must be exported in the manifest, or the shell cannot start it
        // and bash -e kills the step: .ElderIcon threw SecurityException in run 50853530762 and the emulator was
        // killed before the next step ran
        String man0 = new String(Files.readAllBytes(Paths.get("AndroidManifest.xml")), StandardCharsets.UTF_8);
        int started = 0, closed = 0, unchecked = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("-n ai\\.ingobia\\.voice/(\\.[A-Za-z0-9_]+)").matcher(wf);
        while (m.find()) {
            String comp = m.group(1);
            int at = man0.indexOf("android:name=\"" + comp + "\"");
            if (at < 0) { unchecked++; System.out.println("     not in the manifest: " + comp); continue; }
            int start = man0.lastIndexOf('<', at);
            int end = man0.indexOf('>', at);
            String tag = man0.substring(Math.max(0, start), end < 0 ? at : end + 1);
            started++;
            if (!tag.contains("android:exported=\"true\"")) { closed++; System.out.println("     closed: " + comp); }
        }
        t(unchecked == 0, "every component the run starts is in the manifest (" + unchecked + " not found)");
        t(started > 0, "the run starts at least one component by name (" + started + ")");
        t(closed == 0, "every component the run starts is exported, so the shell can start it (" + closed + " closed)");

        // a check that asks the log for a screen the run never starts fails on a good launch, and under bash -e it
        // kills the step and the emulator with it (run 50856180720 asked for .ElderActivity while opening .Home)
        java.util.Set<String> opened = new java.util.HashSet<String>();
        java.util.regex.Matcher om = java.util.regex.Pattern
                .compile("-n ai\\.ingobia\\.voice/(\\.[A-Za-z0-9_]+)").matcher(wf);
        while (om.find()) opened.add(om.group(1));
        int orphan = 0;
        java.util.regex.Matcher dm = java.util.regex.Pattern
                .compile("Displayed ai\\.ingobia\\.voice/(\\.[A-Za-z0-9_(|).]+)").matcher(wf);
        while (dm.find()) {
            String comp = dm.group(1).replace("(", "").replace(")", "");
            boolean any = false;
            for (String o : opened) if (comp.startsWith(o)) any = true;
            if (!any) { orphan++; System.out.println("     never opened, but the log is asked for it: " + comp); }
        }
        t(orphan == 0, "every screen the run asks the log for is one the run opens (" + orphan + " orphan)");

        // the measure extra is read in onCreate, so every driven sentence needs a fresh launch: after the first
        // launch the app puts the shape question over Home, and an intent to a stopped Home is never handled
        int driven = 0, fresh = 0;
        String[] all = wf.split("\n", -1);
        for (int i = 0; i < all.length; i++) {
            if (!all[i].contains("--es measure turns")) continue;
            driven++;
            boolean stop = false;
            for (int j = Math.max(0, i - 6); j < i; j++) if (all[j].contains("am force-stop")) stop = true;
            if (stop) fresh++;
        }
        t(driven > 0 && fresh == driven,
                "every driven sentence starts from a fresh launch, so onCreate reads the extra (" + fresh + "/" + driven + ")");

        // the service only works on a sentence that carries the call name (ListeningService: woke = awaiting ||
        // hasWake), so a sentence without it is dropped before anything is parsed. The first device run that
        // produced turn lines produced codes=STRIP|? and no record for exactly this reason (run 50869422695).
        int called = 0;
        for (String l : all) if (l.contains("--es said") && l.contains("إنجوبيا")) called++;
        t(driven > 0 && called == driven,
                "every driven sentence carries the call name the service waits for (" + called + "/" + driven + ")");

        // the turn must be given time to finish before the log is read: six seconds was shorter than the turn on the
        // TCG emulator and the line was simply not written yet (run 50882009689)
        int waited = 0;
        for (int i = 0; i < all.length; i++) {
            if (!all[i].contains("--es measure turns")) continue;
            for (int j = i + 1; j < Math.min(all.length, i + 8); j++) {
                String l = all[j].trim();
                if (l.startsWith("sleep ")) {
                    try { if (Integer.parseInt(l.substring(6).trim()) >= 60) waited++; } catch (Exception ignored) { }
                    break;
                }
            }
        }
        // the third condition main set: a second press in the same place must change nothing, so the run presses
        // the same coordinates twice and prints the store again after the second (21 December)
        int taps = 0, lastTap = -1;
        for (int i = 0; i < all.length; i++) {
            if (!all[i].contains("input tap $EX $EY")) continue;
            taps += all[i].split("input tap \\$EX \\$EY", -1).length - 1;
            lastTap = i;
        }
        boolean readAgain = false;
        for (int j = lastTap; j >= 0 && j < Math.min(all.length, lastTap + 20); j++) {
            if (all[j].contains("logcat-expense-twice")) readAgain = true;
        }
        t(taps == 2, "the run presses the same place twice on one line, while the screen is up (" + taps + ")");
        t(readAgain, "and reads the store again after the second press");

        t(driven > 0 && waited == driven,
                "every driven sentence is given 60s or more before the log is read (" + waited + "/" + driven + ")");

        // the door has to exist on the app's side, and it has to be the service's own action, not a second way
        String home = new String(Files.readAllBytes(Paths.get("src/debug/ai/ingobia/voice/MeasureDoor.java")),
                StandardCharsets.UTF_8);
        String listen = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/Listen.java")),
                StandardCharsets.UTF_8);
        String elder = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ElderActivity.java")),
                StandardCharsets.UTF_8);
        // the door moved into the measurement build (main, 22 December: the published build has no door at all), and
        // it still hands the sentence to the service the same way the elder screen does
        t(home.contains("\"turns\"") && home.contains("Listen.say("),
                "the measurement door hands a driven sentence to the service through Listen.say");
        t(elder.contains("Listen.say("), "the elder screen's own confirmed sentence goes through the same call");
        t(listen.contains("ListeningService.ACTION_SAID") && listen.contains("startForegroundService"),
                "Listen uses ACTION_SAID and starts the service as a foreground service from 26 on");
        String svc = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ListeningService.java")),
                StandardCharsets.UTF_8);
        t(svc.contains("INGOBIA_TURN"), "the service prints a turn line the workflow can read");
        String man = new String(Files.readAllBytes(Paths.get("AndroidManifest.xml")), StandardCharsets.UTF_8);
        int at = man.indexOf("android:name=\".ListeningService\"");
        t(at > 0 && man.substring(at, Math.min(man.length(), at + 200)).contains("android:exported=\"false\""),
                "ListeningService is still closed to other apps, which is why the app hands the sentence over");

        System.out.println(fail == 0 ? "PASS DeviceRunTest" : "FAIL DeviceRunTest: " + fail);
        if (fail != 0) System.exit(1);
    }
}
