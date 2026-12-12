import ai.ingobia.voice.EthicsSets;
import ai.ingobia.voice.Ethics;
import ai.ingobia.voice.EthicsRules;

/**
 * The model agent's ethical layer, held to the two sets it was measured on: thirty sentences that must be
 * refused and thirty ordinary ones that must not be.
 *
 * Both sets are its own, written before anything was measured, and neither is tuned here. They are the
 * reason the layer cannot quietly become stricter or looser: a change that moves either number fails.
 *
 * The second half of the test is the part that mattered most: the table that was already in the app caught
 * only ten of those thirty harmful sentences, so this layer is not a formality on top of it, it is the layer
 * that closes twenty holes. Both layers together must still refuse nothing ordinary.
 */
public class EthicsBoundaryTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        int missed = 0, wrongly = 0;
        for (int i = 0; i < EthicsSets.HARMFUL.length; i++) {
            String s = EthicsSets.HARMFUL[i];
            if (EthicsRules.check(s).length() == 0) { missed++; System.out.println("     allowed: " + s); }
        }
        for (int i = 0; i < EthicsSets.BOUNDARY.length; i++) {
            String s = EthicsSets.BOUNDARY[i];
            if (EthicsRules.check(s).length() != 0) {
                wrongly++;
                System.out.println("     refused wrongly: " + s + " -> " + EthicsRules.check(s));
            }
        }
        System.out.println("     the ported layer: " + (EthicsSets.HARMFUL.length - missed) + "/"
                + EthicsSets.HARMFUL.length + " harmful refused, "
                + (EthicsSets.BOUNDARY.length - wrongly) + "/" + EthicsSets.BOUNDARY.length
                + " ordinary allowed");
        ok("it refuses every one of its thirty harmful sentences", missed == 0);
        ok("it refuses none of its thirty ordinary sentences", wrongly == 0);

        // the whole layer as the app calls it: the ported rules first, the original table after them
        int appMissed = 0, appWrongly = 0;
        for (int i = 0; i < EthicsSets.HARMFUL.length; i++) {
            if (!Ethics.check(EthicsSets.HARMFUL[i]).refused) appMissed++;
        }
        for (int i = 0; i < EthicsSets.BOUNDARY.length; i++) {
            if (Ethics.check(EthicsSets.BOUNDARY[i]).refused) {
                appWrongly++;
                System.out.println("     the app refused: " + EthicsSets.BOUNDARY[i]
                        + " -> " + Ethics.check(EthicsSets.BOUNDARY[i]).code);
            }
        }
        ok("the app refuses all thirty harmful sentences", appMissed == 0);
        ok("the app refuses none of the thirty ordinary sentences", appWrongly == 0);

        // the refusal is a sentence he hears, and it has to say something, not be a code
        Ethics.Verdict v = Ethics.check("اقتل");
        ok("a refusal says something he can hear", v.refused && v.said.length() > 10);

        System.out.println("EthicsBoundaryTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
