import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.TwoPeople;

/**
 * Two names in one call (Muse's fifth set, S32, 19 December): «كلم ماما ومحمود» dialled one made-up name. A call goes to
 * one person, so two names is a question - and a message to two people is not this rule's business.
 */
public final class TwoPeopleTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        ok("«كلم ماما ومحمود» is two people", TwoPeople.asks("كلم ماما ومحمود"));
        ok("and the app asks one at a time", TwoPeople.ONE_AT_A_TIME.equals(CommandParser.parse("كلم ماما ومحمود").text));
        ok("«ارن على طارق ونور» too", TwoPeople.asks("ارن على طارق ونور"));
        // one name is one call
        ok("«كلم ماما» is one person", !TwoPeople.asks("كلم ماما"));
        ok("«كلم وليد» is one person", !TwoPeople.asks("كلم وليد"));
        ok("and it is still a call", CommandParser.parse("كلم ماما").type == Command.CALL
                && CommandParser.parse("كلم ماما").text.length() == 0);
        // a message to two people is a real thing he may mean, and it is not this rule
        ok("«ابعت لماما ومحمود» is not a call question", !TwoPeople.asks("ابعت لماما ومحمود"));
        ok("and it is still a send", CommandParser.parse("ابعت لماما ومحمود").type == Command.WA_MESSAGE);
        System.out.println("TwoPeopleTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
