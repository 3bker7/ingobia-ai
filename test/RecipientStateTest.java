import ai.ingobia.voice.CommandParser;

/**
 * A name the mirror cannot check is handed to the phone; a sentence with no recipient is still a question.
 *
 * <p>Blind set six, T32 (19 December): «ابعت واتس لسارة إني هتأخر» asked «أبعت إيه؟» because «سارة» is not in the mirror's
 * name pools. The owner's rule through Muse: a message does not need the name to be in the contacts - the phone is what
 * searches for it - so the row is handed to the phone in its own column, the same way an app name it has never heard of
 * is. The mirror's question stays for a sentence that leaves something out.
 */
public final class RecipientStateTest {

    static int pass = 0, fail = 0;

    static void is(String said, String want) {
        String got = ai.ingobia.voice.ShippedPath.recipientState(CommandParser.parse(said));
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» should be " + want + ", was " + got);
    }

    public static void main(String[] a) {
        is("ابعت واتس لسارة إني هتأخر", "PHONE");   // T32: the phone knows whether سارة is a contact
        is("كلم سارة", "PHONE");
        is("ابعت لماما إني جاي", "OK");             // a name the mirror's own pools hold
        is("كلم محمود", "OK");
        is("ابعت للبنك إني جاي", "ASK");            // a thing, not a person
        is("ابعت لمحمود", "ASK");                  // nothing to say
        // a description is asked about by the path's own rule, not by this one: «ابعت لسارة الجديدة» asks
        if ("ASK".equals(ai.ingobia.voice.ShippedPath.act("ابعت لسارة الجديدة إني جاي", true, true, new String[1]))) pass++;
        else { fail++; System.out.println("FAIL «ابعت لسارة الجديدة إني جاي» should ask"); }
        if ("ASK".equals(ai.ingobia.voice.ShippedPath.act("ابعت لسارة نفس الرسالة اللي بعتها لمحمود", true, true, new String[1]))) pass++;
        else { fail++; System.out.println("FAIL a reference to an old message should ask"); }
        if ("PHONE".equals(ai.ingobia.voice.ShippedPath.act("ابعت واتس لسارة إني هتأخر", true, true, new String[1]))) pass++;
        else { fail++; System.out.println("FAIL T32 should be handed to the phone"); }

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
