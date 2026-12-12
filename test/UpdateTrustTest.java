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

        System.out.println("UpdateTrustTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
