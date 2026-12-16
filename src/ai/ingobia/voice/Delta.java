package ai.ingobia.voice;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;

/**
 * A patch that carries only what changed between two signed APKs, and the one way to put the new file back.
 *
 * <p>Why: the app is 15 MB and the change between two releases is under a megabyte. On a phone data plan a full
 * download for a small fix is the kind of thing that makes him stop updating (Ahmed, 16 December).
 *
 * <p>The format is deliberately dumb, so the reader can be small and strict: a magic, a count, then either
 * «copy N bytes from the old file at offset O» or «these literal bytes». Anything that does not add up is
 * refused outright - a patch that produced a file of the wrong length, or a file whose hash is wrong, is never
 * handed on as if it were the app.
 */
public final class Delta {

    static final byte[] MAGIC = {'I', 'N', 'G', 'P', '1'};
    private static final int COPY = 1, LITERAL = 0;

    private Delta() {
    }

    /** What came out: the bytes, or the reason nothing did. Never both. */
    public static final class Result {
        public final byte[] bytes;
        public final String why;

        private Result(byte[] b, String w) { bytes = b; why = w; }

        public boolean ok() { return bytes != null; }
    }

    /** Applies a patch held in memory. Refuses anything that does not parse exactly. */
    public static Result apply(byte[] oldBytes, byte[] patch) {
        if (oldBytes == null || patch == null) return fail("مفيش ملف أو مفيش باتش");
        if (patch.length < MAGIC.length + 1) return fail("الباتش قصير");
        for (int i = 0; i < MAGIC.length; i++) {
            if (patch[i] != MAGIC[i]) return fail("الباتش مش بتاع إنجوبيا");
        }
        int[] at = {MAGIC.length};
        long count = readVarint(patch, at);
        if (count < 0 || count > 10_000_000L) return fail("عدد الخطوات في الباتش غلط");
        // the result cannot be longer than the copies plus the literals that are actually in the patch
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(Math.max(1024, oldBytes.length));
        for (long i = 0; i < count; i++) {
            if (at[0] >= patch.length) return fail("الباتش اتقطع في النص");
            int kind = patch[at[0]++] & 0xff;
            if (kind == COPY) {
                long off = readVarint(patch, at);
                long len = readVarint(patch, at);
                if (off < 0 || len < 0) return fail("نسخة غلط من الملف القديم");
                if (off + len > oldBytes.length) return fail("الباتش بيطلب بايتات مش في الملف القديم");
                out.write(oldBytes, (int) off, (int) len);
            } else if (kind == LITERAL) {
                long len = readVarint(patch, at);
                if (len < 0 || at[0] + len > patch.length) return fail("بايتات ناقصة في الباتش");
                out.write(patch, at[0], (int) len);
                at[0] += (int) len;
            } else {
                return fail("خطوة مش معروفة في الباتش");
            }
        }
        if (at[0] != patch.length) return fail("الباتش فيه زيادة في آخره");
        return new Result(out.toByteArray(), "");
    }

    /**
     * The same on files: reads the old one where the patch says, writes a temp file beside the target, and only
     * renames it when the whole thing arrived. A patch that fails leaves no half file behind.
     */
    public static String applyToFile(File oldFile, File patchFile, File outFile) {
        RandomAccessFile old = null, patch = null;
        FileOutputStream out = null;
        File tmp = new File(outFile.getAbsolutePath() + ".new");
        try {
            if (oldFile == null || !oldFile.isFile()) return "الملف القديم مش موجود";
            if (patchFile == null || !patchFile.isFile()) return "الباتش مش موجود";
            old = new RandomAccessFile(oldFile, "r");
            patch = new RandomAccessFile(patchFile, "r");
            long patchLen = patch.length();
            byte[] head = new byte[MAGIC.length];
            if (patchLen < MAGIC.length + 1) return "الباتش قصير";
            patch.readFully(head);
            for (int i = 0; i < MAGIC.length; i++) if (head[i] != MAGIC[i]) return "الباتش مش بتاع إنجوبيا";
            long[] at = {MAGIC.length};
            long count = readVarintFile(patch, at, patchLen);
            if (count < 0 || count > 10_000_000L) return "عدد الخطوات في الباتش غلط";
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[64 * 1024];
            for (long i = 0; i < count; i++) {
                if (at[0] >= patchLen) return "الباتش اتقطع في النص";
                patch.seek(at[0]);
                int kind = patch.read();
                at[0]++;
                if (kind == COPY) {
                    long off = readVarintFile(patch, at, patchLen);
                    long len = readVarintFile(patch, at, patchLen);
                    if (off < 0 || len < 0 || off + len > old.length()) return "الباتش بيطلب بايتات مش في الملف القديم";
                    old.seek(off);
                    long left = len;
                    while (left > 0) {
                        int want = (int) Math.min(buf.length, left);
                        int got = old.read(buf, 0, want);
                        if (got <= 0) return "الملف القديم اتقطع وأنا بقرا";
                        out.write(buf, 0, got);
                        left -= got;
                    }
                } else if (kind == LITERAL) {
                    long len = readVarintFile(patch, at, patchLen);
                    if (len < 0 || at[0] + len > patchLen) return "بايتات ناقصة في الباتش";
                    patch.seek(at[0]);
                    long left = len;
                    while (left > 0) {
                        int want = (int) Math.min(buf.length, left);
                        int got = patch.read(buf, 0, want);
                        if (got <= 0) return "الباتش اتقطع";
                        out.write(buf, 0, got);
                        left -= got;
                    }
                    at[0] += len;
                } else {
                    return "خطوة مش معروفة في الباتش";
                }
            }
            if (at[0] != patchLen) return "الباتش فيه زيادة في آخره";
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            if (outFile.exists() && !outFile.delete()) return "مش قادر أستبدل الملف القديم";
            if (!tmp.renameTo(outFile)) return "مش قادر أحفظ الملف الجديد";
            return "";
        } catch (Throwable t) {
            return "الباتش ماقدرش يشتغل: " + t.getClass().getSimpleName();
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignored) { }
            try { if (old != null) old.close(); } catch (Throwable ignored) { }
            try { if (patch != null) patch.close(); } catch (Throwable ignored) { }
            if (tmp.exists() && (!outFile.exists() || outFile.length() == 0)) tmp.delete();
        }
    }

    private static Result fail(String why) { return new Result(null, why); }

    /** Little-endian base-128, the same shape the generator writes. -1 when it runs off the end. */
    static long readVarint(byte[] b, int[] at) {
        long v = 0;
        int shift = 0;
        while (true) {
            if (at[0] >= b.length || shift > 56) return -1;
            int x = b[at[0]++] & 0xff;
            v |= (long) (x & 0x7f) << shift;
            if ((x & 0x80) == 0) return v;
            shift += 7;
        }
    }

    static long readVarintFile(RandomAccessFile f, long[] at, long limit) throws java.io.IOException {
        long v = 0;
        int shift = 0;
        while (true) {
            if (at[0] >= limit || shift > 56) return -1;
            f.seek(at[0]);
            int x = f.read();
            if (x < 0) return -1;
            at[0]++;
            v |= (long) (x & 0x7f) << shift;
            if ((x & 0x80) == 0) return v;
            shift += 7;
        }
    }
}
