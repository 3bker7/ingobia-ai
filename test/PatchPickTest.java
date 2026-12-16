import ai.ingobia.voice.PatchPick;

/**
 * Which way a new version comes: the small patch when it was made from exactly the version on his phone, and the
 * whole file otherwise. Getting this wrong spends his data on a download that cannot work.
 */
public final class PatchPickTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("the patch is used when it was made from his version",
                PatchPick.PATCH.equals(PatchPick.choose(104, 104, true)));
        ok("a patch from another version is not used",
                PatchPick.FULL.equals(PatchPick.choose(103, 104, true)));
        ok("and the reason is said: " + PatchPick.why(103, 104, true),
                PatchPick.WRONG_FROM.equals(PatchPick.why(103, 104, true)));
        ok("no patch listed means the whole file", PatchPick.FULL.equals(PatchPick.choose(104, 104, false)));
        ok("and that reason is said too", PatchPick.NO_PATCH.equals(PatchPick.why(104, 104, false)));
        ok("an unreadable version number is not a match", PatchPick.FULL.equals(PatchPick.choose(0, 0, true)));
        ok("a failed patch falls back to the whole file, and says so",
                PatchPick.PATCH_FAILED.indexOf("كاملة") >= 0);
        ok("a newer phone still gets the whole file when the patch is for an older one",
                PatchPick.FULL.equals(PatchPick.choose(105, 104, true)));

        System.out.println("PatchPickTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
