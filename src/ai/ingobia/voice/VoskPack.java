package ai.ingobia.voice;

import android.content.Context;
import android.os.StatFs;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The Vosk model as a download the owner opts into: three parts hosted on our own page, resumed one
 * part at a time, joined, checked by hash before anything is unpacked, then unpacked with a guard
 * against a path escaping the folder. One percentage for the download, one for the unpack, and every
 * step written to the log so a failure says where it stopped instead of "something went wrong".
 *
 * Nothing here runs on the main thread, and nothing here deletes a working model.
 */
public final class VoskPack {

    public static final long ZIP_BYTES = PackRules.ZIP_BYTES;
    public static final String ZIP_SHA = "8696c91f39ec67a08c513845cfac26dbd4e81937be4fba25233e6c5435c18ca9";
    /** What the files weigh once unpacked; measured, not guessed. */
    public static final long UNPACKED_BYTES = PackRules.UNPACKED_BYTES;
    // WHERE THE PARTS REALLY ARE (main, 27 December). The site is rebuilt from scratch on every publish and never
    // carried models/, so this URL answered 404 for the whole life of the feature: the in-app Arabic pack could not
    // download at all, and Ahmed's only way to get a working ear was Google's. The parts are committed in the repo,
    // and the raw host serves them with range requests, so the download resumes the same way it always did.
    public static final String BASE = "https://raw.githubusercontent.com/3bker7/ingobia-ai/main/models/vosk/";
    public static final String[] PARTS = {"part0", "part1", "part2"};
    private static final String PREFS = "ingobia";
    private static final String KEY_DIR = "vosk_model_dir";

    public interface Progress {
        /** «تنزيل» or «فك», 0..100, plus a plain line for the screen. */
        void onProgress(String stage, int percent, String line);
        void onDone(boolean ok, String why);
    }

    private VoskPack() { }

    public static File modelsRoot(Context c) { return new File(c.getFilesDir(), "models"); }

    public static File zipFile(Context c) { return new File(modelsRoot(c), "vosk-small-ar.zip"); }

    /** The folder that actually holds the model, or null when it is not installed. */
    public static File dir(Context c) {
        try {
            String saved = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_DIR, null);
            if (saved != null) {
                File f = new File(saved);
                if (looksLikeModel(f)) return f;
            }
            File found = findModel(modelsRoot(c), 0);
            if (found != null) {
                c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_DIR, found.getAbsolutePath()).commit();
            }
            return found;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The answer from the last look, so a screen can ask without walking 288 MB of files on the UI thread. */
    private static volatile Boolean cachedReady;
    private static volatile boolean looking;

    public static boolean ready(Context c) { return dir(c) != null; }

    /**
     * What a screen should call: never walks the disk on the UI thread. It answers from the last look,
     * and the first time (or after a download) it starts the walk in the background and calls back.
     */
    public static boolean readyCached(final Context c, final Runnable then) {
        if (cachedReady != null) return cachedReady.booleanValue();
        warm(c, then);
        return false;
    }

    /** Looks for the model folder off the UI thread, then calls back on it. */
    public static void warm(final Context c, final Runnable then) {
        if (looking) return;
        looking = true;
        new Thread(new Runnable() {
            public void run() {
                final boolean ok = dir(c) != null;
                cachedReady = Boolean.valueOf(ok);
                looking = false;
                if (then != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(then);
                }
            }
        }).start();
    }

    /** Called after a download or a delete so the next look is a real one. */
    public static void forget() { cachedReady = null; }

    /** A folder with the config, the decoding graph and the acoustic model — the three that must be there. */
    static boolean looksLikeModel(File d) { return PackRules.looksLikeModel(d); }

    /** Searches the unpacked tree for the model folder: the zip's root name is not assumed. */
    static File findModel(File root, int depth) { return PackRules.findModel(root, depth); }

