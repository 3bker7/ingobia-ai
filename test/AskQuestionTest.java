import ai.ingobia.voice.ShippedPath;

/**
 * When the app asks, the question names what is actually missing.
 *
 * <p>Owner's seventh set, row 3 (U23, U24, U32, 19 December): «كلم ماما وقولها إني جاي بكرة» asked «أكلم مين؟» though «ماما» is
 * right there; «ابعت لمحمود» asked who to send to when the name is in the sentence; and «دور على وصفة كيك» would search for the
 * whole sentence, verb included. The question is only useful if it names the missing part.
 */
public final class AskQuestionTest {

    static int pass = 0, fail = 0;

    static void asks(String said, String want) {
        String got = ShippedPath.detail(said);
        if (got.indexOf(want) >= 0) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» should ask with " + want + ", was «" + got + "»");
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(1797685200000L);
        asks("كلم ماما وقولها إني جاي بكرة", "واحدة واحدة");
        asks("ابعت لمحمود", "أبعت إيه");
        asks("نبهني ٥ ونص", "ونص");            // the question carries back what he said, half included (U04)
        asks("دور على وصفة كيك", "query=وصفة كيك");
        asks("ابحثلي في يوتيوب عن جيم قريب", "query=جيم قريب");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
