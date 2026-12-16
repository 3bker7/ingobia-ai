package ai.ingobia.voice;

import android.content.Context;
import android.graphics.Typeface;

/**
 * The Arabic face the design uses. It lives in assets, so it looks the same on every phone
 * instead of changing with the phone's own font (Ahmed, 16 December: «الخط العربي»).
 */
public final class Typefaces {

    private static Typeface regular;
    private static Typeface medium;
    private static Typeface bold;

    private Typefaces() {
    }

    public static Typeface of(Context c, int style) {
        if (c == null) return Typeface.DEFAULT;
        try {
            if ((style & Typeface.BOLD) != 0) {
                if (bold == null) bold = Typeface.createFromAsset(c.getAssets(), "fonts/NotoSansArabic-Bold.ttf");
                return bold;
            }
            if (medium == null) medium = Typeface.createFromAsset(c.getAssets(), "fonts/NotoSansArabic-SemiBold.ttf");
            return medium;
        } catch (Throwable t) {
            // no asset is not a reason to lose the screen: fall back to the phone's own face
            return regular(c);
        }
    }

    public static Typeface regular(Context c) {
        if (c == null) return Typeface.DEFAULT;
        if (regular == null) {
            try {
                regular = Typeface.createFromAsset(c.getAssets(), "fonts/NotoSansArabic-Regular.ttf");
            } catch (Throwable t) {
                regular = Typeface.DEFAULT;
            }
        }
        return regular;
    }

    /** Give one view the face, keeping its weight. */
    public static void apply(android.widget.TextView v, boolean heavy) {
        if (v == null) return;
        v.setTypeface(heavy ? of(v.getContext(), Typeface.BOLD) : regular(v.getContext()));
    }
}
