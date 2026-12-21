package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * What he said and what the app did with it, kept on his own phone and nowhere else.
 *
 * <p>MAIN INSTRUCTION, 21 December: the app learns from his own speech, and the sentence he
 * said with what happened to it is the most valuable row the project can have - a generated sentence is worth a
 * hundredth of one of his. The rule is also his: it stays on the phone. This class writes a line and reads a line,
 * and has no network of any kind, no upload and no log: the file is in the app's own private directory.
 *
 * <p>The one way out is his own press: {@link WordsShare} writes a copy and opens the phone's chooser, and he decides
 * where it goes (main's instruction, 21 December - hand it over through the app's own share path). Nothing is sent
 * by the app, to anybody, ever.
 *
 * <p>Bounded on purpose: the newest {@link #MAX} lines are kept and the oldest are dropped, so the file cannot grow
 * without end on a phone that is used every day. The outcome is a short code (the command's own type name), never a
 * verdict about him.
 */
public final class HisWords {

    public static final String NAME = "his-words.tsv";

    /** Enough rows to measure a real week of his use, few enough to stay a file and not a database. */
    public static final int MAX = 2000;

    private HisWords() { }

    /** Keeps one row: when, what the app did, and the words he said. An empty sentence keeps nothing. */
    public static void keep(File f, String said, String outcome, long at) {
        if (f == null || said == null) return;
        String s = said.trim();
        if (s.length() == 0) return;
        String o = outcome == null || outcome.trim().length() == 0 ? "UNKNOWN" : outcome.trim();
        List<String> rows = lines(f);
        rows.add(at + "\t" + o + "\t" + s.replace('\t', ' ').replace('\n', ' '));
        while (rows.size() > MAX) rows.remove(0);
        write(f, rows);
    }

    /** The rows kept, oldest first. An unreadable or missing file is an empty list, never an exception. */
    public static List<String> lines(File f) {
        List<String> out = new ArrayList<String>();
        if (f == null || !f.exists()) return out;
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.trim().length() > 0) out.add(line);
            }
        } catch (Throwable ignored) {
        } finally {
            if (r != null) try { r.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    private static void write(File f, List<String> rows) {
        OutputStreamWriter w = null;
        try {
            File dir = f.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();
            w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8");
            for (int i = 0; i < rows.size(); i++) w.write(rows.get(i) + "\n");
        } catch (Throwable ignored) {
        } finally {
            if (w != null) try { w.close(); } catch (Throwable ignored) { }
        }
    }
}