    /** Downloads, checks and unpacks, on its own thread. */
    public static void install(final Context c, final Progress p) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                try { installNow(c, p); }
                catch (Throwable e) {
                    String m = e.getMessage();
                    log(c, "الحزمة وقفت: " + e.getClass().getSimpleName() + (m == null ? "" : " — " + m));
                    // the download resumes from whatever is already on disk, so a stop in the middle costs
                    // him the press, not the 30.7 MB
                    done(p, false, "الحزمة وقفت في النص — جرّب تكمّل، التنزيل بيكمّل من نفس المكان");
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static void installNow(Context c, Progress p) {
        File root = modelsRoot(c);
        if (!root.isDirectory() && !root.mkdirs()) { done(p, false, "مش قادر يعمل فولدر الحزمة"); return; }

        // room for the parts, the joined file and the unpacked model at the same time
        long need = PackRules.neededBytes();
        long free = freeBytes(root);
        log(c, "مساحة مطلوبة " + mb(need) + "، متاح " + mb(free));
        if (!PackRules.enoughSpace(free)) { done(p, false, PackRules.MSG_NO_SPACE); return; }

        log(c, "بداية تنزيل الحزمة (" + mb(ZIP_BYTES) + ")");
        if (!download(c, root, p)) return;

        File zip = zipFile(c);
        if (zip.length() != ZIP_BYTES) { done(p, false, "الحزمة ناقصة (" + zip.length() + " من " + ZIP_BYTES + ")"); return; }

        progress(p, "فك", 0, "بنتأكد من الحزمة");
        String sha = sha256(zip);
        log(c, "بصمة الحزمة " + (sha == null ? "مش مقروءة" : sha));
        if (!ZIP_SHA.equals(sha)) {
            zip.delete();
            done(p, false, "الحزمة ناقصة أو بايظة — نزّلها تاني");
            return;
        }

        // Unpacked beside the model, not over it: a half-unpacked tree written straight into «vosk» would leave
        // the engine reading a model that is missing files, and the phone would look like it lost its ear
        // (review of 16 December). The new tree is swapped in only when it is whole.
        File unpacked = new File(root, "vosk.new");
        File live = new File(root, "vosk");
        deleteTree(unpacked);
        progress(p, "فك", 1, "بنفك الحزمة");
        if (!unzip(c, zip, unpacked, p)) {
            deleteTree(unpacked);
            done(p, false, "فك الحزمة فشل — والموديل القديم زي ما هو");
            return;
        }
        zip.delete();                                  // the unpacked model is what we keep
        log(c, "اتفكت الحزمة، مسحنا الملف المضغوط");

        File model = findModel(unpacked, 0);
        if (model == null) {
            deleteTree(unpacked);
            done(p, false, "الحزمة اتفكت بس الموديل مش جواها — والموديل القديم زي ما هو");
            return;
        }
        // the swap: the old tree goes and the whole new one takes its name in one move
        deleteTree(live);
        if (!unpacked.renameTo(live)) { done(p, false, "مش قادر أحط الموديل الجديد في مكانه"); return; }
        model = findModel(live, 0);
        if (model == null) { done(p, false, "الموديل الجديد مش مقروء بعد ما اتحط"); return; }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_DIR, model.getAbsolutePath()).commit();
        log(c, "الموديل جاهز في " + model.getAbsolutePath());
        progress(p, "فك", 100, "خلصنا");
        done(p, true, "الحزمة جاهزة");
    }

