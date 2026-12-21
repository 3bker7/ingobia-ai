import ai.ingobia.voice.Addressed;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.SendGate;
import ai.ingobia.voice.Volume;

/**
 * A note has nobody's name on it.
 *
 * <p>Measured 21 December on 816 Egyptian commands written by somebody other than the generator (Kandil7/
 * egyptian-voice-commands, MIT): 35 rows were read as the wrong action, and 32 of them were one shape - a write verb
 * with a person in the sentence. «اكتب لبابا على واتساب» and «اكتب لسارة انى هروح السوق» were written down as notes,
 * «سجل صوت لبابا» was a note too, and «سجل صوت لبابا على واتساب» turned the volume down because the preposition «على»
 * read as the state word «عالي». The generated corpus never showed any of it: it writes «اكتب ملاحظة …» with no
 * recipient, so the note verb alone was enough there.
 *
 * <p>Every check below is a row from that set, and the ones that must NOT change are the corpus' own note rows.
 */
public final class AddressedTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // a write verb with a person and something to pass on is a message to that person
        ok("بابا".equals(Addressed.messageTo("اكتب لبابا على واتساب")), "«اكتب لبابا على واتساب» is addressed to بابا");
        ok("ساره".equals(Addressed.messageTo("اكتب لسارة انى هروح السوق")), "and «اكتب لسارة انى هروح السوق» to سارة");
        ok("بنتي".equals(Addressed.messageTo("سجل لبنتي مريم")), "and «سجل لبنتي مريم» to the person he named, «بنتي»");
        ok("".equals(Addressed.messageTo("اكتب ملاحظة اشتري فاكهة")), "«اكتب ملاحظة اشتري فاكهة» is a note, nobody named");
        ok("".equals(Addressed.messageTo("سجل ملاحظة الاجتماع بكرة")), "and so is «سجل ملاحظة الاجتماع بكرة»");
        // «اشتري لبس» is buying clothes, not a message to «بس»: the corpus caught this rule on its own rows
        ok("".equals(Addressed.messageTo("أنا عايز تسجل اشتري لبس بكرة الصبح")), "«اشتري لبس» is not a person called بس");
        ok("".equals(Addressed.messageTo("عايز أسجل اشتري لبس")), "and neither is the short one");
        // the «ل» of the language is not an address
        ok("".equals(Addressed.messageTo("اكتب لي ملاحظة عن الكهربا")), "«اكتب لي ملاحظة» is a note for himself");
        ok("".equals(Addressed.messageTo("اكتب عندك ملاحظة")), "and «اكتب عندك ملاحظة» names nobody");

        // a voice message is not a note, and this app says so instead of writing one
        ok("بابا".equals(Addressed.voiceTo("سجل صوت لبابا")), "«سجل صوت لبابا» is a voice message to بابا");
        ok(!"".equals(Addressed.voiceTo("سجل رسالة صوتية لفاطمة")), "and so is «سجل رسالة صوتية لفاطمة»");

        // the route: the message it means, and no note written
        Command c = IntentRoute.from("NOTE", "اكتب لسارة انى هروح السوق");
        ok(c != null && c.type == Command.WA_MESSAGE, "the route turns it into a message, not a note");
        ok(c != null && "ساره".equals(c.target), "with سارة as the recipient");
        ok(c != null && SendGate.route(true, c.text) == SendGate.CONFIRM,
                "and the send gate shows the words before anything leaves the phone - a confirmation, not a send");
        Command v = IntentRoute.from("NOTE", "سجل صوت لبابا");
        ok(v != null && v.type == Command.SAY, "a voice message is refused out loud, not written down");
        ok(v != null && Addressed.CANNOT_VOICE.equals(v.text), "with the sentence that says the app cannot send one");
        // the intent can be the wrong one on its own: «صوت» in the sentence made it a volume change
        Command w = IntentRoute.from("VOLUME", "سجل صوت لبابا على واتساب");
        ok(w != null && w.type == Command.SAY, "and «سجل صوت … على واتساب» is not a volume change");
        ok("".equals(Volume.id("سجل صوت لبابا على واتساب")), "the volume itself refuses it too");
        // and the volume still works on its own words
        ok(!("".equals(Volume.id("علي الصوت"))), "«علي الصوت» still raises the volume");
        ok("".equals(Volume.id("الصوت واطي")), "and «الصوت واطي» is still a statement");

        // main's instruction, 21 December: the question is a confirmation in the words the app understood, not
        // «هتبعت إيه؟» - so the words come out of the sentence and travel with the message to the send gate
        ok("انى هروح السوق".equals(Addressed.body("اكتب لسارة انى هروح السوق")), "the words after «انى» are the message");
        ok("انى جاى".equals(Addressed.body("اكتب لعمي حسن انى جاى")), "and after a two-word recipient");
        ok("".equals(Addressed.body("سجل لبنتي مريم")), "«مريم» is the daughter, not the message");
        ok("".equals(Addressed.body("اكتب لبابا على واتساب")), "«على واتساب» is the channel, not the words");
        Command m = IntentRoute.from("NOTE", "اكتب لسارة انى هروح السوق");
        ok(m != null && "انى هروح السوق".equals(m.text), "and the route carries them to the send gate");

        // a preposition next to «صوت» is never a volume command: «على» read as «عالي» turned the phone's sound down
        String[] preps = {"سجل صوت لبابا على واتساب", "سجل صوت في البيت", "سجل صوت من الموبايل",
                "سجل صوت مع ماما", "سجل صوت للدكتور"};
        for (int i = 0; i < preps.length; i++) {
            ok("".equals(Volume.id(preps[i])), "no volume from a preposition: " + preps[i]);
        }

        System.out.println("AddressedTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
