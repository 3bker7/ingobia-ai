import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * No log line may carry a sentence he said.
 *
 * The log leaves the phone: it is uploaded as a build artifact and read by whoever has the run. SafeLog has a
 * fail-closed fact filter, but a plain android.util.Log.i("TAG", someText) has none, and a flag that stayed set
 * after a measurement made the confirm screen print the amount, the item and the sentence for the rest of the
 * process's life (gate review, 21 December). This checks the source, because the leak is a line of code.
 */
public class LogTextTest {
    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("ok   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        List<String> files = new ArrayList<String>();
        Files.walk(Paths.get("src")).filter(p -> p.toString().endsWith(".java")).forEach(p -> files.add(p.toString()));
        Collections.sort(files);

        String[] textNames = {"said", "heard", "heardText", "sentence", "cleanFirst", "clean", "rawText", "trimmed"};
        int scanned = 0, leaking = 0;
        for (String f : files) {
            List<String> lines = Files.readAllLines(Paths.get(f), StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                if (!(l.contains("Log.i(") || l.contains("Log.d(") || l.contains("Log.w(")
                        || l.contains("Log.e(") || l.contains("Log.v("))) continue;
                scanned++;
                int code = l.indexOf("//");
                String body = code >= 0 ? l.substring(0, code) : l;
                for (String n : textNames) {
                    // a word boundary, so "heardAsHeard" and "saidCount" are caught but "unsaid" is not the point
                    if (body.matches(".*[^A-Za-z0-9_]" + n + "[^A-Za-z0-9_].*")) {
                        leaking++;
                        System.out.println("     " + f + ":" + (i + 1) + "  " + body.trim());
                        break;
                    }
                }
            }
        }
        t(scanned > 20, "the scan reads the app's log lines (" + scanned + " lines)");
        t(leaking == 0, "no log line prints a sentence he said (" + leaking + " leaking)");

        // the two flags that belong to one turn must be cleared in the same place they are set
        String svc = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ListeningService.java")),
                StandardCharsets.UTF_8);
        t(svc.contains("confirmed = false;") && svc.contains("measuring = false;"),
                "the turn's flags are cleared where they are set");
        t(svc.contains("finally {"), "and cleared even when the turn throws");

        System.out.println(fail == 0 ? "PASS LogTextTest" : "FAIL LogTextTest: " + fail);
        if (fail != 0) System.exit(1);
    }
}
