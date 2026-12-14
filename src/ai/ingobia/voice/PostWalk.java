package ai.ingobia.voice;

/**
 * «انشر بوست ع الفيسبوك»: the half that was missing.
 *
 * <p>What the app does today is open the app the post would go in and say the post itself is his press. The
 * words he said were carried but never put anywhere, so he still had to type them. This is the walk that fills
 * the box: open the composer, put his words in it, and stop.
 *
 * <p>It stops before the publish button on purpose. A post is his name in front of his friends: the words and
 * the audience are his, and the last press stays his. Nothing here taps that button, and there is no version of
 * this class that does.
 *
 * <p>It is a {@link Template}, not a route: the steps come from Facebook's own help page, and a help page is not
 * evidence that on this phone, in this version, in Arabic, there is a control with that name. So the template is
 * a proposal until a screen the phone actually read confirms each step, and {@link Template#plan()} returns null
 * until then. That is why this class cannot claim the walk works before somebody walks it.
 */
public final class PostWalk {

    /** The app the post goes in. Facebook's own package, not a name guessed from a list. */
    public static final String FACEBOOK = "com.facebook.katana";

    /** What he hears when the walk is offered, before it has been walked on his phone. */
    public static final String NOT_WALKED =
            "هفتح فيسبوك وأحط كلامك في الخانة — والبوست نفسه بضغطتك انت";

    /** What he hears once the walk has been seen on his phone. */
    public static final String WALKED =
            "فتحت الخانة وحطيت كلامك — دوس انت نشر";

    private PostWalk() { }

    /**
     * The walk as Facebook's help page describes it: the box that starts a post, and the place the words go.
     * Two steps, and no publish: that one is his.
     */
    public static Template facebook() {
        return Template.documented(
                "مركز مساعدة فيسبوك — كتابة بوست",
                Template.HELP_CENTER,
                FACEBOOK,
                "نشر بوست على فيسبوك",
                new String[]{"في بالك حاجة؟", "اكتب النص"},
                new String[]{"الزرار اللي بيفتح كتابة البوست", "المكان اللي الكلام بيتكتب فيه"});
    }

    /**
     * The words that go in the box, unchanged. Empty when he named no words: a post with nothing in it is not a
     * post, and filling an empty box would be the app writing on his behalf.
     */
    public static String words(String said) {
        if (said == null) return "";
        String s = said.trim();
        // «انشر بوست ع الفيسبوك <الكلام>» — everything after the app name is his words
        int at = s.indexOf("فيسبوك");
        if (at < 0) at = s.indexOf("تويتر");
        if (at < 0) return "";
        String rest = s.substring(at + 6).trim();
        return rest;
    }
}
