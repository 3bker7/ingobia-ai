import ai.ingobia.voice.Command;
import ai.ingobia.voice.IntentRoute;

/**
 * The frame decides: a reminder that mentions calling someone is a reminder.
 *
 * <p>Mo's cycle 07, 15 December: «فكرني لما أوصل الشغل أكلم المدير» became a call, because «أكلم» alone decided. When
 * a reminder or a note verb opens the sentence, the verb inside is what to remember, not an order to carry out now.
 * Measured at the model-and-route layer, before and after: 9 right / 9 wrong / 0 asked -> 18 / 0 / 0.
 */
public class FrameTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        String[] framed = {
                "فكرني لما أوصل الشغل أكلم المدير",
                "فكرني أكلم المدير بكرة",
                "افتكرني أكلم المدير بكرة",
                "فكرني إني أكلم المدير",
                "نبهني أكلم المدير الصبح",
                "دوّن عندي إني أكلم المدير بكرة",
                "اكتب عندك إني أكلم المدير",
                "فكرني أبعت للمدير الرسالة",
                "فكرني أرد على ماما",
                "سجل إني اتصلت بالمدير",
                "نبهني لما أرجع أكلم بابا",
        };
        for (int i = 0; i < framed.length; i++) {
            String s = framed[i];
            t(IntentRoute.from("CALL", s) == null, "not a call: «" + s + "»");
            t(IntentRoute.from("SEND", s) == null, "not a send: «" + s + "»");
        }

        String[] calls = {"كلم المدير", "اتصل بماما", "عايز أكلم ابني", "هاتلي محمود على التليفون",
                "كلم ماما بكرة الصبح"};
        for (int i = 0; i < calls.length; i++) {
            Command c = IntentRoute.from("CALL", calls[i]);
            t(c != null && c.type == Command.CALL, "still a call: «" + calls[i] + "»");
        }
        String[] sends = {"ابعت لماما إني جاي", "قول لماما إني جاي"};
        for (int i = 0; i < sends.length; i++) {
            Command c = IntentRoute.from("SEND", sends[i]);
            t(c != null && c.type == Command.WA_MESSAGE, "still a message: «" + sends[i] + "»");
        }

        // the same sentences through the corrector first, because that is the order the app runs: a rule that only
        // holds on the bare sentence is a fix that looks done and is not (Ahmed's rule, 15 December)
        ai.ingobia.voice.Corrector cor = ai.ingobia.voice.Corrector.load(
                "assets/lexicon-words.tsv", "assets/bigrams.tsv");
        for (int i = 0; i < framed.length; i++) {
            String heard = cor.correct(framed[i]);
            String h = heard == null ? framed[i] : heard;
            t(IntentRoute.from("CALL", h) == null && IntentRoute.from("SEND", h) == null,
                    "through the corrector too: «" + framed[i] + "» -> «" + h + "»");
        }

        System.out.println(bad == 0 ? "PASS FrameTest" : "FAIL FrameTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
