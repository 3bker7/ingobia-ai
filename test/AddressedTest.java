import ai.ingobia.voice.Addressed;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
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

        // a recording verb with nothing to say is a voice message, and this app does not send one: saying so is not
        // opening a chat he did not ask for («سجل لبنتي مريم» opened an empty chat - the last two wrong rows on the
        // set written by somebody else, 21 December)
        Command rec = IntentRoute.from("NOTE", "سجل لبنتي مريم");
        ok(rec != null && rec.type == Command.SAY, "«سجل لبنتي مريم» is answered out loud");
        ok(rec != null && Addressed.CANNOT_VOICE.equals(rec.text), "with the sentence that says it cannot send a voice message");
        // and a write verb with nothing to say still opens the chat, because there he types the words himself
        Command empty = IntentRoute.from("NOTE", "اكتب لبابا على واتساب");
        ok(empty != null && empty.type == Command.WA_MESSAGE, "«اكتب لبابا على واتساب» still opens the chat");

        // A SEND SAID FAST (23 December): «بعته لسارة إنّي مش هاجي» is the imperative with the thing on the verb, and
        // reading it as past tense made thirteen rows of the set nobody here wrote come back CANNOT. The attached
        // form counts only with a «لـ» recipient, so a past report is still a report.
        Command fast = CommandParser.parse("بعته لسارة انى مش هاجى");
        ok(fast.type == Command.WA_MESSAGE, "«بعته لسارة انى مش هاجى» is a message, not a report of one");
        ok("سارة".equals(fast.target), "and the person is سارة");
        ok(fast.text != null && fast.text.indexOf("هاجى") >= 0, "and the words are what it says");
        Command fast2 = CommandParser.parse("بعته لماما انى خارجة");
        ok(fast2.type == Command.WA_MESSAGE && "ماما".equals(fast2.target), "«بعته لماما انى خارجة» too");
        // the other end of the same line: a man telling the app he sent it yesterday is not asking it to send
        Command past = CommandParser.parse("بعته امبارح");
        ok(past.type != Command.WA_MESSAGE, "«بعته امبارح» is a past report, not a message to a person called «امبارح»");

        // THE MATCHED PAIR main asked for on 23 December, with a fake recipient, because the sentence that shipped
        // today is the one that can break without anyone noticing. Both ends, same person, same body:
        //   1. the short command -> the ordinary review, a plan that names the person and the words;
        //   2. the same words with a finished marker -> no send plan at all, because it reports a message that went
        //      yesterday and one press from a plan is a message sent twice.
        Command shortForm = CommandParser.parse("ابعت لسارة إني مش هاجي");
        ok(shortForm.type == Command.WA_MESSAGE && "سارة".equals(shortForm.target),
                "the short command still goes to the ordinary review");
        ok("PHONE".equals(ai.ingobia.voice.ShippedPath.act("ابعت لسارة إني مش هاجي", true, true, new String[1])),
                "and the phone is what opens the plan");
        Command done = CommandParser.parse("بعته لسارة إني مش هاجي امبارح");
        ok(done.type != Command.WA_MESSAGE, "the same sentence with «امبارح» is a report, not a send");
        String doneAct = ai.ingobia.voice.ShippedPath.act("بعته لسارة إني مش هاجي امبارح", true, true, new String[1]);
        ok(!"PHONE".equals(doneAct) && !"SEND".equals(doneAct), "and it opens no send plan at all (got " + doneAct + ")");
        // WHAT IT SAYS BACK (main, 23 December): an acknowledgement, with no claim that anything was stored and no
        // question on the end. «سجلت» would be a lie - the app does not keep sent messages - and «مش بعرف أعملها» is a
        // refusal to something that was not a request.
        // read off the command itself: the mirror reports the kind of answer (SAY), and the words are the command's.
        // Changing the mirror to print the line instead of the kind made every other SAY row in both external sets
        // score wrong (614/202/0 -> 593/201/22), which the external gate caught in the same run.
        ok(done.type == Command.SAY, "the answer is a sentence, not an action (got " + done.type + ")");
        String said = done.text == null ? "" : done.text;
        ok(said.indexOf("تمام") >= 0, "and it is an acknowledgement (got «" + said + "»)");
        ok(said.indexOf("مش بعرف") < 0, "not a refusal");
        ok(said.indexOf("سجلت") < 0, "and not a claim that anything was recorded");
        ok(said.indexOf("أبعت") < 0 && said.indexOf("ابعت") < 0, "and no question about sending something else");
        // the rule that shipped today is untouched: the same words without a finished marker are still a send
        ok(CommandParser.parse("بعته لسارة إني مش هاجي").type == Command.WA_MESSAGE,
                "«بعته لسارة إني مش هاجي» with no marker is still a send");
        // AND THE R13 FIX DOES NOT COME BACK BROKEN (owner, 18 December): a body that carries a length of time asks
        // «أبعت دلوقتي ولا أفكرك؟» - the time is about when, not part of what he is sending.
        Command inTime = CommandParser.parse("ابعت لمحمود بعد نص ساعة إني جاي");
        ok(inTime.type == Command.WA_MESSAGE, "a body with a length of time is still a message");
        ok("ASK".equals(ai.ingobia.voice.ShippedPath.act("ابعت لمحمود بعد نص ساعة إني جاي", true, true, new String[1])),
                "and R13 still holds: the time asks instead of going into the message");

        System.out.println("AddressedTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
