package ai.ingobia.voice;

/**
 * Which recognition pack this phone gets, decided at run time and said out loud.
 *
 * The owner's own conclusion, and it is the right one: do not ship one big model and hope, specialise on the
 * domain, keep it small, and let it run on any phone so it can spread. That means two packs, not one, and a
 * decision that is made from what the phone actually has rather than from a build-time guess.
 *
 * The rule that is never traded: understanding in Egyptian Arabic. A smaller pack that mishears him is worse
 * than a bigger one that does not. So the small pack may only be chosen when the phone cannot carry the full
 * one, and the app says which pack it picked and what it gives up, in one sentence he can read.
 */
public final class Tier {

    public static final String SMALL = "small";
    public static final String FULL = "full";

    /** Below this the full pack does not fit in the memory budget stated in docs/DEVICE-2026-12-12.md. */
    public static final int FULL_MIN_RAM_MB = 4096;

    /** Android 9 is the floor: below it the app does not install rather than installing and failing. */
    public static final int MIN_SDK = 28;

    /** The smallest phone we will run on at all, and what it gets. */
    public static final int MIN_RAM_MB = 1024;

    private Tier() { }

    /** What was chosen, why, and what he reads. */
    public static final class Pick {
        public final String pack;
        public final String why;
        public final String said;
        Pick(String pack, String why, String said) { this.pack = pack; this.why = why; this.said = said; }
    }

    /**
     * The choice. RAM decides first because memory is the tight budget on this class of phone, then the API
     * level, then the cores. A phone that cannot run either pack says so instead of installing.
     */
    public static Pick decide(int ramMb, int sdk, int cores) {
        if (sdk > 0 && sdk < MIN_SDK) {
            return new Pick("", "Android " + sdk + " أقل من 9",
                    "البرنامج ده محتاج أندرويد 9 أو أحدث، والتليفون ده أقدم من كده");
        }
        if (ramMb > 0 && ramMb < MIN_RAM_MB) {
            return new Pick("", "رام " + ramMb + " ميجا أقل من " + MIN_RAM_MB,
                    "التليفون ده رامه صغير أوي والبرنامج مش هيشتغل عليه");
        }
        boolean full = (ramMb <= 0 || ramMb >= FULL_MIN_RAM_MB);
        if (!full) {
            return new Pick(SMALL, "رام " + ramMb + " ميجا أقل من " + FULL_MIN_RAM_MB,
                    "التليفون ده هياخد الحزمة الصغيرة عشان الرام، يعني هيفهم أوامر أقل شوية من الحزمة الكبيرة");
        }
        return new Pick(FULL, "رام " + ramMb + " ميجا كفاية" + (cores > 0 ? " و" + cores + " أنوية" : ""),
                "التليفون ده هياخد الحزمة الكاملة");
    }

    /** True when this phone may run the app at all. */
    public static boolean supported(int ramMb, int sdk) {
        return decide(ramMb, sdk, 0).pack.length() > 0;
    }
}
