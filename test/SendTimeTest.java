import ai.ingobia.voice.Body;

/**
 * A time at the front of a message is when to send it, not what to say.
 *
 * <p>Blind set six, T15 (19 December): «ابعت لماما بكرة إني جاي» was sent on the spot, so it arrived a day before he said
 * it would. «ابعت لماما إني جاي» (T14) has to stay a message with nothing to ask about.
 */
public final class SendTimeTest {

    static int pass = 0, fail = 0;

    static void asks(String body) {
        if (Body.asksInstead(body).length() > 0) { pass++; return; }
        fail++;
        System.out.println("FAIL should ask before sending: «" + body + "»");
    }

    static void sends(String body) {
        if (Body.asksInstead(body).length() == 0) { pass++; return; }
        fail++;
        System.out.println("FAIL should send as it is: «" + body + "» (" + Body.asksInstead(body) + ")");
    }

    public static void main(String[] a) {
        asks("بكرة إني جاي");
        asks("الصبح إني جاي");
        asks("٧ إني جاي");
        asks("بعد نص ساعة إني جاي");
        sends("إني جاي");
        sends("إني هتأخر");
        sends("قوله إننا جايين بكرة");
        sends("هوصل الساعة ٧");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
