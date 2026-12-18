package ai.ingobia.voice;

/**
 * What is actually being sent.
 *
 * <p>Owner's blind set, 18 December: «ابعت صورة لمحمود» sent a message whose text was «صورة» - the app sent a word that
 * names a thing instead of the thing, to a real person. A message that leaves the phone cannot be taken back, so a body
 * that is only the name of something asks what to send.
 */
public final class Body {

    private Body() { }

    /** The words that name something without saying anything: a picture, a place, a file. */
    static final String[] THINGS = {"صورة", "صوره", "صور", "فوتو", "photo", "picture", "مكان", "لوكيشن", "location",
        "ملف", "فايل", "file", "فيديو", "فديو", "video", "لينك", "لينكك", "link", "ريكورد", "ريكوردينج", "سكرين",
        "سكرينشوت", "screenshot", "ستوري", "ستورى", "فويز", "فويس"};

    /** The question, in his words, when there is nothing to send but the name of a thing. */
    public static final String ASK = "أبعت إيه بالظبط؟";

    /** True when the body is only the name of a thing, and nothing else: «صورة»، «اللوكيشن»، «ملف». */
    public static boolean thingOnly(String body) {
        if (body == null) return false;
        String[] t = IngobiaModel.norm(body).split(" ");
        int words = 0;
        for (int i = 0; i < t.length; i++) {
            if (t[i].length() == 0) continue;
            words++;
            if (!isThing(t[i])) return false;
        }
        return words > 0;
    }

    static boolean isThing(String w) {
        String bare = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
        for (int i = 0; i < THINGS.length; i++) {
            if (bare.equals(THINGS[i]) || w.equals(THINGS[i])) return true;
        }
        return false;
    }
}
