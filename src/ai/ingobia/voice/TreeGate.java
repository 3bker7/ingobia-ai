package ai.ingobia.voice;

/**
 * Whether reading an app's screen is worth trying at all, and what an empty reading is allowed to mean.
 *
 * The dictionary carries hides_tree rows: one per app that keeps part of its screen away from the
 * accessibility tree, and one row for a whole subtree that is hidden outright. Those rows decide three
 * different outcomes, and the difference matters because the failure mode of ignoring them is that the
 * phone tells him «مفيش حاجة أتعلمها هنا» about a screen that is full of buttons it simply cannot see.
 *
 *   the tree is exposed      -> read it normally
 *   part of it is hidden     -> read it, but an empty reading is not proof that nothing is there
 *   all of it is hidden      -> do not read it, and say why, instead of reading nothing and reporting nothing
 *
 * Authority follows the dictionary's own rule: a documented or community row may stop a capture, a
 * model-written row may not. A model row can only add doubt, because refusing to learn an app on a
 * guessed row would take a working app away from him for no reason.
 */
public final class TreeGate {

    public static final int WORTH_TRYING = 0;
    public static final int WORTH_TRYING_DOUBT = 1;
    public static final int NOT_WORTH_TRYING = 2;

    private TreeGate() { }

    public static final class Verdict {
        public final int kind;
        public final String app;
        /** The row that decided it, for the log, or "" when nothing in the dictionary applied. */
        public final String row;
        public final String sentence;

        Verdict(int kind, String app, String row, String sentence) {
            this.kind = kind; this.app = app; this.row = row; this.sentence = sentence;
        }
    }

    /** The app as the dictionary writes it, from a package name or from the name on the icon. */
    public static String canonical(String pkgOrLabel) {
        if (pkgOrLabel == null) return "";
        String s = pkgOrLabel.trim().toLowerCase(java.util.Locale.ROOT);
        String mapped = PKG.get(s);
        if (mapped != null) return mapped;
        if (s.indexOf('.') >= 0) {
            // an unmapped package: its last segment is the closest thing to a name it has
            int cut = s.lastIndexOf('.');
            s = s.substring(cut + 1);
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '_' || c == '-' || c == '.') continue;
            sb.append(c);
        }
        return sb.toString();
    }

    /** The package names of the apps the dictionary names, so a package can find its own row. */
    private static final java.util.HashMap<String, String> PKG = new java.util.HashMap<String, String>();
    static {
        PKG.put("com.whatsapp", "whatsapp");
        PKG.put("com.whatsapp.w4b", "whatsappbusiness");
        PKG.put("com.facebook.katana", "facebook");
        PKG.put("com.facebook.lite", "facebooklite");
        PKG.put("com.facebook.orca", "messenger");
        PKG.put("com.instagram.android", "instagram");
        PKG.put("com.instagram.lite", "instagramlite");
        PKG.put("org.telegram.messenger", "telegram");
        PKG.put("org.telegram.plus", "telegram");
        PKG.put("com.zhiliaoapp.musically", "tiktok");
        PKG.put("com.ss.android.ugc.trill", "tiktok");
        PKG.put("com.snapchat.android", "snapchat");
        PKG.put("com.google.android.youtube", "youtube");
        PKG.put("com.google.android.apps.youtube.music", "youtubemusic");
        PKG.put("com.android.chrome", "chrome");
        PKG.put("com.google.android.googlequicksearchbox", "google");
        PKG.put("com.google.android.gm", "gmail");
        PKG.put("com.google.android.apps.docs", "drive");
        PKG.put("com.google.android.apps.maps", "maps");
        PKG.put("com.reddit.frontpage", "reddit");
        PKG.put("com.pinterest", "pinterest");
        PKG.put("com.notion.id", "notion");
        PKG.put("com.trendyol", "trendyol");
        PKG.put("com.amazon.sellerapp", "amazonseller");
    }

    /**
     * The decision for one app. `flutter` is whether the app on this phone carries a Flutter runtime,
     * which is the one generic hides_tree condition that can be checked without opening the app.
     */
    public static Verdict forApp(Dict dict, String pkg, String label, boolean flutter) {
        String pkgName = canonical(pkg);
        String labelName = canonical(label);
        if (dict == null) return new Verdict(WORTH_TRYING, labelName, "", "");
        String worst = "";
        int kind = WORTH_TRYING;
        String deciding = "";
        for (int i = 0; i < dict.rows.size(); i++) {
            Dict.Row r = dict.rows.get(i);
            if (!Dict.HIDES_TREE.equals(r.kind) || r.dropped()) continue;
            String rowApp = canonical(r.app);
            boolean named = rowApp.length() > 0 && (rowApp.equals(pkgName) || rowApp.equals(labelName));
            boolean genericFlutter = r.app.toLowerCase(java.util.Locale.ROOT).startsWith("any flutter");
            if (!named && !(genericFlutter && flutter)) continue;
            int thisKind = severity(r);
            if (thisKind > kind) {
                kind = thisKind;
                deciding = r.app + " — " + r.key + (r.confidence.length() > 0 ? " · " + r.confidence : "");
            }
            worst = r.app;
        }
        if (kind == WORTH_TRYING) return new Verdict(WORTH_TRYING, labelName.length() > 0 ? labelName : pkgName, "", "");
        String app = label != null && label.trim().length() > 0 ? label.trim() : worst;
        return new Verdict(kind, app, deciding, kind == NOT_WORTH_TRYING ? noSentence(app) : doubtSentence(app));
    }

    /**
     * What a hides_tree row is allowed to do, from its key and its confidence. "yes" is a whole subtree
     * hidden, anything else is partial. Only a row that was not written by a model may stop a capture.
     */
    static int severity(Dict.Row r) {
        boolean whole = "yes".equalsIgnoreCase(r.key.trim()) || "true".equalsIgnoreCase(r.key.trim());
        if (!whole) return WORTH_TRYING_DOUBT;
        if (r.isModel()) return WORTH_TRYING_DOUBT;      // a guessed "yes" may add doubt, never refuse
        return NOT_WORTH_TRYING;
    }

    /** Said before a capture is skipped, so a skip is never silent and never sounds like an empty screen. */
    public static String noSentence(String app) {
        return "«" + app + "» مش بيوري شاشته للقراية — مش هحاول أقراها";
    }

    /** Said when a capture on a partly hidden app came back empty: the honest version of «مفيش حاجة هنا». */
    public static String doubtSentence(String app) {
        return "«" + app + "» بيخبّي جزء من شاشته — يمكن فيه حاجة مش باينة";
    }

    /** The empty-reading sentence for an app, replacing «مفيش حاجة أتعلمها هنا» when the app hides its tree. */
    public static String emptyReading(Verdict v) {
        if (v == null) return Capture.NOTHING;
        if (v.kind == NOT_WORTH_TRYING) return v.sentence;
        if (v.kind == WORTH_TRYING_DOUBT) return doubtSentence(v.app);
        return Capture.NOTHING;
    }

    /** The Diagnostics line: what the gate decided and from which row, so the decision is visible. */
    public static String line(Verdict v) {
        if (v == null || v.kind == WORTH_TRYING) return "";
        return "الشاشة: " + (v.kind == NOT_WORTH_TRYING ? "مش هتتقرا" : "هتتقرا بتحفّظ") + " — " + v.row;
    }
}
