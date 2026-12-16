import ai.ingobia.voice.Delta;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;

/**
 * The patch that carries a new version: it must rebuild the new file exactly, and it must refuse anything that
 * does not add up instead of handing over a broken app.
 */
public final class DeltaTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void varint(ByteArrayOutputStream out, long n) {
        while (true) {
            int b = (int) (n & 0x7f);
            n >>>= 7;
            if (n != 0) out.write(b | 0x80);
            else { out.write(b); return; }
        }
    }

    static byte[] copy(long off, long len) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(1); varint(o, off); varint(o, len);
        return o.toByteArray();
    }

    static byte[] literal(byte[] b) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(0); varint(o, b.length); o.write(b, 0, b.length);
        return o.toByteArray();
    }

    static byte[] patch(byte[]... ops) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write('I'); o.write('N'); o.write('G'); o.write('P'); o.write('1');
        varint(o, ops.length);
        for (byte[] op : ops) o.write(op, 0, op.length);
        return o.toByteArray();
    }

    public static void main(String[] a) throws Exception {
        // a file whose middle is the same and whose end changed: exactly the shape of two app versions
        byte[] oldFile = "ABCDEFالوسط012345".getBytes("UTF-8");
        byte[] newFile = "ABCDEFالوسط999999".getBytes("UTF-8");
        int head = "ABCDEF".getBytes("UTF-8").length;
        int mid = "الوسط".getBytes("UTF-8").length;
        byte[] p = patch(
                literal("ABCDEF".getBytes("UTF-8")),
                copy(head, mid),
                literal("999999".getBytes("UTF-8")));
        Delta.Result r = Delta.apply(oldFile, p);
        ok("the patch rebuilds the file: " + r.why, r.ok());
        ok("and the bytes are exactly the new file", r.ok() && java.util.Arrays.equals(r.bytes, newFile));

        // --- a patch that only copies the whole old file
        Delta.Result same = Delta.apply(oldFile, patch(copy(0, oldFile.length)));
        ok("copying everything gives the old file back", same.ok() && java.util.Arrays.equals(same.bytes, oldFile));

        // --- everything that does not add up is refused, and nothing half is returned
        ok("a foreign file is not a patch", !Delta.apply(oldFile, "hello world".getBytes("UTF-8")).ok());
        ok("a truncated patch is refused", !Delta.apply(oldFile, java.util.Arrays.copyOf(p, p.length - 3)).ok());
        ok("a copy past the end of the old file is refused", !Delta.apply(oldFile, patch(copy(0, oldFile.length + 5))).ok());
        ok("an unknown step is refused", !Delta.apply(oldFile, patch(new byte[]{7})).ok());
        ok("extra bytes at the end are refused",
                !Delta.apply(oldFile, concat(p, new byte[]{0})).ok());
        ok("a literal that claims more than it carries is refused",
                !Delta.apply(oldFile, patch(new byte[]{0, 50, 'x'})).ok());
        ok("nothing at all is refused", !Delta.apply(null, null).ok());

        // --- and the same on real files, because that is what the app will do
        File dir = new File(System.getProperty("java.io.tmpdir"), "delta-test");
        dir.mkdirs();
        File oldF = new File(dir, "old.bin"), patchF = new File(dir, "p.bin"), outF = new File(dir, "new.bin");
        write(oldF, oldFile);
        write(patchF, p);
        if (outF.exists()) outF.delete();
        String why = Delta.applyToFile(oldF, patchF, outF);
        ok("the file version works: " + why, why.length() == 0);
        ok("and the file it writes is the new one", outF.isFile()
                && java.util.Arrays.equals(read(outF), newFile));
        ok("no temp file is left behind", !new File(outF.getAbsolutePath() + ".new").exists());

        // --- a bad patch on disk leaves no output at all
        File badOut = new File(dir, "bad.bin");
        if (badOut.exists()) badOut.delete();
        write(patchF, java.util.Arrays.copyOf(p, p.length - 2));
        String badWhy = Delta.applyToFile(oldF, patchF, badOut);
        ok("a broken patch says why", badWhy.length() > 0);
        ok("and writes nothing", !badOut.exists());
        ok("and leaves no temp file", !new File(badOut.getAbsolutePath() + ".new").exists());

        System.out.println("DeltaTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static byte[] concat(byte[] a, byte[] b) {
        byte[] o = new byte[a.length + b.length];
        System.arraycopy(a, 0, o, 0, a.length);
        System.arraycopy(b, 0, o, a.length, b.length);
        return o;
    }

    static void write(File f, byte[] b) throws Exception {
        FileOutputStream o = new FileOutputStream(f);
        o.write(b);
        o.close();
    }

    static byte[] read(File f) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        in.close();
        return o.toByteArray();
    }
}
