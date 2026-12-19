import ai.ingobia.voice.ReadOut;
import ai.ingobia.voice.ShippedPath;

/**
 * A request to read something back is not a note and not a message.
 *
 * <p>Owner's seventh set, U14 «اقرا الملاحظات» and U07 «اقرا آخر رسالة» (19 December): the first was written down as a note with
 * those words in it, and the second asked «أبعت لمين». Reading back is the one thing he asks for when he cannot see the screen.
 */
public final class ReadOutTest {

    static int pass = 0, fail = 0;

    static void is(String said, String want) {
        String got = ReadOut.what(said);
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» should be " + want + ", was " + got);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        is("اقرا الملاحظات", ReadOut.NOTES);
        is("اقرالي ملاحظاتي", ReadOut.NOTES);
        is("اقرا آخر رسالة", ReadOut.MESSAGE);
        is("قوللي الرسالة الاخيرة", ReadOut.MESSAGE);
        is("اكتب ملاحظة الحليب خلص", "");      // writing a note stays writing a note
        is("ابعت لمحمود إني جاي", "");          // sending stays sending
        is("الرسايل كتير", "");                 // a remark is not a request

        String[] out = new String[1];
        if ("SAY".equals(ShippedPath.act("اقرا الملاحظات", true, true, out))) pass++;
        else { fail++; System.out.println("FAIL «اقرا الملاحظات» should be answered, was " + ShippedPath.act("اقرا الملاحظات", true, true, out)); }
        if ("SAY".equals(ShippedPath.act("اقرا آخر رسالة", true, true, out)) && out[0].indexOf("مش بقدر") >= 0) pass++;
        else { fail++; System.out.println("FAIL «اقرا آخر رسالة» should say it cannot read messages, was " + out[0]); }

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
