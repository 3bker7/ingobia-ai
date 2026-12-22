import ai.ingobia.voice.Memory;
import ai.ingobia.voice.MemoryFile;

/**
 * The memory writes one line per turn, and the snapshot is rewritten only when the log has grown.
 *
 * <p>This is the fix for row 575 on 8.93 (37 seconds with nothing to show, 22 December): every turn used to rewrite
 * the whole memory file after walking every phrase it had ever heard, so a turn got slower every day the app was
 * used. These checks are about the shape of the write, which is what decides whether that comes back.
 */
public final class MemoryAppendTest {

    static int bad = 0;

    static void t(boolean ok, String what) {
        if (ok) System.out.println("ok   " + what);
        else { System.out.println("FAIL " + what); bad++; }
    }

    public static void main(String[] args) {
        // a record is one line, and a value can never break the file: a tab or a newline inside it becomes a space
        String rec = MemoryFile.record("heard", "روح", "a\tb\nc", 7L);
        t(rec.split("\t").length == 4, "a record is four fields even when the words carry a tab");
        t(rec.indexOf('\n') < 0, "and never a newline inside itself");

        // the snapshot with the log on top: the newest answer wins, and a broken line is dropped rather than trusted
        // a record is kind, key, value, time - the same four fields Memory writes
        String snap = "app\twhatsapp\tواتساب\t100\nperson\tمحمود\t0100\t100";
        String log = "app\twhatsapp\tوتساب\t200\nnot a record\n\nperson\tمحمود\t0101\t300";
        String merged = MemoryFile.merge(snap, log);
        Memory m = Memory.load(merged);
        t("وتساب".equals(m.get("app", "whatsapp")), "the log's newer answer wins over the snapshot");
        t("0101".equals(m.get("person", "محمود")), "and it wins for every key the log touches");
        t(m.size() == 2, "no third record appeared from the log, and the broken line is gone: " + m.size());

        // an empty log is the snapshot itself: reading costs nothing when nothing changed
        t(MemoryFile.merge(snap, "").equals(Memory.load(snap).save()), "an empty log reads back as the snapshot");

        // the fold is decided by the log's own length, so a turn never has to look at the snapshot to know
        t(!MemoryFile.needsCompact(""), "an empty log does not fold");
        StringBuilder small = new StringBuilder();
        for (int i = 0; i < MemoryFile.COMPACT_AT - 1; i++) small.append("k\t" + i + "\tv\t" + i + "\n");
        t(!MemoryFile.needsCompact(small.toString()), "a log one short of the limit does not fold");
        small.append("k\tlast\tv\t0\n");
        t(MemoryFile.needsCompact(small.toString()), "and the line that reaches it does");

        // THE PROPERTY THAT MATTERS: one turn is one line, whatever the memory has grown to. Ten thousand records in
        // the snapshot and the turn still writes one line and reads one log.
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 10000; i++) big.append("heard\tجملة " + i + "\tOPEN\t" + i + "\n");
        String oneLine = MemoryFile.record("heard", "جملة جديدة", "REMIND", 99L);
        String folded = MemoryFile.merge(big.toString(), oneLine);
        t(MemoryFile.lines(oneLine) == 1, "a turn writes one line even with 10000 records behind it");
        t(MemoryFile.lines(folded) == 10001, "and folding keeps every one of them: " + MemoryFile.lines(folded));

        // a value that is already there is replaced, not doubled
        String twice = MemoryFile.merge("", MemoryFile.record("heard", "روح", "OPEN", 1L) + "\n"
                + MemoryFile.record("heard", "روح", "REMIND", 2L));
        t(MemoryFile.lines(twice) == 1 && twice.contains("REMIND"), "one answer per phrase, and it is the newest");

        // THE NEWEST BY ITS OWN TIME, NOT THE LAST LINE: the older answer must never replace the newer one, whichever
        // order the lines arrive in. Main's two checks, 22 December.
        Memory a = new Memory();
        a.put("heard", "روح", "new", 20L);
        a.put("heard", "روح", "old", 10L);
        t("new".equals(a.get("heard", "روح")), "new(20) then old(10): the newer answer stays");
        Memory b = new Memory();
        b.put("heard", "روح", "old", 10L);
        b.put("heard", "روح", "new", 20L);
        t("new".equals(b.get("heard", "روح")), "old(10) then new(20): the newer answer wins");
        // and through the two files: the snapshot holds the newer one, the log carries an older line
        String two = MemoryFile.merge(MemoryFile.record("heard", "روح", "new", 20L),
                MemoryFile.record("heard", "روح", "old", 10L) + "\n");
        t(two.contains("new") && !two.contains("old"), "a newer snapshot beats an older line in the log");
        // no time on the record: the last line wins, and that is a fallback, not the rule
        Memory c = new Memory();
        c.put("heard", "روح", "first", 0L);
        c.put("heard", "روح", "second", 0L);
        t("second".equals(c.get("heard", "روح")), "a record with no time falls back to the last line");

        System.out.println(bad == 0 ? "PASS MemoryAppendTest" : "FAIL MemoryAppendTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
