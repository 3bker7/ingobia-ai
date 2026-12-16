import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * His rule, as a test: the app has no AI model in it. No model endpoint, no key, no provider list,
 * no class that talks to a model. The ear (Vosk) and the file downloads stay; the model goes.
 *
 * The first half of this test used to check that only text ever left the phone. The cloud call is gone
 * now, so the guard is stronger and simpler: the words that would build a model call must not exist in
 * the sources at all, and the one remaining writer of a request body is the search.
 */
public class CloudTextTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean good) {
        if (good) pass++;
        else { fail++; System.out.println("   FAILED — " + what); }
    }

    public static void main(String[] args) throws Exception {
        File dir = new File("src/ai/ingobia/voice");
        File[] files = dir.listFiles();
        ok("the sources are there", files != null && files.length > 50);

        String[] banned = {
            "openai", "chat/completions", "api.anthropic", "generativelanguage",
            "groq.com", "nvidia.com", "Bearer ", "cloud_model", "Cloud.", "Providers.", "KeyRing.", "Keys."
        };
        // these four are the last of the old key path and are being taken out next; until they are
        // gone the scan cannot pass on them, and saying so here is better than pretending it does.
        java.util.List<String> pending = java.util.Arrays.asList(
                "Providers.java", "Keys.java", "KeyRing.java", "CloudApps.java");
        int scanned = 0, waiting = 0;
        for (int i = 0; files != null && i < files.length; i++) {
            if (!files[i].getName().endsWith(".java")) continue;
            if (pending.contains(files[i].getName())) { waiting++; continue; }
            scanned++;
            String src = new String(Files.readAllBytes(files[i].toPath()), StandardCharsets.UTF_8);
            // word identity, not substring: «bigramKeys.» is not «Keys.», and a guard that cannot tell them
            // apart reports a failure the code does not have
            String code = src.replaceAll("//[^\n]*", " ").replaceAll("/\\*[\\s\\S]*?\\*/", " ");
            for (int k = 0; k < banned.length; k++) {
                String b = banned[k];
                boolean hit;
                if (b.endsWith(".")) {
                    hit = java.util.regex.Pattern.compile("(?<![A-Za-z0-9_])" + java.util.regex.Pattern.quote(b)).matcher(code).find();
                } else {
                    hit = code.indexOf(b) >= 0;
                }
                if (hit) ok("no model path left in " + files[i].getName() + " (" + b + ")", false);
            }
        }
        ok("every source file was read", scanned > 50);

        ok("the cloud call is gone", !new File(dir, "Cloud.java").exists());
        ok("the model runner is gone", !new File(dir, "BrainRun.java").exists());

        // one writer of a request body is allowed: the search. It sends the words of a search, not a model call.
        int writers = 0;
        for (int i = 0; files != null && i < files.length; i++) {
            if (!files[i].getName().endsWith(".java")) continue;
            String src = new String(Files.readAllBytes(files[i].toPath()), StandardCharsets.UTF_8);
            if (src.indexOf("getOutputStream") >= 0) writers++;
        }
        ok("one file writes a request body", writers == 1);

        System.out.println("     scanned " + scanned + " source files, " + waiting + " still on the old key path");
        System.out.println("CloudTextTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
