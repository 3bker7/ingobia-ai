import ai.ingobia.voice.WriteAhead;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * The write-ahead rule, tested the only way it matters: by reopening the file the way a killed process would.
 *
 * Every case here is a way his command could be lost or sent twice, and what the record has to say about it.
 */
public final class WriteAheadTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("writeahead").toFile();

        // 1. an action that started and finished: nothing is left open
        File a = new File(dir, "a.log");
        WriteAhead wa = new WriteAhead(a);
        wa.begin("s1", "SEND", "رسالة لهدير", 1000L);
        wa.finish("s1", true, "الشاشة قالت تم", 1001L);
        check("a finished action leaves nothing open", wa.unsettled().isEmpty(), wa.unsettled().size() + " open");
        check("a finished action is not repeated", wa.safeToStart("SEND", "رسالة لهدير"), "safeToStart false");

        // 2. an action that started and never said how it ended: it is open, and it is not repeated
        File b = new File(dir, "b.log");
        WriteAhead wb = new WriteAhead(b);
        wb.begin("s2", "SEND", "رسالة لمحمد", 2000L);
        check("an action with no ending stays open", wb.unsettled().size() == 1,
                wb.unsettled().size() + " open");
        check("the same action is not repeated after a crash", !wb.safeToStart("SEND", "رسالة لمحمد"),
                "safeToStart true");
        check("a different action is not blocked", wb.safeToStart("SEND", "رسالة تانية"), "blocked");
        check("the question names the action",
                wb.ask(wb.unsettled().get(0)).contains("SEND"), wb.ask(wb.unsettled().get(0)));

        // 3. the record survives a restart, which is the whole point of it being on disk
        WriteAhead wb2 = new WriteAhead(b);
        check("the record survives a restart", wb2.unsettled().size() == 1
                && "رسالة لمحمد".equals(wb2.unsettled().get(0).detail), "lost after reopen");

        // 4. a torn last line is the crash in the middle of writing the intent: the action never started
        File c = new File(dir, "c.log");
        WriteAhead wc = new WriteAhead(c);
        wc.begin("s3", "CALL", "هدير", 3000L);
        append(c, "s4\tstarted\tSEND\t3100\tرسالة ناقصة");   // no trailing newline: the write was cut off
        WriteAhead wc2 = new WriteAhead(c);
        check("a torn line is not read as an action", wc2.unsettled().size() == 1,
                wc2.unsettled().size() + " open");
        check("the torn line is counted, not hidden", wc2.tornLines() == 1, wc2.tornLines() + " torn");
        check("the torn action is not blocked", wc2.safeToStart("SEND", "رسالة ناقصة"), "blocked");

        // 5. the first outcome is the one that counts: a second call cannot turn a failure into a success
        File d = new File(dir, "d.log");
        WriteAhead wd = new WriteAhead(d);
        wd.begin("s5", "CALL", "هدير", 4000L);
        wd.finish("s5", false, "مفيش شبكة", 4001L);
        wd.finish("s5", true, "خدعني", 4002L);
        check("a failure cannot be rewritten as a success",
                "failed".equals(wd.record("s5").state), wd.record("s5").state);
        WriteAhead wd2 = new WriteAhead(d);
        check("the reopened record keeps the failure", "failed".equals(wd2.record("s5").state),
                wd2.record("s5").state);
        check("a failed action is not left open", wd2.unsettled().isEmpty(), "open after reopen");

        // 6. an id cannot be started twice, and an outcome cannot exist without an intent
        boolean threw = false;
        try {
            wd2.begin("s5", "CALL", "هدير", 4003L);
        } catch (IllegalStateException e) {
            threw = true;
        }
        check("an id with a line cannot start again", threw, "no exception");
        threw = false;
        try {
            wd2.finish("nope", true, "", 4004L);
        } catch (IllegalStateException e) {
            threw = true;
        }
        check("an outcome without an intent is refused", threw, "no exception");

        // 7. a detail with a tab or a newline cannot break the file
        File e = new File(dir, "e.log");
        WriteAhead we = new WriteAhead(e);
        we.begin("s6", "SEND", "سطر\nفيه\ttاب", 5000L);
        WriteAhead we2 = new WriteAhead(e);
        check("a detail with a newline survives as one line", we2.unsettled().size() == 1,
                we2.unsettled().size() + " open");

        System.out.println("WriteAheadTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.out.println("FAILED " + failed);
            System.exit(1);
        }
    }

    private static void append(File f, String text) throws Exception {
        FileOutputStream out = new FileOutputStream(f, true);
        try {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } finally {
            out.close();
        }
    }

    private static void check(String what, boolean ok, String detail) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("  FAIL: " + what + " -> " + detail);
        }
    }
}
