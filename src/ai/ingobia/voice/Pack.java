package ai.ingobia.voice;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Downloads the optional speech pack into the app's own files directory, so an app update keeps it
 * and only uninstalling removes it. Continues from where it stopped when the host supports ranges.
 */
public final class Pack {

    public static final String FILE_NAME = "ggml-tiny-q5_1.bin";
    public static final String URL = "https://3bker7.github.io/ingobia-ai/models/" + FILE_NAME;
    public static final long EXPECTED_BYTES = 32152673L;

    public interface Progress {
        void onProgress(long done, long total);
        void onDone(boolean ok, String message);
    }

    private Pack() { }

    public static File modelFile(Context c) {
        File dir = new File(c.getFilesDir(), "models");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, FILE_NAME);
    }

    public static boolean ready(Context c) {
        File f = modelFile(c);
        return f.exists() && f.length() > 20L * 1024L * 1024L;
    }

    public static long sizeOnDisk(Context c) {
        File f = modelFile(c);
        return f.exists() ? f.length() : 0L;
    }

    public static void delete(Context c) {
        File f = modelFile(c);
        if (f.exists()) f.delete();
        File part = new File(f.getAbsolutePath() + ".part");
        if (part.exists()) part.delete();
    }

    /** Blocking download; call it from a worker thread. Every failure says what layer failed. */
    public static void download(Context c, Progress p) {
        File target = modelFile(c);
        File dir = target.getParentFile();
        if (dir == null || (!dir.exists() && !dir.mkdirs()) || !dir.canWrite()) {
            p.onDone(false, "مش قادر أكتب في مجلد البرنامج (" + (dir == null ? "مجلد غير معروف" : dir.getAbsolutePath()) + ")");
            return;
        }
        File part = new File(target.getAbsolutePath() + ".part");
        HttpURLConnection conn = null;
        try {
            long have = part.exists() ? part.length() : 0L;
            conn = (HttpURLConnection) new URL(URL).openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("Accept-Encoding", "identity");
            if (have > 0) conn.setRequestProperty("Range", "bytes=" + have + "-");
            conn.connect();
            int code = conn.getResponseCode();
            if (code != 200 && code != 206) {
                p.onDone(false, "السيرفر رد " + code + " على " + URL);
                return;
            }
            if (code == 200 && have > 0) have = 0;
            long total = conn.getContentLength() + have;
            InputStream in = conn.getInputStream();
            FileOutputStream out = new FileOutputStream(part, have > 0);
            byte[] buf = new byte[64 * 1024];
            long done = have;
            long last = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (done - last > 256 * 1024) {
                    last = done;
                    p.onProgress(done, total);
                }
            }
            out.flush();
            out.close();
            in.close();
            long got = part.length();
            if (got < EXPECTED_BYTES - 1024) {
                p.onDone(false, "الملف نزل ناقص (" + (got / (1024 * 1024)) + " من 30.7 ميجا) — هيكمل من نفس المكان");
                return;
            }
            if (target.exists()) target.delete();
            if (!part.renameTo(target)) {
                p.onDone(false, "مش قادر أحفظ الحزمة في " + dir.getAbsolutePath());
                return;
            }
            p.onProgress(target.length(), target.length());
            p.onDone(true, "الحزمة جاهزة (" + (target.length() / (1024 * 1024)) + " ميجا)");
        } catch (SecurityException se) {
            p.onDone(false, "أندرويد رافض الشبكة للبرنامج: " + se.getClass().getSimpleName());
        } catch (java.net.UnknownHostException u) {
            p.onDone(false, "مفيش نت أو الاسم مش بيتحل (UnknownHostException)");
        } catch (java.net.SocketException se) {
            p.onDone(false, "الشبكة اتقفلت في وش البرنامج: " + (se.getMessage() == null ? "SocketException" : se.getMessage()));
        } catch (java.io.FileNotFoundException fnf) {
            p.onDone(false, "الرابط مش موجود على السيرفر (404)");
        } catch (Throwable t) {
            String m = t.getMessage();
            p.onDone(false, "التنزيل وقف: " + t.getClass().getSimpleName() + (m == null ? "" : " — " + m));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
