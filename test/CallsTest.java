import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

/**
 * The call log is a feature the app already had and could not be reached: the phone answers «آخر واحد اتصل» and
 * «المكالمات اللي مردتش عليها», and the words he actually says for the same two questions were read as a search
 * inside an app or as two requests. This test holds the four sentences that have to arrive at the call log, and the
 * two that must not be taken by that rule (owner's fourth set, 18 December).
 */
public final class CallsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        ok("«شوف مين اتصل» asks the call log", CommandParser.parse("شوف مين اتصل").type == Command.LAST_CALL);
        ok("«مين كلمني» asks the call log", CommandParser.parse("مين كلمني").type == Command.LAST_CALL);
        ok("«آخر واحد اتصل» still asks the call log", CommandParser.parse("آخر واحد اتصل").type == Command.LAST_CALL);
        ok("«المكالمات اللي فاتت» asks the missed calls", CommandParser.parse("المكالمات اللي فاتت").type == Command.MISSED_CALLS);
        ok("«المكالمات اللي مردتش عليها» still asks the missed calls",
                CommandParser.parse("المكالمات اللي مردتش عليها").type == Command.MISSED_CALLS);
        // Muse's fifth set, S11 and S12 (19 December): the last call he made, and the calls from one person
        ok("«مين آخر حد كلمته» is the last call he made", CommandParser.parse("مين آخر حد كلمته").type == Command.LAST_OUT);
        ok("«فيه مكالمات من محمود» names the person", CommandParser.parse("فيه مكالمات من محمود").type == Command.CALLS_FROM
                && "محمود".equals(CommandParser.parse("فيه مكالمات من محمود").target));
        ok("and «فيه مكالمات من مين» is a question, not a name", CommandParser.parse("فيه مكالمات من مين").type != Command.CALLS_FROM);
        // the two that must not be taken by this rule: a call to a person, and a message
        ok("«كلم مها» is a call, not the log", CommandParser.parse("كلم مها").type == Command.CALL);
        ok("«ابعت واتساب» is not the log", CommandParser.parse("ابعت واتساب").type != Command.LAST_CALL
                && CommandParser.parse("ابعت واتساب").type != Command.MISSED_CALLS);
        // the narrow edge of the rule: «فاتت» is any hour he lost, so it counts only next to the word «مكالمات»
        ok("«فاتت عليا ساعة» is not a call-log question", CommandParser.parse("فاتت عليا ساعة").type != Command.MISSED_CALLS
                && CommandParser.parse("فاتت عليا ساعة").type != Command.LAST_CALL);
        ok("«المكالمات» on its own does not pick one of the two questions",
                CommandParser.parse("المكالمات").type != Command.MISSED_CALLS
                        && CommandParser.parse("المكالمات").type != Command.LAST_CALL);
        // «أكلم» is how he says «كلم»: «عايز أكلم طارق» was not parsed at all (measured 19 December)
        ai.ingobia.voice.Command ak = ai.ingobia.voice.CommandParser.parse("عايز أكلم طارق");
        ok("«عايز أكلم طارق» is a call to طارق: type " + ak.type + " target «" + ak.target + "»",
                ak.type == ai.ingobia.voice.Command.CALL && "طارق".equals(ak.target));
        // and a word for when is not part of the name
        ai.ingobia.voice.Command now = ai.ingobia.voice.CommandParser.parse("اكلم طارق حالا");
        ok("«اكلم طارق حالا» is a call to طارق: target «" + now.target + "»",
                now.type == ai.ingobia.voice.Command.CALL && "طارق".equals(now.target));
        // «أقول» is how he says «قول»: «عايز أقول لطارق اني جاي» was not parsed at all (measured 19 December)
        ai.ingobia.voice.Command say = ai.ingobia.voice.CommandParser.parse("عايز أقول لطارق اني جاي");
        ok("«عايز أقول لطارق اني جاي» is a message to طارق: target «" + say.target + "»",
                say.type == ai.ingobia.voice.Command.WA_MESSAGE && "طارق".equals(say.target));

        // A CALL WORD WITH NOBODY TO CALL IS THE CALL LOG (23 December, from the set nobody here wrote): seven rows
        // there asked «تكلم مين؟» because the only way into the call log was the word for a missed call.
        ok("«في رنات؟» asks the call log", CommandParser.parse("في رنات؟").type == Command.MISSED_CALLS);
        ok("«حد كلمني؟» too", CommandParser.parse("حد كلمني؟").type == Command.MISSED_CALLS);
        ok("«قولي المكالمات» too", CommandParser.parse("قولي المكالمات").type == Command.MISSED_CALLS);
        ok("«اعرفني الاتصالات» too", CommandParser.parse("اعرفني الاتصالات").type == Command.MISSED_CALLS);
        ok("«في اتصالات واردة؟» too", CommandParser.parse("في اتصالات واردة؟").type == Command.MISSED_CALLS);
        ok("«كلمني على ٠١٠١٢٣٤٥٦٧٨» is a call, not the log",
                CommandParser.parse("كلمني على ٠١٠١٢٣٤٥٦٧٨").type != Command.MISSED_CALLS);
        ok("«كلمته» is the last call he made", CommandParser.parse("مين آخر حد كلمته").type == Command.LAST_OUT);
        System.out.println("CallsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
