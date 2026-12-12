import ai.ingobia.voice.UpdateTrust;

/**
 * SEC-1: an update is installed only when it is signed by the same key AND its bytes match the published hash.
 * Neither check may be skipped, and a missing published hash is a refusal, not a shrug.
 */
public class UpdateTrustTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static final String SHA = "df606e7ad631fb7efa9165132c2afc15bf61f0ef6f4dabb2542d276cb2044ec7";

    /** SHA-256 of some bytes, lower case: the same thing Updater.sha256(File) computes on the phone. */
    static String sha(byte[] bytes) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(bytes);
        StringBuilder b = new StringBuilder(d.length * 2);
        for (int i = 0; i < d.length; i++) {
            b.append(Character.forDigit((d[i] >> 4) & 0xF, 16)).append(Character.forDigit(d[i] & 0xF, 16));
        }
        return b.toString();
    }

    public static void main(String[] a) {
        // the good case
        ok("a newer build, same signer, matching hash is allowed",
                UpdateTrust.judge(74, 73, SHA, SHA, Boolean.TRUE) == UpdateTrust.OK);
        ok("and only that one is allowed", UpdateTrust.allowed(UpdateTrust.OK));

        // identity outranks freshness
        ok("a newer build signed by someone else is refused",
                UpdateTrust.judge(74, 73, SHA, SHA, Boolean.FALSE) == UpdateTrust.SIGNER_DIFFERS);
        ok("an unreadable signer is refused",
                UpdateTrust.judge(74, 73, SHA, SHA, null) == UpdateTrust.UNREADABLE);
        ok("a signer mismatch is not allowed",
                !UpdateTrust.allowed(UpdateTrust.judge(99, 1, SHA, SHA, Boolean.FALSE)));

        // the hash we publish has to mean something
        ok("a missing published hash is refused",
                UpdateTrust.judge(74, 73, "", SHA, Boolean.TRUE) == UpdateTrust.NO_HASH_PUBLISHED);
        ok("a null published hash is refused",
                UpdateTrust.judge(74, 73, null, SHA, Boolean.TRUE) == UpdateTrust.NO_HASH_PUBLISHED);
        ok("different bytes are refused",
                UpdateTrust.judge(74, 73, SHA, SHA.replace('a', 'b'), Boolean.TRUE) == UpdateTrust.HASH_MISMATCH);
        ok("an unreadable downloaded file is refused",
                UpdateTrust.judge(74, 73, SHA, null, Boolean.TRUE) == UpdateTrust.UNREADABLE);

        // the old check, still there
        ok("the same version is refused",
                UpdateTrust.judge(73, 73, SHA, SHA, Boolean.TRUE) == UpdateTrust.NOT_NEWER);
        ok("an older version is refused",
                UpdateTrust.judge(72, 73, SHA, SHA, Boolean.TRUE) == UpdateTrust.NOT_NEWER);

        // hashes written two ways are the same hash
        ok("uppercase and colons compare equal",
                UpdateTrust.judge(74, 73, SHA.toUpperCase(), SHA, Boolean.TRUE) == UpdateTrust.OK);
        ok("a colon-separated hash compares equal",
                UpdateTrust.judge(74, 73, SHA.substring(0, 8) + ":" + SHA.substring(8), SHA, Boolean.TRUE)
                        == UpdateTrust.OK);
        ok("normalise strips separators", "abc".equals(UpdateTrust.normalise("A:B C\n")));

        // every refusal says the file will not be installed
        ok("hash mismatch says it will not install",
                UpdateTrust.sentence(UpdateTrust.HASH_MISMATCH).indexOf("مش هثبّت") >= 0);
        ok("signer mismatch says it will not install",
                UpdateTrust.sentence(UpdateTrust.SIGNER_DIFFERS).indexOf("مش هثبّت") >= 0);
        ok("no hash says it will not install",
                UpdateTrust.sentence(UpdateTrust.NO_HASH_PUBLISHED).indexOf("مش هثبّت") >= 0);
        ok("unreadable says it will not install",
                UpdateTrust.sentence(UpdateTrust.UNREADABLE).indexOf("مش هثبّت") >= 0);

        // and the log tokens are distinct
        ok("each verdict has its own code",
                !UpdateTrust.code(UpdateTrust.OK).equals(UpdateTrust.code(UpdateTrust.HASH_MISMATCH))
                        && !UpdateTrust.code(UpdateTrust.SIGNER_DIFFERS).equals(UpdateTrust.code(UpdateTrust.NO_HASH_PUBLISHED)));

        // ---- a real file, tampered with: the two steps the app takes on the downloaded APK are hashing the
        // file and judging it against the published hash. Both are exercised on bytes, not on a claim.
        try {
            java.io.File real = new java.io.File("assets/model.bin");
            byte[] good = java.nio.file.Files.readAllBytes(real.toPath());
            String published = sha(good);
            java.io.File copy = java.io.File.createTempFile("update", ".bin");
            java.nio.file.Files.write(copy.toPath(), good);
            ok("an untouched copy matches its own published hash",
                    UpdateTrust.judge(78, 77, published, sha(java.nio.file.Files.readAllBytes(copy.toPath())),
                            Boolean.TRUE) == UpdateTrust.OK);

            byte[] flipped = good.clone();
            flipped[flipped.length / 2] ^= 0x01;                 // one bit, in one byte
            java.nio.file.Files.write(copy.toPath(), flipped);
            int verdict = UpdateTrust.judge(78, 77, published,
                    sha(java.nio.file.Files.readAllBytes(copy.toPath())), Boolean.TRUE);
            ok("one flipped bit is refused as different bytes", verdict == UpdateTrust.HASH_MISMATCH);
            ok("and that refusal never reaches the installer", !UpdateTrust.allowed(verdict));
            ok("and he is told it will not be installed",
                    UpdateTrust.sentence(verdict).indexOf("مش هثبّت") >= 0);

            byte[] longer = new byte[good.length + 1];
            System.arraycopy(good, 0, longer, 0, good.length);
            java.nio.file.Files.write(copy.toPath(), longer);
            ok("a byte appended is refused too",
                    UpdateTrust.judge(78, 77, published,
                            sha(java.nio.file.Files.readAllBytes(copy.toPath())), Boolean.TRUE)
                            == UpdateTrust.HASH_MISMATCH);

            byte[] shorter = new byte[100];
            System.arraycopy(good, 0, shorter, 0, 100);
            java.nio.file.Files.write(copy.toPath(), shorter);
            ok("a truncated file is refused too",
                    UpdateTrust.judge(78, 77, published,
                            sha(java.nio.file.Files.readAllBytes(copy.toPath())), Boolean.TRUE)
                            == UpdateTrust.HASH_MISMATCH);
            copy.delete();
        } catch (Throwable t) {
            ok("the tampered-file checks could run: " + t, false);
        }

        System.out.println("UpdateTrustTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
