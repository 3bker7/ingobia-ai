package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * «كلامي اللي سمعته»: handing the file over, by his own press and to a place he picks.
 *
 * <p>MAIN INSTRUCTION, 21 December: HisWords keeps what he said and what the app did with it, on his phone, and the
 * next step is to hand it over through the app's own share path and measure it as a real set. The rule it must not
 * break is the one it was built on: nothing leaves on its own. So there is no upload here, no address, no schedule -
 * a press writes a copy in the app's own exports folder, opens the phone's own chooser, and he decides where it goes.
 * If he never presses it, the file never leaves the app's private directory.
 *
 * <p>What he is told is what it is: his words as the app heard them, not a summary and not a safe copy.
 */
public final class WordsShare {

    /** The button, and what the page says under it before anything is pressed. */
    public static final String LABEL = "ابعت كلامي اللي سمعته";
    public static final String NOTE = "كلامك زي ما التطبيق سمعه. مش بيتبعت لوحده — انت اللي بتختار فين.";

    public static final String EMPTY = "لسه مفيش كلام مسجّل";
    public static final String DONE = "اختار تبعتّه فين";
    public static final String FAILED = "مش قادر أجهّز الملف";

    private WordsShare() { }

    /**
     * Writes the copy and opens the chooser. Returns the sentence to say, and never says it was sent when it was not:
     * an empty file and a failed write each have their own words.
     */
    public static String share(Context c) {
        if (c == null) return FAILED;
        File src = new File(c.getFilesDir(), HisWords.NAME);
        if (HisWords.lines(src).isEmpty()) return EMPTY;
        try {
            File dir = c.getExternalFilesDir(ExportProvider.DIR);
            if (dir == null) return FAILED;
            if (!dir.exists() && !dir.mkdirs()) return FAILED;
            File out = new File(dir, HisWords.NAME);
            copy(src, out);
            Uri uri = ExportProvider.uriFor(c, out);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/tab-separated-values");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, "كلامي اللي إنجوبيا سمعه");
            c.startActivity(Intent.createChooser(i, LABEL));
            return DONE;
        } catch (Throwable t) {
            return FAILED;
        }
    }

    /** The bytes, unchanged: the file he sends is the file the app kept. */
    static void copy(File from, File to) throws java.io.IOException {
        InputStream in = new FileInputStream(from);
        try {
            OutputStream os = new FileOutputStream(to);
            try {
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) os.write(b, 0, n);
            } finally {
                os.close();
            }
        } finally {
            in.close();
        }
    }
}
