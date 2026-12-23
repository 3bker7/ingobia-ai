import ai.ingobia.voice.UpdateNotice;

/** Every sentence about an update has a fact behind it: the version on the phone, the site, or the install. */
public final class UpdateNoticeTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a newer version is said with its number: " + UpdateNotice.banner("5.76", 108),
                UpdateNotice.banner("5.76", 108).contains("5.76") && UpdateNotice.banner("5.76", 108).contains("تحديث"));
        ok("with no name it still names something", UpdateNotice.banner("", 108).contains("108"));
        // the version is printed once, on the line above this one: the card showed «الإصدار 5.76» and then
        // «عندك أحدث نسخة: 5.76» - the same number twice on one card (main, 23 December: one version visible)
        ok("up to date is said, never silence: " + UpdateNotice.upToDate("5.76"),
                UpdateNotice.upToDate("5.76").contains("أحدث نسخة"));
        ok("and the number is not said twice: " + UpdateNotice.upToDate("5.76"),
                !UpdateNotice.upToDate("5.76").contains("5.76"));
        ok("not with any other version either", !UpdateNotice.upToDate("8.109").contains("8.109")
                && !UpdateNotice.upToDate("441").contains("441"));
        ok("no net is not a failure of the app", UpdateNotice.noNet().contains("مفيش نت")
                && UpdateNotice.noNet().contains("شغال"));

        // --- after the install: the phone's own version against the one that was downloaded
        ok("a landed install says nothing at all", UpdateNotice.afterInstall(108, "5.76", 108, "5.76").equals(""));
        ok("a newer phone than the target is fine too", UpdateNotice.afterInstall(108, "5.76", 109, "5.77").equals(""));
        String mismatch = UpdateNotice.afterInstall(108, "5.76", 107, "5.75");
        ok("a mismatch names both versions: " + mismatch,
                mismatch.contains("5.76") && mismatch.contains("5.75") && mismatch.contains("ماحصلش"));
        ok("no install was started, nothing is claimed", UpdateNotice.afterInstall(0, "", 107, "5.75").equals(""));

        ok("a failure carries its reason", UpdateNotice.failed("البصمة مش مطابقة").contains("البصمة مش مطابقة"));
        // which way the update comes, and how much of his data it costs, before anything is downloaded
        // (Ahmed, 20 December: «عاوزها توفر في النت بأقصى قدر ممكن»)
        String patch = UpdateNotice.how(313, 313, true, 685331, 15103492);
        ok("a patch for his own version is said as small, with its size: " + patch,
                patch.contains("صغير") && patch.contains("٦٦٩") && !patch.contains("ميجا"));
        String full = UpdateNotice.how(106, 313, true, 685331, 15103492);
        ok("an old version has no patch and is told the whole file: " + full,
                full.contains("مفيش رقعة لنسختك") && full.contains("ميجا"));
        String none = UpdateNotice.how(313, 0, false, 0, 15103492);
        ok("and no published patch at all says so", none.contains("مفيش رقعة منشورة"));
        ok("a failure with no reason still says the update did not happen",
                UpdateNotice.failed("").contains("ماحصلش"));

        // --- when to ask again
        ok("never asked before means ask now", UpdateNotice.due(0, 1000));
        ok("asked a minute ago means do not ask", !UpdateNotice.due(1000, 1000 + 60 * 1000));
        ok("asked six hours ago means ask", UpdateNotice.due(1000, 1000 + UpdateNotice.EVERY_MS));

        System.out.println("UpdateNoticeTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
