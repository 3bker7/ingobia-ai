import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The measurement entry point is wired to every way the intent can arrive.
 *
 * <p>Written because two device runs reported an empty measure.txt and an empty safelog.txt while the job said the
 * measurement had been taken. The cause was not the instrument: {@code am start --es measure ...} arrives at a Home
 * that is already in front, so it is delivered to onNewIntent, and only onCreate called measureIfAsked. A number
 * that is never taken looks exactly like a number that could not be taken, which is the mistake row 48 was closed
 * on and this test keeps out of the next one.
 */
public final class MeasureWiringTest {

    static int pass = 0, fail = 0;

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

    static String read(String rel) {
        try {
            return new String(Files.readAllBytes(new File(root(), rel).toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) {
            return "";
        }
    }

    /** The body of a method, from its declaration to the first line that closes it at the same indent. */
    static String body(String src, String decl) {
        int i = src.indexOf(decl);
        if (i < 0) return "";
        int j = i + decl.length();
        int depth = 1;
        while (j < src.length() && depth > 0) {
            char c = src.charAt(j);
            if (c == '{') depth++;
            else if (c == '}') depth--;
            j++;
        }
        return src.substring(i, j);
    }

    public static void main(String[] a) {
        String home = read("src/ai/ingobia/voice/Home.java");
        ok("Home exists and is readable", home.length() > 0);

        String created = body(home, "protected void onCreate(");
        ok("onCreate asks for a measurement when one was requested", created.indexOf("measureIfAsked()") >= 0);

        String arrived = body(home, "protected void onNewIntent(");
        ok("Home handles a second intent, which is how adb reaches an app already in front", arrived.length() > 0);
        ok("and that path asks for the measurement too", arrived.indexOf("measureIfAsked()") >= 0);
        ok("and it keeps the new intent, so the extras are the ones the measurement reads",
                arrived.indexOf("setIntent(") >= 0);

        int calls = 0;
        for (int i = home.indexOf("measureIfAsked()"); i >= 0; i = home.indexOf("measureIfAsked()", i + 1)) calls++;
        ok("the measurement is reachable from both entry points, not one", calls >= 2);

        // the door itself lives in the measurement build (main, 22 December: the published build has no door), so the
        // modes are read from there and the home screen is only the one that asks it
        String door = read("src/debug/ai/ingobia/voice/MeasureDoor.java");
        ok("the measurement build carries the door", door.length() > 0);
        ok("Home asks the door and nothing else", body(home, "private void measureIfAsked(").indexOf("MeasureDoor.ask(") >= 0);
        String measure = body(door, "public static boolean ask(");
        ok("the safelog mode is a mode the app answers", measure.indexOf("\"safelog\"") >= 0);
        ok("and it prints the codes under one tag a workflow can grep", measure.indexOf("INGOBIA-SAFELOG") >= 0);
        ok("and it prints what SafeLog holds, which refuses anything but a code and short tokens",
                measure.indexOf("SafeLog.lines(") >= 0);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
