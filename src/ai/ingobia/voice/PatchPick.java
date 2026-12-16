package ai.ingobia.voice;

/**
 * Which way the new version comes: a small patch made from the version on his phone, or the whole file.
 *
 * <p>A patch is only worth trying when it was made from exactly the version he has; anything else and the app
 * spends his data on a download that cannot work. And whatever happens, the whole file is the way back.
 */
public final class PatchPick {

    public static final String PATCH = "patch";
    public static final String FULL = "full";

    /** Why the whole file is being downloaded, in his words, so the screen never says a bare failure. */
    public static final String NO_PATCH = "مفيش باتش للنسخة اللي عندك";
    public static final String WRONG_FROM = "الباتش معمول لنسخة تانية";
    public static final String PATCH_FAILED = "الباتش ماشتغلش — هنزّل النسخة كاملة";

    private PatchPick() {
    }

    /** The patch, or the whole file, with the reason. */
    public static String choose(int installedCode, int patchFromCode, boolean patchListed) {
        if (!patchListed) return FULL;
        if (installedCode <= 0) return FULL;
        if (patchFromCode != installedCode) return FULL;
        return PATCH;
    }

    public static String why(int installedCode, int patchFromCode, boolean patchListed) {
        if (!patchListed) return NO_PATCH;
        if (patchFromCode != installedCode) return WRONG_FROM;
        return "";
    }
}