    /** Deletes a folder and everything under it. Used only for a half-unpacked tree that never became the model. */
    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (int i = 0; i < kids.length; i++) deleteTree(kids[i]);
        f.delete();
    }

    /** The exception's own words, when it has any, for the trail. Never a secret on this path. */
    private static String msg(Throwable t) {
        String m = t == null ? null : t.getMessage();
        return m == null || m.length() == 0 ? "" : " — " + m;
    }

    /** One part at a time, resumed from what is already on disk, one percentage for the whole download. */
    private static boolean download(Context c, File root, Progress p) {
        long doneBytes = 0;
        for (int i = 0; i < PARTS.length; i++) {
            File part = new File(root, PARTS[i] + ".part");
            long expected = i == PARTS.length - 1 ? ZIP_BYTES - 2 * 52000000L : 52000000L;
            if (part.length() == expected) {
                doneBytes += part.length();
                log(c, PARTS[i] + ": موجود بالكامل (" + part.length() + ")");
                continue;
            }
            if (!one(c, part, BASE + PARTS[i], expected, p, doneBytes)) return false;
            doneBytes += part.length();
            log(c, PARTS[i] + ": خلص (" + part.length() + " بايت)");
        }
        progress(p, "تنزيل", 100, "التنزيل خلص");

        // join, and drop each part as soon as it is inside the whole file: the phone must never hold
        // the parts and the joined file and the unpacked model all at once
        File zip = zipFile(c);
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(zip, false);
            for (int i = 0; i < PARTS.length; i++) {
                File part = new File(root, PARTS[i] + ".part");
                FileInputStream in = new FileInputStream(part);
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                part.delete();
            }
            out.flush();
        } catch (Throwable t) {
            Trail.add(c, "فوسك تجميع: " + t.getClass().getSimpleName() + msg(t));
            log(c, "تجميع الأجزاء فشل: " + t.getClass().getSimpleName());
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) { }
        }
        log(c, "اتجمعت الأجزاء في " + zip.getName() + " (" + zip.length() + ")");
        return true;
    }

    private static boolean one(Context c, File part, String url, long expected, Progress p, long already) {
        long have = part.isFile() ? part.length() : 0;
        if (have > expected) { part.delete(); have = 0; }
        HttpURLConnection conn = null;
        InputStream in = null;
        OutputStream out = null;
        try {
            TurnMark.beginLong("download");   // a download can outlast the short cap: work, not a hang
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            if (have > 0) {
                conn.setRequestProperty("Range", "bytes=" + have + "-");
                String etag = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("vosk_etag_" + part.getName(), null);
                if (etag != null) conn.setRequestProperty("If-Range", etag);
            }
            int code = conn.getResponseCode();
            int mode = PackRules.resume(have, code);
            if (mode == PackRules.FAIL) {
                // the record names the URL and the code, so his next attempt can be diagnosed from here
                Trail.add(c, "فوسك " + part.getName() + ": HTTP " + code + " من " + BASE + part.getName()
                        + " (النطاق المطلوب من " + have + ")");
                log(c, part.getName() + ": الخادم رد " + code);
                done(p, false, code >= 400 ? PackRules.MSG_SERVER : PackRules.MSG_DROPPED);
                return false;
            }
            if (mode == PackRules.RESTART) {
                have = 0;                      // the whole file came, or our offset is stale: never append twice
            }
            String etag = conn.getHeaderField("ETag");
            if (etag != null) {
                c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("vosk_etag_" + part.getName(), etag).commit();
            }
            String type = conn.getContentType();
            long length = conn.getContentLength();
            long expectThis = expected - have;
            if (code == 200) expectThis = expected;
            if (!PackRules.acceptZip(type, length, expectThis) && code == 200) {
                log(c, part.getName() + ": رد مش ملف (" + type + "، " + length + ")");
                done(p, false, PackRules.MSG_SERVER);
                return false;
            }
            in = conn.getInputStream();
            out = new FileOutputStream(part, have > 0);
            byte[] buf = new byte[65536];
            long total = have;
            long last = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                total += n;
                long all = already + total;
                int percent = (int) (all * 100L / ZIP_BYTES);
                long now = System.currentTimeMillis();
                if (percent != last && now - last > 400) {      // a line a second, not a line a block
                    last = now;
                    progress(p, "تنزيل", percent, "بننزّل " + percent + "% (" + mb(all) + " من " + mb(ZIP_BYTES) + ")");
                }
                if (total >= expected) break;
            }
            out.flush();
            progress(p, "تنزيل", (int) ((already + total) * 100L / ZIP_BYTES), "بننزّل " + mb(already + total));
            return part.length() == expected;
        } catch (Throwable t) {
            // the per-part download is where a fast failure lands: class, message and URL
            Trail.add(c, "فوسك " + part.getName() + ": وقف عند " + part.length() + " — "
                    + t.getClass().getSimpleName() + msg(t) + " · " + BASE + part.getName());
            log(c, part.getName() + ": وقف عند " + (part.length()) + " — " + t.getClass().getSimpleName());
            return false;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { }
            if (out != null) try { out.close(); } catch (Throwable ignored) { }
            if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) { }
            TurnMark.endLong();
        }
    }

    /** Unpacks, refusing any entry that would land outside the folder. Percentage is bytes written. */
    private static boolean unzip(Context c, File zip, File into, Progress p) {
        ZipFile zf = null;
        try {
            if (!into.isDirectory() && !into.mkdirs()) return false;
            zf = new ZipFile(zip);
            long total = 0;
            List<? extends ZipEntry> entries = java.util.Collections.list(zf.entries());
            for (int i = 0; i < entries.size(); i++) {
                ZipEntry e = entries.get(i);
                if (!e.isDirectory()) total += Math.max(0, e.getSize());
            }
            if (total <= 0) { log(c, "الحزمة مفيهاش ملفات"); return false; }
            long written = 0;
            int last = -1;
            for (int i = 0; i < entries.size(); i++) {
                ZipEntry e = entries.get(i);
                File out = new File(into, e.getName());
                if (!PackRules.inside(into.getCanonicalPath(), out.getCanonicalPath())) {
                    log(c, "الحزمة فيها مسار غريب: " + e.getName());
                    return false;
                }
                if (e.isDirectory()) { out.mkdirs(); continue; }
                File parent = out.getParentFile();
                if (parent != null && !parent.isDirectory() && !parent.mkdirs()) return false;
                InputStream in = zf.getInputStream(e);
                OutputStream os = new FileOutputStream(out, false);
                byte[] buf = new byte[65536];
                int n;
                try {
                    while ((n = in.read(buf)) > 0) {
                        os.write(buf, 0, n);
                        written += n;
                        int percent = (int) (written * 100L / total);
                        if (percent != last) {
                            last = percent;
                            progress(p, "فك", percent, "بنفك " + percent + "%");
                        }
                    }
                } finally {
                    try { os.close(); } catch (Throwable ignored) { }
                    try { in.close(); } catch (Throwable ignored) { }
                }
            }
            return true;
        } catch (Throwable t) {
            Trail.add(c, "فوسك فك: " + t.getClass().getSimpleName() + msg(t));
            log(c, "فك الحزمة وقع: " + t.getClass().getSimpleName());
            return false;
        } finally {
            if (zf != null) try { zf.close(); } catch (Throwable ignored) { }
        }
    }

    static long freeBytes(File f) {
        try {
            StatFs s = new StatFs(f.getAbsolutePath());
            return s.getAvailableBytes();
        } catch (Throwable t) {
            return -1;
        }
    }

    static String sha256(File f) {
        FileInputStream in = null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            in = new FileInputStream(f);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < d.length; i++) sb.append(String.format("%02x", d[i]));
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { }
        }
    }

    private static String mb(long bytes) { return (bytes / (1024L * 1024L)) + " ميجا"; }

    private static void progress(Progress p, String stage, int percent, String line) {
        if (p == null) return;
        try { p.onProgress(stage, percent, line); } catch (Throwable ignored) { }
    }

    private static void done(Progress p, boolean ok, String why) {
        if (p == null) return;
        try { p.onDone(ok, why); } catch (Throwable ignored) { }
    }

    private static void log(Context c, String line) {
        Trail.add(c, line);
        Diagnostics.add("pack", "vosk", "", 0, "", line);
    }
}
