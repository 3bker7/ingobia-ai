import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Negation;
import ai.ingobia.voice.ShippedPath;

/**
 * «مش» in front of an order is a refusal, and a refusal is not executed.
 *
 * <p>Found 24 December measuring the detail: «مش افتح الواتس» opened WhatsApp, «بلاش تفتح الواتس» opened it, and
 * «مش عايز تفتح الواتس» opened it. He said no and the app said yes.
 *
 * <p>main's rule: the negation counts at the front of the sentence or right before the order, never any «مش» anywhere -
 * «افتح واتساب مش التلجرام» is an order with a comparison in it - and a negation before a word about a state is not a
 * refusal: «مش لاقي واتساب» is him saying he could not find it. The three sentences that decide whether the rule is too
 * wide or too narrow are the first three below.
 */
public class NegationTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");

        // the three that decide the scope
        t(Negation.refuses("مش عايز أفتح الواتس"), "«مش عايز أفتح الواتس» is a refusal");
        t(!Negation.refuses("افتح واتساب مش التلجرام"), "«افتح واتساب مش التلجرام» is an order, not a refusal");
        t(!Negation.refuses("مش لاقي واتساب"), "«مش لاقي واتساب» is a statement about a state, not a refusal");

        // every shape of the refusal in his words
        String[] refusals = {"مش افتح الواتس", "بلاش تفتح الواتس", "أنا مش عايز أفتح الواتس", "لا تفتح الواتس",
                "كويس مش عايز أفتح الواتس", "ماتفتحش الواتس", "متفتحش الواتس", "ماتكلمش محمود", "متصلش بطارق",
                "ماتعملهاش", "مش عايز أدفع", "بلاش تكلم محمود"};
        for (int i = 0; i < refusals.length; i++) t(Negation.refuses(refusals[i]), "refusal: «" + refusals[i] + "»");

        // and everything that is not one
        String[] notRefusals = {"افتح الواتس", "كلم محمود", "اتصل على طارق", "ابعت واتس لطارق", "مش عارف افتح الواتس",
                "مالقيتش واتساب", "مش فاهم", "أنا عايز أفتح الواتس", "افتح التلجرام مش الواتس"};
        for (int i = 0; i < notRefusals.length; i++) t(!Negation.refuses(notRefusals[i]), "not a refusal: «" + notRefusals[i] + "»");

        // the shipped path: the refusal is heard out loud and nothing opens
        String d = ShippedPath.detail("مش افتح الواتس");
        t(("say=" + Negation.LINE).equals(d), "the app says it heard the refusal: " + d);
        t("app=الواتس".equals(ShippedPath.detail("افتح الواتس")), "the same order without the negation still opens: " + ShippedPath.detail("افتح الواتس"));
        t("app=الواتس".equals(ShippedPath.detail("أنا عايز أفتح الواتس")), "«أنا عايز أفتح الواتس» still opens: " + ShippedPath.detail("أنا عايز أفتح الواتس"));

        System.out.println(bad == 0 ? "NegationTest: PASS" : "NegationTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
