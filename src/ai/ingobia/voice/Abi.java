package ai.ingobia.voice;

/**
 * Whether the engines in this app can load on this phone at all.
 *
 * The native libraries are built for arm64 only. On a phone whose Android is 32-bit, the app installs,
 * the pack downloads 30.7 MB, and then the engine cannot open: nothing loads. The honest thing is to
 * know that before offering the download, say it in one sentence, and let the report carry the answer.
 */
public final class Abi {

    public static final String NEEDED = "arm64-v8a";

    private Abi() { }

    /** True when one of the phone's ABIs is the one the native libraries are built for. */
    public static boolean engineSupported(String[] abis) {
        if (abis == null) return false;
        for (int i = 0; i < abis.length; i++) if (NEEDED.equals(abis[i])) return true;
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
    public static final String CANNOT = "التليفون ده مش 64 بيت، ومحرك الحزمة محتاج 64 — تنزيلها مش هيفيده، "
            + "والسماع هيبقى من محرك التليفون نفسه";
}
