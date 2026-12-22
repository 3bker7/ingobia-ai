package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Downloads the optional speech pack into the app's own files directory, so an app update keeps it
 * and only uninstalling removes it. Continues from where it stopped, but only when the file on the
 * server is still the same file: a resume that glues two versions together makes a broken model.
 */
public final class Pack {

    public static final String FILE_NAME = "ggml-tiny-q5_1.bin";
    public static final String URL = "https://3bker7.github.io/ingobia-ai/models/" + FILE_NAME;
    public static final long EXPECTED_BYTES = 32152673L;
    public static final String EXPECTED_SHA256 = "818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7";

    public static final int MISSING = 0;
    public static final int PARTIAL = 1;
    public static final int CORRUPT = 2;
    public static final int OK = 3;

    private static final String PREFS = "ingobia";
    private static final String KEY_TAG = "pack_resume_tag";

    private static volatile boolean cancelled;

    public static void cancel() { cancelled = true; }

    public interface Progress {
        void onProgress(long done, long total);
        void onDone(boolean ok, String message);
    }

    private Pack() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static File modelFile(Context c) {
        File dir = new File(c.getFilesDir(), "models");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, FILE_NAME);
    }

    /** Cheap check used by the UI thread: size only. */
    public static boolean ready(Context c) {
        File f = modelFile(c);
        return f.exists() && f.length() >= EXPECTED_BYTES - 1024;
    }

    /** Full check, including the hash. Run it off the UI thread. */
    public static int state(Context c) {
        File f = modelFile(c);
        if (!f.exists()) {
            File part = new File(f.getAbsolutePath() + ".part");
            return part.exists() && part.length() > 0 ? PARTIAL : MISSING;
        }
        if (f.length() < EXPECTED_BYTES - 1024) return CORRUPT;
        return hashMatches(f) ? OK : CORRUPT;
    }

    public static boolean hashMatches(File f) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[256 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < d.length; i++) sb.append(String.format("%02x", d[i]));
            return sb.toString().equalsIgnoreCase(EXPECTED_SHA256);
        } catch (Throwable t) {
            return false;
        }
    }

    /** «الحزمة: موجودة (30.7 ميجا) — بصمة صح — <المسار>» for the log, so a screenshot settles it. */
    public static String describe(Context c) {
        File f = modelFile(c);
        File part = new File(f.getAbsolutePath() + ".part");
        String path = f.getAbsolutePath();
        if (!f.exists()) {
            if (part.exists() && part.length() > 0) {
                return "الحزمة: ناقصة (" + (part.length() / (1024 * 1024)) + " من 30.7 ميجا نزلوا) — " + path;
            }
            return "الحزمة: مش موجودة — " + path;
        }
        long size = f.length();
        if (size < EXPECTED_BYTES - 1024) {
            return "الحزمة: ناقصة (" + (size / (1024 * 1024)) + " من 30.7 ميجا) — " + path;
        }
        boolean ok = hashMatches(f);
        return "الحزمة: " + (ok ? "موجودة وبصمتها صح" : "موجودة بس بصمتها غلط")
                + " (" + (size / (1024 * 1024)) + " ميجا) — " + path;
    }

    public static long sizeOnDisk(Context c) {
        File f = modelFile(c);
        if (f.exists()) return f.length();
        File part = new File(f.getAbsolutePath() + ".part");
        return part.exists() ? part.length() : 0L;
    }

    public static void delete(Context c) {
        File f = modelFile(c);
        if (f.exists()) f.delete();
        File part = new File(f.getAbsolutePath() + ".part");
        if (part.exists()) part.delete();
        prefs(c).edit().remove(KEY_TAG).commit();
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
        cancelled = false;
        for (int attempt = 0; attempt < Resume.MAX_TRIES; attempt++) {
            long have = part.exists() ? part.length() : 0L;
            long before = have;
            HttpURLConnection conn = null;
            try {
                TurnMark.beginLong("download");   // a download can outlast the short cap: work, not a hang
                conn = (HttpURLConnection) new URL(URL).openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("Accept-Encoding", "identity");
                String tag = prefs(c).getString(KEY_TAG, null);
                if (have > 0) {
                    conn.setRequestProperty("Range", "bytes=" + have + "-");
                    if (tag != null && tag.trim().length() > 0) conn.setRequestProperty("If-Range", tag);
                }
                conn.connect();
                int code = conn.getResponseCode();
                if (code != 200 && code != 206) {
                    p.onDone(false, "السيرفر رد " + code + " على " + URL);
                    return;
                }
                if (code == 200) have = 0;   // the server sent the whole file, so nothing to continue
                if (code == 206) {
                    long remote = Resume.total(conn.getHeaderField("Content-Range"));
                    if (!Resume.sameFile(remote, EXPECTED_BYTES)) {
                        // the file on the server is not the one this .part came from
                        part.delete();
                        prefs(c).edit().remove(KEY_TAG).commit();
                        continue;
                    }
                }
                String newTag = conn.getHeaderField("ETag");
                if (newTag == null || newTag.trim().length() == 0) newTag = conn.getHeaderField("Last-Modified");
                if (newTag != null && newTag.trim().length() > 0) {
                    prefs(c).edit().putString(KEY_TAG, newTag).commit();
                }
                int outcome = stream(c, conn, part, have, target, dir, p);
                if (outcome == DONE) return;
                if (outcome == CANCELLED) return;
                // the connection dropped in the middle: the bytes that arrived are already in the .part file,
                // so the next try asks for the rest instead of starting again
                long gained = (part.exists() ? part.length() : 0L) - before;
                if (Resume.retry(attempt, gained, cancelled)) continue;
                p.onDone(false, "الشبكة قطعت " + (gained > 0
                        ? "— نزّل " + (part.length() / (1024 * 1024)) + " من 30.7 ميجا، وكمّلت لما يكون فيه نت"
                        : "من غير ما تنزل حاجة — جرب لما يكون فيه نت"));
                return;
            } catch (SecurityException se) {
                p.onDone(false, "أندرويد رافض الشبكة للبرنامج: " + se.getClass().getSimpleName());
                return;
            } catch (java.net.UnknownHostException u) {
                p.onDone(false, "مفيش نت أو الاسم مش بيتحل (UnknownHostException)");
                return;
            } catch (java.net.SocketException se) {
                long gained = (part.exists() ? part.length() : 0L) - before;
                if (Resume.retry(attempt, gained, cancelled)) continue;
                p.onDone(false, "الشبكة اتقفلت في وش البرنامج: " + (se.getMessage() == null ? "SocketException" : se.getMessage())
                        + " — نزّل " + (part.length() / (1024 * 1024)) + " من 30.7 ميجا");
                return;
            } catch (java.io.FileNotFoundException fnf) {
                p.onDone(false, "الرابط مش موجود على السيرفر (404)");
                return;
            } catch (Throwable t) {
                String m = t.getMessage();
                p.onDone(false, "التنزيل وقف: " + t.getClass().getSimpleName() + (m == null ? "" : " — " + m));
                return;
            } finally {
                if (conn != null) conn.disconnect();
                TurnMark.endLong();
            }
        }
        p.onDone(false, "الملف اللي على السيرفر اتغير وأنا بنزّل — هينزل من الأول");
    }

    private static final int DONE = 0, DROPPED = 1, CANCELLED = 2, REFUSED = 3;

    /** Copies the body into the .part file, then only renames it when the whole size arrived. */
    private static int stream(Context c, HttpURLConnection conn, File part, long have,
                               File target, File dir, Progress p) throws Exception {
        long total = Resume.totalForProgress(conn.getContentLength(), have, EXPECTED_BYTES);
        InputStream in = conn.getInputStream();
        FileOutputStream out = new FileOutputStream(part, have > 0);
        byte[] buf = new byte[64 * 1024];
        long done = have;
        long last = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            if (cancelled) {
                out.flush();
                out.close();
                in.close();
                p.onDone(false, "وقفت — الملف محفوظ وهيكمل من نفس المكان");
                return CANCELLED;
            }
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
            // the body ended early: keep the bytes and let the caller continue from here
            return DROPPED;
        }
        if (!hashMatches(part)) {
            // a download that arrived damaged can never become right: drop it, keep everything else
            part.delete();
            p.onDone(false, "الملف نزل بايظ (البصمة مش مطابقة) — جرب تنزله تاني");
            return REFUSED;
        }
        // no delete first: on this filesystem the rename replaces the old file in one step, so a good
        // copy that is already on the phone is never lost to a failed save
        if (!part.renameTo(target)) {
            p.onDone(false, "مش قادر أحفظ الحزمة في " + dir.getAbsolutePath());
            return REFUSED;
        }
        prefs(c).edit().remove(KEY_TAG).commit();
        p.onProgress(target.length(), target.length());
        p.onDone(true, "الحزمة جاهزة (" + (target.length() / (1024 * 1024)) + " ميجا)");
        return DONE;
    }
}
