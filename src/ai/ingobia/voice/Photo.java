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

    /** The sentence rewritten to the camera request, or "" when it is not a photo request. */
    public static String rewrite(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(Normalize.of(said)).trim();
        String[] w = n.split("\\s+");
        boolean verb = false, photo = false;
        for (int i = 0; i < w.length; i++) {
            if (w[i].equals("خد") || w[i].equals("خذ") || w[i].equals("التقط") || w[i].equals("التقطي")
                    || w[i].equals("صور") || w[i].equals("صوري") || w[i].equals("صورلي")) verb = true;
            if (w[i].equals("صوره") || w[i].equals("صورة") || w[i].equals("فوتو") || w[i].equals("سيلفي")) photo = true;
        }
        if (!verb || !photo) return "";
        return OPEN_CAMERA;
    }
}
