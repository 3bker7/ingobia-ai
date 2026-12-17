import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.StateQ;

/**
 * The questions about the phone's own connections.
 *
 * <p>Muse's state table, 17 December: the wifi, the bluetooth, the data and the battery were in no family, so
 * «الواي فاي مش بيوصل» came back as «مش فاهم» and «البطارية بتخلص بسرعة» as a search. A description of a state is
 * a question, a question is answered from the phone, and a verb that asks for a change keeps the request a request.
 */
public class StateQTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    static void which(String said, String want) {
        String got = StateQ.which(said);
        t(want.equals(got), "«" + said + "» → " + (got.length() == 0 ? "not a state question" : got)
                + (want.equals(got) ? "" : " (wanted " + (want.length() == 0 ? "none" : want) + ")"));
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();

        which("الواي فاي مش بيوصل", StateQ.WIFI);
        which("الواي فاي بيقطع كل شوية", StateQ.WIFI);
        which("البلوتوث مش بيلاقي السماعة", StateQ.BT);
        which("النت واقع", StateQ.DATA);
        which("البطارية بتخلص بسرعة", StateQ.BATTERY);
        which("الشاحن مش بيشحن", StateQ.CHARGING);
        which("البطارية كام", StateQ.BATTERY);

        // a request to change something is a request, not a question
        which("شغل الواي فاي", "");
        which("اقفل البلوتوث", "");
        // and a sentence that is not about the phone at all is not one
        which("افتح الواتساب", "");
        which("ابعت رسالة لمحمود", "");

        // the answer says what the phone reports, and says it does not know when it cannot read it
        t(StateQ.line(StateQ.WIFI, true, false, false, 50, false).indexOf("شغال") >= 0, "a working wifi says so");
        t(StateQ.line(StateQ.WIFI, false, false, false, 50, false).indexOf("مقفول") >= 0, "a closed one says so");
        t(StateQ.line(StateQ.BATTERY, true, true, true, 42, false).indexOf("42") >= 0, "the battery says its number");
        t(StateQ.line(StateQ.BATTERY, true, true, true, -1, false).indexOf("مش عارف") >= 0, "and says so when it cannot read it");
        t(StateQ.line(StateQ.CHARGING, true, true, true, 20, false).indexOf("مش بيشحن") >= 0, "a phone that is not charging says so");

        System.out.println("StateQTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
