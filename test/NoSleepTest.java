import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * No fixed sleep before reading a state (rule 34, main 25 December).
 *
 * <p>«أي نومة ثابتة قبل قراءة حالة = عيب، مش تقدير». A fixed number says "the program has opened" or "the screen has
 * rows" without asking either. This walks the files that were converted and refuses the sleep coming back: the state
 * is asked with Wait.until, and the number that remains is the poll step and the cap, not a claim.
 */
public class NoSleepTest {
    static int pass = 0, fail = 0;
    static void ok(String label, boolean c) { if (c) pass++; else { fail++; System.out.println("FAIL " + label); } }

    static String read(String p) throws Exception {
        return new String(Files.readAllBytes(Paths.get(p)), StandardCharsets.UTF_8);
    }

    public static void main(String[] a) throws Exception {
        String base = "src/ai/ingobia/voice/";
        // the converted sites: each one used to sleep and then decide
        String[][] rows = {
            {"PersonRun.java", "Thread.sleep(SETTLE_MS)"},
            {"PersonRun.java", "Thread.sleep(RESULTS_MS)"},
            {"ProfileRun.java", "Thread.sleep(SETTLE_MS)"},
            {"Runner.java", "Thread.sleep(Browser.SETTLE_MS * 2)"},
            {"Home.java", "Thread.sleep(2500)"},
        };
        for (int i = 0; i < rows.length; i++) {
            String src = read(base + rows[i][0]);
            ok(rows[i][0] + " no longer sleeps on a guess: " + rows[i][1], src.indexOf(rows[i][1]) < 0);
            ok(rows[i][0] + " asks the state with Wait.until", src.indexOf("Wait.until(") >= 0);
        }
        // the rule is written where the next person reads it
        String rules = read("docs/RULES.md");
        ok("the rule is in docs/RULES.md", rules.indexOf("أي نومة ثابتة قبل قراءة حالة") >= 0);
        ok("and it names its guard", rules.indexOf("WaitTest") >= 0 && rules.indexOf("SectionPathTest") >= 0);

        // the helper itself is the only thing allowed to wait, and its step is the poll
        String wait = read(base + "Wait.java");
        ok("Wait polls on a step, not a guess", wait.indexOf("STEP_MS") >= 0 && wait.indexOf("CAP_MS") >= 0);
        ok("Wait is pure (no android import)", wait.indexOf("import android") < 0);

        System.out.println("NoSleepTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
