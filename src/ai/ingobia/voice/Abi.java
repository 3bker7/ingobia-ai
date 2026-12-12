package ai.ingobia.voice;

/**
 * Whether the engines in this app can load on this phone at all.
 *
 * The native libraries are built for both ARM ABIs that Android phones of this age use: arm64-v8a and
 * armeabi-v7a. A phone that matches either one can run the offline engine, and a phone that matches neither
 * (an x86 emulator, for instance) cannot, which is worth knowing before offering a 30.7 MB download.
 */
public final class Abi {

    /** Both are shipped. Android picks the right directory at install time. */
    public static final String[] NEEDED = {"arm64-v8a", "armeabi-v7a"};

    private Abi() { }

    /** True when one of the phone's ABIs is one the native libraries are built for. */
    public static boolean engineSupported(String[] abis) {
        if (abis == null) return false;
        for (int i = 0; i < abis.length; i++) {
            String have = abis[i];
            if (have == null) continue;
            for (int k = 0; k < NEEDED.length; k++) if (NEEDED[k].equals(have)) return true;
        }
        return false;
    }

    /** The phone's ABI list as one comma-separated line, which is what the log page and the export carry. */
    public static String list(String[] abis) {
        if (abis == null || abis.length == 0) return "?";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < abis.length; i++) {
            if (i > 0) b.append(',');
            b.append(abis[i] == null ? "?" : abis[i]);
        }
        return b.toString();
    }

    /** What the report carries: the phone's first ABI and whether the engine can load, in one line. */
    public static String code(String[] abis) {
        String first = abis == null || abis.length == 0 ? "?" : abis[0];
        return first + (engineSupported(abis) ? " · محرك الحزمة ينفع" : " · محرك الحزمة مش هينفع");
    }

    /** What he is told when the pack cannot help on this phone, instead of a download that cannot work. */
    public static final String CANNOT = "التليفون ده معماريته مش من الاتنين اللي المحرك مبني لهم — تنزيل الحزمة "
            + "مش هيفيده، والسماع هيبقى من محرك التليفون نفسه";
}
