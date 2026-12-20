package ai.ingobia.voice;

/**
 * «خد صورة»: the camera, opened for him to take the picture.
 *
 * <p>Owner's seventh set, U35 (19 December): the app asked a question. It cannot press the shutter behind his back, and it should
 * not - but «خد صورة» is a request to take a photo, and the honest way to carry it out is to put the camera in his hand. The
 * sentence is rewritten to the one the app already knows («افتح الكاميرا»), so both the app and the mirror take the same path.
 */
public final class Photo {

    private Photo() { }

    static final String OPEN_CAMERA = "افتح الكاميرا";

    /**
     * «خد صورة» on its own does not say which picture: the camera in his hand, or the screen he is looking at.
     *
     * <p>Owner's seventh set, U35 (20 December, his second look): the sentence was taken as the camera and the camera
     * opened. The two are different acts on his phone, and the one word he did not say is the word that decides it -
     * so the app asks instead of picking. A sentence that says «كاميرا» or «سيلفي» is the camera; one that says
     * «الشاشة» or «لقطة» is the screenshot and never reaches here (Shot owns it).
     */
    public static final String QUESTION = "صورة بالكاميرا ولا لقطة شاشة؟";

    /** True when he asked for a picture without saying which kind. */
    public static boolean asks(String said) {
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (!isPhotoRequest(n)) return false;
        String[] w = n.split("\\s+");
        for (int i = 0; i < w.length; i++) {
            // «بالكاميرا» carries the preposition: it is the camera, said the way he says it
            String bare = w[i];
            if (bare.startsWith("بال") && bare.length() > 4) bare = bare.substring(3);
            else if (bare.startsWith("ب") && bare.length() > 4) bare = bare.substring(1);
            if (bare.equals("كاميرا") || bare.equals("الكاميرا") || bare.equals("كاميره") || bare.equals("سيلفي")) return false;
            if (w[i].equals("شاشه") || w[i].equals("شاشة") || w[i].equals("الشاشه") || w[i].equals("الشاشة")
                    || w[i].equals("لقطه") || w[i].equals("لقطة") || w[i].equals("سكرينشوت") || w[i].equals("سكرين")) return false;
        }
        return true;
    }

    private static boolean isPhotoRequest(String n) {
        if (n.length() == 0) return false;
        String[] w = n.split("\\s+");
        boolean verb = false, photo = false;
        for (int i = 0; i < w.length; i++) {
            if (w[i].equals("خد") || w[i].equals("خذ") || w[i].equals("التقط") || w[i].equals("التقطي")
                    || w[i].equals("صور") || w[i].equals("صوري") || w[i].equals("صورلي")) verb = true;
            if (w[i].equals("صوره") || w[i].equals("صورة") || w[i].equals("فوتو") || w[i].equals("سيلفي")) photo = true;
        }
        return verb && photo;
    }

    /** The sentence rewritten to the camera request, or "" when it is not a photo request or does not say which kind. */
    public static String rewrite(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (!isPhotoRequest(n) || asks(n)) return "";
        return OPEN_CAMERA;
    }
}
