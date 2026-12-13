package ai.ingobia.voice;

import android.graphics.Bitmap;

import com.googlecode.tesseract.android.TessBaseAPI;

import java.io.File;

/**
 * The Arabic engine, called once per picture and thrown away.
 *
 * It reads what is on the image and nothing else: the decision about what that text means is `PictureRead`'s,
 * and the amount is his to confirm on the screen that follows. The model is not in the APK; it is the download
 * he chooses, and it only counts when its size and hash are the ones that were measured (`PictureRead.modelOk`).
 *
 * A failure here is a sentence, never an exception into the caller and never a made-up number.
 */
public final class TessRead {

    /** Where the downloaded model lives: the app's own files, so no permission and no other app can write it. */
    static final String DIR = "tessdata";
    static final String LANG = "ara";

    private TessRead() { }

    /** The folder the engine expects as its data path (it appends `tessdata/` itself). */
    static File dataRoot(android.content.Context c) {
        File root = new File(c.getFilesDir(), "tess");
        File data = new File(root, DIR);
        if (!data.isDirectory()) data.mkdirs();
        return root;
    }

    static File modelFile(android.content.Context c) {
        return new File(new File(dataRoot(c), DIR), LANG + ".traineddata");
    }

    /** Is the engine usable on this phone right now? The model must be there and be the measured one. */
    public static boolean ready(android.content.Context c) {
        if (c == null) return false;
        File f = modelFile(c);
        if (!f.isFile() || f.length() != PictureRead.MODEL_BYTES) return false;
        try {
            byte[] all = new byte[(int) f.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            try {
                int off = 0;
                while (off < all.length) {
                    int n = in.read(all, off, all.length - off);
                    if (n < 0) break;
                    off += n;
                }
                if (off < all.length) return false;
            } finally { in.close(); }
            return PictureRead.modelOk(all);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Reads the picture. Empty string when the engine is not usable or could not read anything. */
    public static String text(android.content.Context c, Bitmap bmp) {
        if (c == null || bmp == null || !ready(c)) return "";
        TessBaseAPI api = new TessBaseAPI();
        try {
            if (!api.init(dataRoot(c).getAbsolutePath(), LANG)) return "";
            api.setImage(bmp);
            String out = api.getUTF8Text();
            return out == null ? "" : out;
        } catch (Throwable t) {
            return "";
        } finally {
            try { api.end(); } catch (Throwable ignored) { }
        }
    }
}
