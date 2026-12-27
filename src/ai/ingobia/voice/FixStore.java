package ai.ingobia.voice;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Where the corrections are kept: this app's own directory, on this phone, and nowhere else.
 *
 * <p>main, 27 December: «ومفيش حاجة بتطلع من التليفون». The file is a plain list of counted pairs; nothing is uploaded
 * and nothing leaves the device. A write that fails is recorded as a failure rather than dropped, because a log nobody
 * knows is missing is worse than no log.
 */
public final class FixStore {

    static final String FILE = "fixes.tsv";

    private FixStore() { }

    public static File file(Context c) {
        return new File(c.getFilesDir(), FILE);
    }

    public static List<String> read(Context c) {
        List<String> out = new ArrayList<String>();
        File f = file(c);
        if (!f.isFile()) return out;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.trim().length() > 0) out.add(line);
                }
            } finally { r.close(); }
        } catch (Throwable t) {
            Diagnostics.add("fix", "ملف التصحيحات ماتقريش", "", 0, "failed", t.getClass().getSimpleName());
        }
        return out;
    }

    /** Adds one correction and writes the whole list back; false when it could not be written. */
    public static boolean add(Context c, String kind, String wrong, String right) {
        List<String> next = FixLog.add(read(c), kind, wrong, right);
        try {
            FileOutputStream o = new FileOutputStream(file(c));
            try {
                OutputStreamWriter w = new OutputStreamWriter(o, StandardCharsets.UTF_8);
                for (int i = 0; i < next.size(); i++) {
                    w.write(next.get(i));
                    w.write("\n");
                }
                w.flush();
            } finally { o.close(); }
            return true;
        } catch (Throwable t) {
            Diagnostics.add("fix", "التصحيح ماتحفظش", kind, 0, "failed", t.getClass().getSimpleName());
            return false;
        }
    }
}
