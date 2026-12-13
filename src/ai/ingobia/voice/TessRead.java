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

    private static DigitNet net;

    /**
     * The digit net, read out of the APK once and kept. It is the same file the training run wrote, packed as an
     * asset, and a build check keeps the packed copy and the trained copy byte for byte identical.
     */
    public static DigitNet net(android.content.Context c) {
        if (net != null) return net;
        if (c == null) return null;
        try {
            java.io.InputStream bin = c.getAssets().open("digit-net.bin");
            byte[] blob;
            try {
                blob = new byte[bin.available()];
                int off = 0;
                while (off < blob.length) {
                    int n = bin.read(blob, off, blob.length - off);
                    if (n < 0) break;
                    off += n;
                }
            } finally { bin.close(); }
            java.io.InputStream jis = c.getAssets().open("digit-net.bin.json");
            String json;
            try {
                byte[] raw = new byte[jis.available()];
                int off = 0;
                while (off < raw.length) {
                    int n = jis.read(raw, off, raw.length - off);
                    if (n < 0) break;
                    off += n;
                }
                json = new String(raw, "UTF-8");
            } finally { jis.close(); }
            net = DigitNet.fromJson(blob, json);
            return net;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The picture as the digit reader wants it: one byte of grey per pixel, the same numbers the training set had. */
    public static byte[] gray(android.graphics.Bitmap bmp) {
        if (bmp == null) return null;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 0 || h <= 0) return null;
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        byte[] out = new byte[w * h];
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            int r = (p >> 16) & 0xff;
            int g = (p >> 8) & 0xff;
            int b = p & 0xff;
            out[i] = (byte) ((r * 299 + g * 587 + b * 114) / 1000);
        }
        return out;
    }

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

    /**
     * The same picture, as words with the place each one sits.
     *
     * This is what lets the two readers meet: the engine says which word is «الإجمالي» and where the number beside
     * it is, and `DigitBind` reads that place again with the digit reader and takes the amount only when the two
     * agree. The engine has to produce its text before the iterator has anything in it, which is why the text is
     * asked for first. An engine that is not usable gives an empty list, never a guess.
     */
    public static java.util.List<DigitBind.Word> words(android.content.Context c, Bitmap bmp) {
        java.util.List<DigitBind.Word> out = new java.util.ArrayList<DigitBind.Word>();
        if (c == null || bmp == null || !ready(c)) return out;
        TessBaseAPI api = new TessBaseAPI();
        com.googlecode.tesseract.android.ResultIterator it = null;
        try {
            if (!api.init(dataRoot(c).getAbsolutePath(), LANG)) return out;
            api.setImage(bmp);
            api.getUTF8Text();
            it = api.getResultIterator();
            if (it == null) return out;
            int level = TessBaseAPI.PageIteratorLevel.RIL_WORD;
            it.begin();
            do {
                String text = it.getUTF8Text(level);
                android.graphics.Rect box = it.getBoundingRect(level);
                if (text != null && box != null && text.trim().length() > 0) {
                    out.add(new DigitBind.Word(text.trim(), box.left, box.top, box.right, box.bottom));
                }
            } while (it.next(level));
            return out;
        } catch (Throwable t) {
            return out;
        } finally {
            if (it != null) {
                try { it.delete(); } catch (Throwable ignored) { }
            }
            try { api.end(); } catch (Throwable ignored) { }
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
