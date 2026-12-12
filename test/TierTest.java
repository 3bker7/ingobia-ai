import ai.ingobia.voice.Tier;

/**
 * Which pack a phone gets, and which phones get nothing.
 *
 * The owner's A1k is the weak tier by definition: 3 GB of RAM against the 4 GB the full pack needs. That is
 * the case these checks exist for, so it is the first one written.
 */
public class TierTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // his phone: Oppo A1k, 3 GB, Android 9
        Tier.Pick a1k = Tier.decide(3072, 28, 8);
        ok("his A1k is the small tier", Tier.SMALL.equals(a1k.pack));
        ok("and it says so in a sentence", a1k.said.length() > 20);
        ok("and says what it gives up", a1k.said.indexOf("أوامر أقل") >= 0);

        // a phone that can carry the full pack
        Tier.Pick big = Tier.decide(6144, 33, 8);
        ok("6 GB gets the full pack", Tier.FULL.equals(big.pack));
        ok("and is told so", big.said.length() > 5);

        // the floor: below Android 9 nothing installs, and the app says why rather than failing later
        Tier.Pick old = Tier.decide(3072, 26, 8);
        ok("Android 8 gets no pack", old.pack.length() == 0);
        ok("and is told it needs Android 9", old.said.indexOf("أندرويد 9") >= 0);
        ok("an old Android is not supported", !Tier.supported(3072, 26));

        // a phone with too little memory gets nothing either, and says so
        Tier.Pick tiny = Tier.decide(512, 29, 4);
        ok("512 MB gets no pack", tiny.pack.length() == 0);
        ok("and is told why", tiny.said.length() > 15);

        // 2 GB runs, on the small pack, which is the honest answer for that phone
        Tier.Pick two = Tier.decide(2048, 29, 8);
        ok("2 GB runs the small pack", Tier.SMALL.equals(two.pack));
        ok("2 GB is supported", Tier.supported(2048, 29));

        // an unknown RAM size is not treated as a failure, and does not silently pick the big pack for a
        // phone that did not say: it picks the full one only when it is told there is room
        Tier.Pick unknown = Tier.decide(0, 29, 8);
        ok("an unreadable RAM size still runs", unknown.pack.length() > 0);

        System.out.println("TierTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
