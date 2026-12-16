import java.io.File;

/**
 * An idle phone stays idle.
 *
 * <p>Ahmed, 16 December: the phone got heavy after installing 5.74. The cause was a timer that posted itself for
 * ever, every 15 seconds, whether or not there was anything to wait for. These checks hold the rule: a repeating
 * timer may only exist while there is work, and it must stop when the work is over.
 */
public final class IdleTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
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

    static String read(String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(root(), path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return "";
        }
    }

    public static void main(String[] a) {
        String svc = read("src/ai/ingobia/voice/ListeningService.java");

        // --- nothing starts a repeating timer when the service comes up
        int onCreate = svc.indexOf("@Override public void onCreate()");
        int onDestroy = svc.indexOf("@Override public void onDestroy()");
        String body = (onCreate >= 0 && onDestroy > onCreate) ? svc.substring(onCreate, onDestroy) : "";
        ok("the service does not start a repeating timer when it is created",
                body.indexOf("postDelayed(abandonTick") < 0);
        ok("the abandon clock is started only when a question opens", svc.indexOf("watchForAbandon();") > 0);
        ok("and only when something is really waiting", svc.indexOf("if (Attempts.waiting()) handler.postDelayed(abandonTick") > 0);
        ok("it stops itself when nothing is waiting any more",
                svc.indexOf("if (waiting) handler.postDelayed(this, 15000);") > 0);
        ok("and it is removed when the service goes away", svc.indexOf("handler.removeCallbacks(abandonTick)") > 0);

        // --- the microphone is not always on unless he turned it on
        ok("continuous listening is off by default", svc.indexOf("getBoolean(KEY_KEEP, false)") > 0);

        System.out.println("IdleTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
