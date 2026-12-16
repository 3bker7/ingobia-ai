import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Row 36: the thread that draws must not do the work that waits.
 *
 * This is a structural test, not a timing one, and that is a choice I can defend: a number measured on a
 * laptop says nothing about his phone, and a number measured on his phone cannot be produced here at all. So
 * the test holds the shape instead. It reads the source and fails if a call that is known to wait - the
 * contacts provider, the package manager, a shared-preferences commit, a screen walk - appears inside a method
 * that runs while the screen is drawing.
 *
 * What it cannot do: prove the app is fast. It proves that the blocking calls are on the side of the line that
 * does not draw, which is the part a code change can guarantee.
 */
public class MainThreadTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    /** The calls that can wait on another process, the disk, or the network. */
    static final String[] WAITS = {
            "Contacts.find2", "Apps.resolve", "getPackageManager", "getContentResolver",
            "ContentResolver", ".commit()", "SkelBuild.", "Cloud.chat", "openInputStream"
    };

    static String read(String path) throws IOException {
        // a file that is gone reads as empty: the tests that name a deleted class are asking «is it gone»,
        // and a missing file is the answer, not a crash
        if (!new java.io.File(path).exists()) return "";
        return new String(Files.readAllBytes(Paths.get(path)), Charset.forName("UTF-8"));
    }

    /** The body of a method, found by its signature and closed by brace counting outside strings and comments. */
    static String body(String src, String signature) {
        int at = src.indexOf(signature);
        if (at < 0) return null;
        int open = src.indexOf('{', at);
        if (open < 0) return null;
        int depth = 0;
        boolean inStr = false, inChar = false, lineComment = false, blockComment = false;
        for (int i = open; i < src.length(); i++) {
            char ch = src.charAt(i);
            char next = i + 1 < src.length() ? src.charAt(i + 1) : '\0';
            if (lineComment) { if (ch == '\n') lineComment = false; continue; }
            if (blockComment) { if (ch == '*' && next == '/') { blockComment = false; i++; } continue; }
            if (inStr) {
                if (ch == '\\') { i++; continue; }
                if (ch == '"') inStr = false;
                continue;
            }
            if (inChar) {
                if (ch == '\\') { i++; continue; }
                if (ch == '\'') inChar = false;
                continue;
            }
            if (ch == '/' && next == '/') { lineComment = true; i++; continue; }
            if (ch == '/' && next == '*') { blockComment = true; i++; continue; }
            if (ch == '"') { inStr = true; continue; }
            if (ch == '\'') { inChar = true; continue; }
            if (ch == '{') depth++;
            else if (ch == '}') {
                depth--;
                if (depth == 0) return src.substring(open, i + 1);
            }
        }
        return null;
    }

    /** The first of the known-blocking calls this body makes, or "" when it makes none. */
    static String waits(String body) {
        if (body == null) return "";
        for (int i = 0; i < WAITS.length; i++) {
            if (body.indexOf(WAITS[i]) >= 0) return WAITS[i];
        }
        return "";
    }

    static boolean has(String body, String s) {
        return body != null && body.indexOf(s) >= 0;
    }

    public static void main(String[] a) throws Exception {
        String main = read("src/ai/ingobia/voice/MainActivity.java");
        String planRun = read("src/ai/ingobia/voice/PlanRun.java");
        String trail = read("src/ai/ingobia/voice/Trail.java");
        String later = read("src/ai/ingobia/voice/Later.java");
        String brainRun = read("src/ai/ingobia/voice/BrainRun.java");

        // ---- the extractor itself, so a silent miss cannot pass for a clean file -----------------------
        String runCommand = body(main, "private void runCommand(");
        ok("the test can find the method it is checking", runCommand != null && runCommand.length() > 40);
        ok("and it reads the method, not the file", has(runCommand, "appendLog") && !has(runCommand, "class MainActivity"));

        // ---- the screen's path to a command does not wait ---------------------------------------------
        ok("the command entry point waits on nothing: " + waits(runCommand), waits(runCommand).length() == 0);
        ok("it hands the reading of his phone to the background thread", has(runCommand, "PlanRun.fromPartsAsync("));
        ok("and it no longer calls the synchronous version", !has(runCommand, "PlanRun.fromParts("));

        String execute = body(main, "private void execute(Command c, String heard)");
        ok("executing a command waits on nothing either: " + waits(execute), waits(execute).length() == 0);
        ok("because it is handed to Runner, which has its own thread", has(execute, "Runner.execute("));

        // ---- the blocking reads live on the other side of the line ------------------------------------
        String prepare = body(planRun, "public static Out prepare(Context c, Brain.Proposal p)");
        ok("the contacts and the app list are read in exactly one place",
                has(prepare, "Contacts.find2(") && has(prepare, "Apps.resolve("));

        String plan = body(planRun, "static Out plan(Context c, String sentence, Split.Read read)");
        ok("that place is reached through the splitter and nothing else", has(plan, "Split.parts(") && has(plan, "prepare("));

        String syncFromParts = body(planRun, "public static boolean fromParts(Context c, String sentence, Split.Read read)");
        ok("the synchronous entry point no longer reads the phone itself: " + waits(syncFromParts),
                waits(syncFromParts).length() == 0);
        ok("it is now just the two halves, plan and apply", has(syncFromParts, "plan(") && has(syncFromParts, "apply("));

        String async = body(planRun, "public static void fromPartsAsync(");
        int off = async == null ? -1 : async.indexOf("Later.off(");
        int work = async == null ? -1 : async.indexOf("plan(c, sentence");
        int back = async == null ? -1 : async.indexOf("Later.main(");
        ok("the asynchronous entry point exists", async != null);
        ok("it runs the reading inside the background block", off >= 0 && work > off);
        ok("and comes back to the drawing thread afterwards, not before", back > work);
        ok("nothing is applied before the reading is done", back > 0 && async.indexOf("apply(c, o)") > back);

        // ---- the log line no longer waits for the disk ------------------------------------------------
        String add = body(trail, "public static void add(Context c, String line)");
        int trailOff = add == null ? -1 : add.indexOf("Later.off(");
        int commit = add == null ? -1 : add.indexOf(".commit()");
        ok("a log line is written off the drawing thread", trailOff >= 0 && commit > trailOff);
        ok("and the commit is still there, not dropped for speed", commit >= 0);

        // ---- one thread, in order ---------------------------------------------------------------------
        ok("the background work is one thread, so two commands cannot interleave",
                has(later, "newSingleThreadExecutor"));
        ok("and it has a way back to the drawing thread", has(later, "MAIN.post("));

        // ---- there is no model call to take off the drawing thread any more (16 December) -------------
        ok("the model runner is not in the app, so nothing of it runs on any thread",
                brainRun.length() == 0);

        // ---- and the one place that still does app work on a screen tap, named so it cannot hide --------
        String chooseContact = read("src/ai/ingobia/voice/ChooseContact.java");
        String pick = body(chooseContact, "private void pick(");
        ok("the tap in the who-do-you-mean list still opens WhatsApp from the drawing thread, and that is "
                        + "written down in the report rather than quietly left",
                has(pick, "Wa.openChat("));

        System.out.println("MainThreadTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
