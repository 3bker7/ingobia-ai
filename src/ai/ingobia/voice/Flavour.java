package ai.ingobia.voice;

import android.content.Context;

/**
 * Which build this is, asked of the installed file rather than of a flag.
 *
 * Two builds are published from the same source: the real one, which carries the offline engine's native
 * libraries, and the no-native flavour, which carries none and hears through the phone's own recogniser. The
 * flavour must not offer the 30.7 MB pack, because there is no engine in it to load the pack: the download would
 * spend his data and change nothing. Asking the installed APK whether it has a native library directory is the
 * only answer that cannot go stale.
 */
public final class Flavour {

    public static final String NO_ENGINE_SAID =
            "النسخة دي بتسمع بمحرك التليفون نفسه — مفيش حزمة تنزّلها، ومفيش سماع أوفلاين فيها";
    public static final String NO_ENGINE_SHORT = "سماع بمحرك التليفون";

    private Flavour() { }

    /** True when this build carries the native engine. False is the no-native flavour. */
    public static boolean hasEngine(Context c) {
        if (c == null) return false;
        try {
            String dir = c.getApplicationInfo().nativeLibraryDir;
            if (dir == null || dir.length() == 0) return false;
            java.io.File d = new java.io.File(dir);
            String[] files = d.list();
            if (files == null) return false;
            for (int i = 0; i < files.length; i++) if (files[i] != null && files[i].endsWith(".so")) return true;
            return false;
        } catch (Throwable t) {
            // unreadable is treated as "no engine": the safe direction is not promising a download
            return false;
        }
    }

    /** The line the log page and the report carry, so which build he has is never a guess. */
    public static String line(Context c) {
        return hasEngine(c) ? "النسخة: بالمحرك الأوفلاين" : "النسخة: " + NO_ENGINE_SHORT;
    }
}
