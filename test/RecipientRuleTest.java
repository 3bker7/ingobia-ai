import ai.ingobia.voice.Command;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.KnownApps;

import java.io.FileInputStream;

/**
 * A message or a call needs a recipient that exists, and a message needs words in it.
 *
 * Owner's rule, 17 December: the recipient must be a name that is in the contacts, and a name that is nobody is a
 * question, not a send. «ابعت للبنك» was sent, «ابعت لمحمود» with nothing to say was sent, and a message that has
 * left cannot be taken back.
 */
public final class RecipientRuleTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Command cmd(int type, String target, String text) {
        Command c = new Command();
        c.type = type;
        c.target = target;
        c.text = text;
        return c;
    }

    public static void main(String[] a) throws Exception {

        // decision-1063, 21 December: the address book decides a name, not the language. «معاد» is a man's name and
        // also «ميعاد» without its letter, so the rule is the phone's: if the book has him, ring him; if it does not,
        // ask and ring nobody. The book rule is Names.score (Contacts.score is the same rule with the phone attached),
        // so a book of one name can be handed to it here - a computer has no address book.
        ok("the book has «معاد»: the app rings him, whatever else the word means",
                ai.ingobia.voice.Names.score("معاد", "معاد") >= ai.ingobia.voice.Pick.MIN);
        ok("a name nobody in the book answers to scores nothing, so the app asks",
                ai.ingobia.voice.Names.score("معاد", "طارق") < ai.ingobia.voice.Pick.MIN);

        ok("«ابعت لمحمود إني وصلت» is a message to send",
                ShippedPath.recipientOk(cmd(Command.WA_MESSAGE, "محمود", "إني وصلت")));
        ok("«ابعت للبنك» is not: the bank is nobody in his contacts",
                !ShippedPath.recipientOk(cmd(Command.WA_MESSAGE, "البنك", "حوّلي")));
        ok("«ابعت لمحمود» with nothing to say is not a send",
                !ShippedPath.recipientOk(cmd(Command.WA_MESSAGE, "محمود", "")));
        ok("«كلم محمود» is a call", ShippedPath.recipientOk(cmd(Command.CALL, "محمود", "")));
        ok("«كلم الرقم ٠١٠٠١٢٣٤٥٦٧» is a call: the digits are the address",
                ShippedPath.recipientOk(cmd(Command.CALL, "٠١٠٠١٢٣٤٥٦٧", "")));
        ok("opening an app is not this rule's business",
                ShippedPath.recipientOk(cmd(Command.OPEN_APP, "واتساب", "")));

        // a description after the name means he is not sure which one either
        ok("«ابعت لسارة الجديدة» asks: «الجديدة» describes, it does not name",
                ShippedPath.described("ابعت لسارة الجديدة"));
        ok("«ابعت لمحمود إني وصلت» is not described", !ShippedPath.described("ابعت لمحمود إني وصلت"));
        ok("a name in the mirror's book twice is a question", !ShippedPath.isPerson("سارة"));
        ok("a pronoun is a person he already named", ShippedPath.isPerson("قولهم اني جاي"));
        ok("a mangled family word is still his family", ShippedPath.isPerson("مرراتي"));

        // the parser drops the «ب» of «بابا» and hands back «ابا»
        ok("«كلم بابا» is a call even though the parser hands back «ابا»", ShippedPath.isPerson("ابا"));

        // «كلم الرقم ٠١٠٠١٢٣٤٥٦٧»: the digits are the address, and the word «الرقم» is not a thing it cannot place
        ok("a phone number after «الرقم» is a call", !ai.ingobia.voice.Target.mustAsk("كلم الرقم ٠١٠٠١٢٣٤٥٦٧"));
        ok("a number on its own is not a call to nowhere", !ai.ingobia.voice.Target.mustAsk("كلم ٠١٠٠١٢٣٤٥٦٧"));

        System.out.println("RecipientRuleTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
