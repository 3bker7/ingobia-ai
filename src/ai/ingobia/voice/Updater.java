package ai.ingobia.voice;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONObject;

/** In-app update: ask the site what the newest build is, download it, hand it to Android's installer. */
public final class Updater {

    public static final String VERSION_URL = "https://3bker7.github.io/ingobia-ai/version.json";
    public static final String ACTION_STATUS = "ai.ingobia.voice.INSTALL_STATUS";

    public interface Check {
        void onResult(int code, String name, String apkUrl, String notes, String sha256);
        void onError(String message);
    }

    public interface Progress {
        void onProgress(long done, long total);
        void onDone(boolean ok, String message);
    }

    private Updater() { }

    public static String versionName(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return p.versionName == null ? "?" : p.versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    public static int versionCode(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) return (int) p.getLongVersionCode();
            return p.versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static boolean canInstall(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                return c.getPackageManager().canRequestPackageInstalls();
            } catch (Throwable t) {
                return false;
            }
        }
        return true;
    }

    public static void openInstallPermission(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
            i.setData(Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            android.widget.Toast.makeText(c, "مش قادر أفتح شاشة السماح — افتحها من الإعدادات",
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    /** The patch published for the version on his phone, when there is one. */
    public static final class Patch {
        public final int fromCode;
        public final String url;
        public final String sha256;
        public final String resultSha256;
        public final long size;

        Patch(int fromCode, String url, String sha256, String resultSha256, long size) {
            this.fromCode = fromCode; this.url = url; this.sha256 = sha256; this.resultSha256 = resultSha256;
            this.size = size;
        }
    }

    private static volatile Patch lastPatch;

    /**
     * Every patch the site listed, one per version it was made from.
     *
     * <p>The site published a patch only from the version just before, so a phone on an older stable version - his own,
     * 5.74 and 7.83 - paid for the whole fifteen megabytes every time (owner's request through the parent, 20 December:
     * «عاوزها توفر ف النت بأقصى قدر ممكن»). Now the site lists a patch from each stable version it keeps, and the phone
     * takes the one made from the version it is actually running.
     */
    private static volatile java.util.List<Patch> lastPatches = new java.util.ArrayList<Patch>();

    /** The patch from the last check, or null when the server listed none. */
    public static Patch lastPatch() { return lastPatch; }

    /** The patch made from the version on his phone, or null when the site listed none for it. */
    public static Patch lastPatchFor(int installedCode) {
        java.util.List<Patch> list = lastPatches;
        if (list == null || installedCode <= 0) return null;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) != null && list.get(i).fromCode == installedCode) return list.get(i);
        }
        return null;
    }

    /** Every patch the site listed, newest first, so the screen can say what is available. */
    public static java.util.List<Patch> lastPatches() { return lastPatches; }

    private static volatile long lastApkSize;

    /** The size of the whole file the site published, in bytes, or 0 when the check did not say. */
    public static long lastApkSize() { return lastApkSize; }

    public static void check(final Check cb) {
        check(cb, 0);
    }

    /**
     * The same check, with one retry that is asked for by the caller: when the site answers with a version that is
     * not newer, the caller asks again with a fresh stamp before telling him there is nothing to install (main,
     * 27 December: «ولو النسخة اللي رجعت مش أحدث، جرّب مرة تانية بالكاش-باستر»).
     */
    public static void check(final Check cb, final int attempt) {
        new Thread(new Runnable() {
            public void run() {
                HttpURLConnection conn = null;
                try {
                    TurnMark.beginLong("download");   // a download can outlast the short cap: work, not a hang
                    conn = (HttpURLConnection) new URL(UpdateNotice.stamped(VERSION_URL, System.currentTimeMillis())).openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(15000);
                    conn.setRequestProperty("Cache-Control", "no-cache");
                    conn.connect();
                    if (conn.getResponseCode() != 200) {
                        cb.onError("مش قادر أوصل للسيرفر (" + conn.getResponseCode() + ")");
                        return;
                    }
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    InputStream in = conn.getInputStream();
                    byte[] b = new byte[8192];
                    int n;
                    while ((n = in.read(b)) > 0) bo.write(b, 0, n);
                    in.close();
                    JSONObject o = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
                    lastPatch = null;
                    lastApkSize = o.optLong("apkSize", 0L);
                    java.util.List<Patch> listed = new java.util.ArrayList<Patch>();
                    try {
                        JSONObject pt = o.optJSONObject("patch");
                        if (pt != null) {
                            lastPatch = new Patch(pt.optInt("fromCode", 0), pt.optString("url", ""),
                                    pt.optString("sha256", ""), pt.optString("resultSha256", ""),
                                    pt.optLong("size", 0L));
                            listed.add(lastPatch);
                        }
                    } catch (Throwable ignored) { }
                    try {
                        org.json.JSONArray arr = o.optJSONArray("patches");
                        for (int i = 0; arr != null && i < arr.length(); i++) {
                            JSONObject pt = arr.optJSONObject(i);
                            if (pt == null) continue;
                            Patch one = new Patch(pt.optInt("fromCode", 0), pt.optString("url", ""),
                                    pt.optString("sha256", ""), pt.optString("resultSha256", ""),
                                    pt.optLong("size", 0L));
                            boolean dup = false;
                            for (int k = 0; k < listed.size(); k++) if (listed.get(k).fromCode == one.fromCode) dup = true;
                            if (!dup && one.fromCode > 0 && one.url.length() > 0) listed.add(one);
                        }
                    } catch (Throwable ignored) { }
                    lastPatches = listed;
                    cb.onResult(o.optInt("versionCode", 0), o.optString("versionName", ""),
                            o.optString("apk", ""), o.optString("notes", ""), o.optString("sha256", ""));
                } catch (Throwable t) {
                    cb.onError("النت قطع أو السيرفر مش رادّ");
                } finally {
                    if (conn != null) conn.disconnect();
                    TurnMark.endLong();
                }
            }
        }).start();
    }

    /** Where the patch is written while it downloads. */
    public static File patchFile(Context c) {
        File dir = new File(c.getFilesDir(), "updates");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "ingobia-patch.bin");
    }

    /**
     * Rebuilds the new version from the app already installed and the patch. Returns null on success, or the
     * reason in his words - and on any failure nothing is left behind that could be installed by mistake.
     */
    public static String buildFromPatch(Context c, File patch, String resultSha) {
        File copy = null;
        try {
            android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(c.getPackageName(), 0);
            String installed = ai == null ? null : ai.sourceDir;
            if (installed == null) return "مش لاقي النسخة اللي على التليفون";
            File dir = new File(c.getFilesDir(), "updates");
            if (!dir.exists()) dir.mkdirs();
            copy = new File(dir, "installed.apk");
            copyFile(new File(installed), copy);
            File out = apkFile(c);
            if (out.exists() && !out.delete()) return "مش قادر أفضّي مكان النسخة الجديدة";
            String why = Delta.applyToFile(copy, patch, out);
            if (why.length() > 0) {
                if (out.exists()) out.delete();
                return why;
            }
            String got = sha256(out);
            if (resultSha == null || resultSha.trim().length() == 0 || !resultSha.trim().equalsIgnoreCase(got)) {
                // a rebuilt file whose hash is not the published one is not the new version
                out.delete();
                return "النسخة اللي طلعت من الباتش مش مطابقة — هنزّل النسخة كاملة";
            }
            return null;
        } catch (Throwable t) {
            return "الباتش ماقدرش يشتغل: " + t.getClass().getSimpleName();
        } finally {
            if (copy != null && copy.exists()) copy.delete();
            if (patch != null && patch.exists()) patch.delete();
        }
    }

    /** Copies one file to another, so the patch reads a stable copy and never the running app. */
    static void copyFile(File from, File to) throws java.io.IOException {
        java.io.FileInputStream in = new java.io.FileInputStream(from);
        java.io.FileOutputStream out = new java.io.FileOutputStream(to);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            out.getFD().sync();
        } finally {
            try { in.close(); } catch (Throwable ignored) { }
            try { out.close(); } catch (Throwable ignored) { }
        }
    }

    public static File apkFile(Context c) {
        File dir = new File(c.getFilesDir(), "updates");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "ingobia-ai-new.apk");
    }

    /** Blocking; call from a worker thread. Continues a half-finished download when the host allows it. */
    public static void download(Context c, String url, Progress p) {
        File target = apkFile(c);
        File part = new File(target.getAbsolutePath() + ".part");
        HttpURLConnection conn = null;
        try {
            long have = part.exists() ? part.length() : 0L;
            TurnMark.beginLong("download");   // a download can outlast the short cap: work, not a hang
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("Accept-Encoding", "identity");
            if (have > 0) conn.setRequestProperty("Range", "bytes=" + have + "-");
            conn.connect();
            int code = conn.getResponseCode();
            if (code != 200 && code != 206) {
                p.onDone(false, "السيرفر رفض التنزيل (" + code + ")");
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
            if (target.exists()) target.delete();
            if (!part.renameTo(target)) {
                p.onDone(false, "مش قادر أحفظ النسخة الجديدة");
                return;
            }
            p.onDone(true, "النسخة نزلت (" + (target.length() / 1024) + " كيلو)");
        } catch (Throwable t) {
            long kept = part.exists() ? part.length() : 0L;
            p.onDone(false, "التنزيل وقف — هيكمل من " + (kept / 1024) + " كيلو لما تحاول تاني");
        } finally {
            if (conn != null) conn.disconnect();
            TurnMark.endLong();
        }
    }

    /**
     * True when the file really is his next build. Shape is not enough: the archive must be signed by the same
     * key as the app running here, and its bytes must match the hash the site published for that version. Both
     * refusals say so in a sentence he can read, and the machine log records which check refused it.
     */
    public static String verifyApk(Context c, File apk, String declaredSha) {
        int verdict = UpdateTrust.UNREADABLE;
        try {
            if (!apk.exists() || apk.length() < 1024) return "الملف ناقص";
            java.io.FileInputStream in = new java.io.FileInputStream(apk);
            byte[] head = new byte[2];
            int n = in.read(head);
            in.close();
            if (n < 2 || head[0] != 'P' || head[1] != 'K') return "الملف مش برنامج صالح";
            PackageManager pm = c.getPackageManager();
            PackageInfo pi = pm.getPackageArchiveInfo(apk.getAbsolutePath(), PackageManager.GET_SIGNATURES);
            if (pi == null) return "مش قادر أقرا الملف";
            int code = Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
            Boolean same = sameSigner(c, pi);
            verdict = UpdateTrust.judge(code, versionCode(c), declaredSha, sha256(apk), same);
        } catch (Throwable t) {
            verdict = UpdateTrust.UNREADABLE;
        }
        Trail.add(c, "تحديث: " + UpdateTrust.code(verdict));
        return UpdateTrust.allowed(verdict) ? null : UpdateTrust.sentence(verdict);
    }

    /** True, false, or null when either side cannot be read: null is never treated as a match. */
    static Boolean sameSigner(Context c, PackageInfo archive) {
        try {
            PackageInfo mine = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
            Signature[] a = archive == null ? null : archive.signatures;
            Signature[] b = mine == null ? null : mine.signatures;
            if (a == null || b == null || a.length == 0 || b.length == 0) return null;
            java.util.HashSet<String> theirs = new java.util.HashSet<String>();
            for (Signature sg : a) if (sg != null) theirs.add(sg.toCharsString());
            for (Signature sg : b) {
                if (sg != null && theirs.contains(sg.toCharsString())) return Boolean.TRUE;
            }
            return Boolean.FALSE;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The file's SHA-256, lower case, or null when it cannot be read. */
    public static String sha256(File f) {
        java.io.FileInputStream in = null;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            in = new java.io.FileInputStream(f);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte x : d) sb.append(Character.forDigit((x >> 4) & 0xF, 16)).append(Character.forDigit(x & 0xF, 16));
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { }
        }
    }

    /** Hands the downloaded file to Android's package installer. Returns null on success, else the reason. */
    public static String install(Context c, File apk) {
        int id = -1;
        try {
            PackageInstaller pi = c.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams sp =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            sp.setAppPackageName(c.getPackageName());
            id = pi.createSession(sp);
            PackageInstaller.Session s = pi.openSession(id);
            boolean committed = false;
            try {
                OutputStream out = s.openWrite("base.apk", 0, apk.length());
                InputStream in = new FileInputStream(apk);
                byte[] buf = new byte[64 * 1024];
                int n;
                long written = 0;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    written += n;
                }
                out.flush();
                s.fsync(out);
                out.close();
                in.close();
                if (written <= 0) throw new java.io.IOException("empty");

                Intent i = new Intent(c, InstallReceiver.class);
                i.setAction(ACTION_STATUS);
                // The system puts EXTRA_STATUS into this intent before sending it, so the sender must be
                // able to change it; the intent names our own receiver, so no other app can answer for it.
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
                PendingIntent status = PendingIntent.getBroadcast(c, id, i, flags);
                // commit first, then close: closing the session before the commit cancels it
                s.commit(status.getIntentSender());
                committed = true;
                return null;
            } finally {
                try { s.close(); } catch (Throwable ignored) { }
                if (!committed) { try { pi.abandonSession(id); } catch (Throwable ignored) { } }
            }
        } catch (SecurityException se) {
            return "محتاج تسمح للبرنامج يثبّت نفسه";
        } catch (Throwable t) {
            String m = t.getMessage();
            return "أندرويد رفض التثبيت" + (m == null ? "" : " (" + m + ")");
        }
    }
}
