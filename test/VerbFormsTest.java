import ai.ingobia.voice.ShippedPath;

/**
 * The forms he actually says, in the place the app actually runs: «ترن على هدير» is a call, and «عايز أصحى السبت الصبح»
 * is an alarm.
 *
 * <p>Measured, 16 December: «ترن على هدير» said nothing while «رن على هدير» called, and «عايز أصحى السبت الصبح» said
 * nothing while «صحيني السبت الصبح» set the alarm. The same decision was missing from five places, so it was added to
 * all of them.
 */
public class VerbFormsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String act(String s) {
        String[] out = new String[1];
        return ShippedPath.act(s, true, true, out);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        t("CALL".equals(act("ترن على هدير")), "«ترن على هدير» is a call");
        t("CALL".equals(act("رن على هدير")), "and «رن على هدير» still is");
        t("CALL".equals(act("كلم هدير")), "and «كلم هدير» still is");
        t("ALARM".equals(act("عايز أصحى السبت الصبح")), "«عايز أصحى السبت الصبح» is an alarm");
        // and the guard that makes it safe: a story about himself is not a request
        String story = act("أنا بصحى الصبح بدري");
        t(!"ALARM".equals(story), "«أنا بصحى الصبح بدري» does not set an alarm: " + story);
        String story2 = act("أنا بصحى الساعة ستة كل يوم");
        t(!"ALARM".equals(story2), "«أنا بصحى الساعة ستة كل يوم» does not set an alarm: " + story2);
        t("ALARM".equals(act("صحيني السبت الصبح")), "and «صحيني السبت الصبح» still is");
        t("ALARM".equals(act("صحيلي السبت الصبح")), "and «صحيلي السبت الصبح» still is");
        // a sentence that only mentions waking up is not an alarm
        String talk = act("أنا بصحى الصبح بدري");
        t(!"ALARM".equals(talk), "«أنا بصحى الصبح بدري» does not set an alarm: " + talk);
        System.out.println(bad == 0 ? "VERBFORMS: PASS" : "VERBFORMS: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
