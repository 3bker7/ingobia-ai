import ai.ingobia.voice.EnginePick;
import ai.ingobia.voice.PackRules;
import ai.ingobia.voice.Diagnostics;

import java.io.File;
import java.io.FileOutputStream;

/** Every failure mode in docs/FAILURE-MODES-AR.md that can be checked without a phone. */
public class FailureTest {
    static int bad = 0;
    static void ok(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        Diagnostics.clear();
        File tmp = new File(System.getProperty("java.io.tmpdir"), "ingobia-fail-test");
        delete(tmp);
        tmp.mkdirs();

        // 1-2: room for the peak (parts + joined + unpacked) before anything starts
        long need = PackRules.neededBytes();
        ok(need / (1024 * 1024) == 487, "1 space: peak needed is 487 MB (104+104+288) -> " + (need / (1024 * 1024)) + " MB");
        ok(PackRules.MSG_NO_SPACE.indexOf("487") > 0, "1 space: the message carries the real number -> " + PackRules.MSG_NO_SPACE);
        ok(!PackRules.enoughSpace(400L * 1024 * 1024), "1 space: 400 MB is refused before downloading");
        ok(PackRules.enoughSpace(600L * 1024 * 1024), "1 space: 600 MB is accepted");
        ok(PackRules.enoughSpace(-1), "1 space: an unknown free size does not block");

        // 2-9: resume from the same byte, start over when the file changed
        ok(PackRules.resume(5000000L, 206) == PackRules.APPEND, "2 resume: 206 with bytes on disk appends");
        ok(PackRules.resume(5000000L, 200) == PackRules.RESTART, "2 resume: 200 restarts instead of doubling the file");
        ok(PackRules.resume(5000000L, 416) == PackRules.RESTART, "2 resume: 416 (offset past the end) restarts");
        ok(PackRules.resume(0, 206) == PackRules.RESTART, "9 resume: 206 with nothing on disk starts at zero");
        ok(PackRules.resume(5000000L, 404) == PackRules.FAIL, "9 resume: 404 is a failure, not a silent restart");
        ok(PackRules.resume(5000000L, 500) == PackRules.FAIL, "9 resume: 500 is a failure");

        // 10: a login page or a short body is not the pack
        ok(!PackRules.acceptZip("text/html; charset=utf-8", 1200, PackRules.ZIP_BYTES), "10 type: an HTML page is refused");
        ok(!PackRules.acceptZip("application/json", PackRules.ZIP_BYTES, PackRules.ZIP_BYTES), "10 type: a JSON error is refused");
        ok(PackRules.acceptZip("application/octet-stream", PackRules.ZIP_BYTES, PackRules.ZIP_BYTES), "10 type: a binary of the right size is accepted");
        ok(!PackRules.acceptZip("application/octet-stream", 1000, PackRules.ZIP_BYTES), "10 type: the wrong size is refused");
        ok(!PackRules.acceptZip(null, 1000, PackRules.ZIP_BYTES), "10 type: an unknown length that does not match is refused");

        // 10: an entry that would land outside the folder
        File root = new File(tmp, "unpack");
        root.mkdirs();
        File inside = new File(root, "am/final.mdl");
        File outside = new File(tmp, "escaped.mdl");
        ok(PackRules.inside(root.getCanonicalPath(), inside.getCanonicalPath()), "10 zip slip: a normal entry is allowed");
        ok(!PackRules.inside(root.getCanonicalPath(), outside.getCanonicalPath()), "10 zip slip: ../ escapes are refused");
        ok(!PackRules.inside(root.getCanonicalPath(), new File(root, "../x").getCanonicalPath()), "10 zip slip: a sibling folder is refused");

        // 8: the model folder is found wherever the zip put it, and a broken one is not a model
        File nested = new File(tmp, "vosk/vosk-model-small-ar-0.3");
        new File(nested, "conf").mkdirs();
        new File(nested, "graph").mkdirs();
        new File(nested, "am").mkdirs();
        write(new File(nested, "conf/model.conf"), "x");
        ok(PackRules.looksLikeModel(nested), "8 pack: a folder with conf, graph and am is a model");
        ok(PackRules.findModel(new File(tmp, "vosk"), 0) != null, "8 pack: the nested model folder is found without assuming its name");
        File half = new File(tmp, "half");
        new File(half, "conf").mkdirs();
        write(new File(half, "conf/model.conf"), "x");
        ok(!PackRules.looksLikeModel(half), "8 pack: a folder missing graph and am is refused");
        ok(PackRules.findModel(half, 0) == null, "8 pack: a half-unpacked folder is not used as a model");

        // 8: the hash decides, not the size
        File f = new File(tmp, "abc.bin");
        write(f, "abc");
        ok("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad".equals(VoskPack_sha256(f)),
                "8 pack: sha256 of a known file matches");
        ok(!PackRules.packProblem(false, PackRules.ZIP_BYTES + "", "deadbeef").isEmpty(), "8 pack: a bad hash has words for the owner");
        ok(PackRules.packProblem(true, "x", "y").isEmpty(), "8 pack: a ready pack has nothing to say");

        // 11: offline first — with the local pack in place nothing waits for a network
        EnginePick offline = EnginePick.decide("vosk", true, "", false, "", false);
        ok(offline.usable() && "vosk".equals(offline.name), "11 offline: the local engine listens with no network at all");
        ok(!EnginePick.decide("vosk", false, "الحزمة مش موجودة", false, "", false).usable(), "11 offline: with no pack it says so instead of trying the network");

        // 3-4: after the system kills the service, listening comes back only if he had it on
        ok(PackRules.shouldRestartListening(true, false), "3 restart: listening comes back after a kill");
        ok(!PackRules.shouldRestartListening(false, false), "3 restart: it stays off when he turned it off");
        ok(!PackRules.shouldRestartListening(true, true), "4 restart: nothing is started twice");
        ok(!PackRules.MSG_KILLED.isEmpty(), "4 restart: a kill has a line for the log");

        // 7: one retry after running out of memory, never a loop
        ok(PackRules.shouldRetryAfterMemory(0), "7 memory: the first failure is retried once");
        ok(!PackRules.shouldRetryAfterMemory(1), "7 memory: the second failure stops and talks to him");

        // 5-6: every failure has words, and no two say the same thing
        String[] messages = {PackRules.MSG_NO_SPACE, PackRules.MSG_BAD_FILE, PackRules.MSG_NO_NET,
                PackRules.MSG_SERVER, PackRules.MSG_MIC_OFF, PackRules.MSG_KILLED, PackRules.MSG_MEMORY,
                PackRules.MSG_LEARN_AGAIN};
        int distinct = 0;
        for (int i = 0; i < messages.length; i++) {
            if (messages[i] == null || messages[i].length() == 0) { bad++; System.out.println("BAD  empty message at " + i); }
            boolean dup = false;
            for (int j = 0; j < i; j++) if (messages[j].equals(messages[i])) dup = true;
            if (!dup) distinct++;
        }
        ok(distinct == messages.length, "5 words: " + messages.length + " failure messages, all different, none empty");

        delete(tmp);
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }

    static String VoskPack_sha256(File f) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        in.close();
        byte[] d = md.digest();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length; i++) sb.append(String.format("%02x", d[i]));
        return sb.toString();
    }

    static void write(File f, String s) throws Exception {
        File p = f.getParentFile();
        if (p != null && !p.isDirectory()) p.mkdirs();
        FileOutputStream out = new FileOutputStream(f, false);
        out.write(s.getBytes("UTF-8"));
        out.close();
    }

    static void delete(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (int i = 0; i < kids.length; i++) delete(kids[i]);
        }
        f.delete();
    }
}
