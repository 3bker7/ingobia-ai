import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

/**
 * Every capability word he says, with every verb that goes with it: 110 sentences.
 *
 * <p>Swept on 20 December and two of them were read as programs: «اقفل الطيران» opened nothing but went to the home
 * screen for an app called «شي ان», and «أطفي الداتا» did the same for «الهاتف». The program names come from the
 * near-name matcher, which is right for a real app and wrong for a switch on the phone. The test holds the whole
 * sweep, not the two rows: no sentence may end in silence, no switch word may be taken for a program, and the close
 * that does work («اقفل واتساب») must still work.
 */
public class CapabilitySweepTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] VERBS = {"شغل ", "طفي ", "أطفي ", "اقفل ", "افتح ", "وطي ", "علي ", "ارفع ", "زود ", "قلل "};
    static final String[] THINGS = {"الكشاف", "الفلاش", "النور", "الصوت", "النغمه", "الطيران", "البلوتوث",
            "الواي فاي", "الداتا", "الموبايل", "الشاشه"};
    /** The phone's own switches: a sentence about one of them is never a program to close. */
    static final String[] SWITCHES = {"الطيران", "الداتا", "البلوتوث", "الواي فاي"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");

        int n = 0, silent = 0, homeOnSwitch = 0, answered = 0;
        for (int v = 0; v < VERBS.length; v++) {
            for (int i = 0; i < THINGS.length; i++) {
                String said = VERBS[v] + THINGS[i];
                n++;
                String got = ShippedPath.act(said, true, true, new String[1]);
                if (got.length() == 0 || "NOTHING".equals(got)) { silent++; System.out.println("BAD  silence: «" + said + "»"); }
                else answered++;
                for (int k = 0; k < SWITCHES.length; k++) {
                    if (THINGS[i].equals(SWITCHES[k]) && "HOME".equals(got)) {
                        homeOnSwitch++;
                        System.out.println("BAD  home screen on a switch: «" + said + "» " + ShippedPath.detail(said));
                    }
                }
            }
        }
        t(silent == 0, "none of the " + n + " sentences ends in silence (" + silent + " did)");
        t(homeOnSwitch == 0, "no switch word is taken for a program to close (" + homeOnSwitch + " were)");
        t(answered == n, "every one of the " + n + " is answered: acted, asked or refused (" + answered + " were)");

        t("HOME".equals(ShippedPath.act("اقفل واتساب", true, true, new String[1])),
                "«اقفل واتساب» still goes to the home screen");
        t(!"HOME".equals(ShippedPath.act("اقفل الطيران", true, true, new String[1])),
                "«اقفل الطيران» is not a program: " + ShippedPath.act("اقفل الطيران", true, true, new String[1]));

        // a capability the entry hands over is the phone's own answer, not a program: «معلش طفي الفلاش» and
        // «خلاص خلي الصوت واطي» leave the entry as an OPEN_APP whose target is the capability id, and Runner.open
        // runs the capability rather than looking a program up (the gate there is what the owner asked for on
        // 17 December). What was wrong was the measurement reading that as a program launch - fixed in CorpusRun.
        t("TORCH".equals(ShippedPath.act("معلش طفي الفلاش", true, true, new String[1])),
                "and the path still turns the flash off: " + ShippedPath.act("معلش طفي الفلاش", true, true, new String[1]));
        t("VOLUME".equals(ShippedPath.act("خلاص خلي الصوت واطي", true, true, new String[1])),
                "and still turns the volume down: " + ShippedPath.act("خلاص خلي الصوت واطي", true, true, new String[1]));

        System.out.println("CapabilitySweepTest: " + n + " sentences, " + silent + " silent, " + homeOnSwitch
                + " taken for a program, " + answered + " answered");
        System.out.println(bad == 0 ? "CapabilitySweepTest: PASS" : "CapabilitySweepTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
