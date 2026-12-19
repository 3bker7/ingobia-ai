import ai.ingobia.voice.ShippedPath;

/**
 * «انشر حالة» with nothing to post asks what to post.
 *
 * <p>Blind set six, T47 (19 December): the app went straight to posting with the words left out. The model's label for the
 * sentence is right - it is a status - and the sentence still does not say what to post, so the question comes first.
 */
public final class StatusAskTest {

    static int pass = 0, fail = 0;

    static void is(String said, String want) {
        String got = ShippedPath.act(said, true, true, new String[1]);
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» should be " + want + ", was " + got);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        is("انشر حالة", "ASK");
        is("انشر ستوري", "ASK");
        is("حط حالة", "ASK");
        is("انشر حالة اني تعبان", "STATUS");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
