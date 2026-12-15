import ai.ingobia.voice.Command;
import ai.ingobia.voice.IntentRoute;

/**
 * A person-directed intent needs its own verb in the sentence.
 *
 * <p>Muse's rule, cycle 03, relayed 15 December: if the sentence has no send verb and no call verb, there is no route
 * and the app asks. Measured before the change: five plain statements («إني جاي»، «إني وصلت»، «أنا جاي»، «وصلت
 * البيت»، «جاي في الطريق») all became messages, and «قولي مصاريف النهاردة» became a message to a person.
 *
 * <p>Two sentences must survive the rule, and they are here because Muse named them: «عايز أكلم ابني» and «هاتلي
 * محمود على التليفون» are calls, not casualties.
 */
public class IntentVerbTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        String[] statements = {"إني جاي", "إني وصلت", "أنا جاي", "وصلت البيت", "جاي في الطريق"};
        for (int i = 0; i < statements.length; i++) {
            ok("«" + statements[i] + "» is not a message", IntentRoute.from("SEND", statements[i]) == null);
            ok("«" + statements[i] + "» is not a call", IntentRoute.from("CALL", statements[i]) == null);
        }

        ok("«قولي مصاريف النهاردة» is not a message to a person",
                IntentRoute.from("SEND", "قولي مصاريف النهاردة") == null);

        Command send = IntentRoute.from("SEND", "قول لمحمود إني جاي");
        ok("a real message still routes", send != null && send.type == Command.WA_MESSAGE);
        ok("and to the person named", send != null && "محمود".equals(send.target));

        Command call = IntentRoute.from("CALL", "عايز أكلم ابني");
        ok("«عايز أكلم ابني» is still a call", call != null && call.type == Command.CALL);
        ok("and the person is what comes after the verb", call != null && "ابني".equals(call.target));

        Command phone = IntentRoute.from("OPEN", "هاتلي محمود على التليفون");
        ok("«هاتلي محمود على التليفون» is a call, not an app", phone != null && phone.type == Command.CALL);
        ok("and the device is not part of the name", phone != null && "محمود".equals(phone.target));

        System.out.println("IntentVerbTest: " + pass + " passed, " + fail + " failed");
        if (fail != 0) System.exit(1);
    }
}
