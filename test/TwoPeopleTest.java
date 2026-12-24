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
        // 24 December: a pronoun or a joiner after «و» is not a second person. «كلم محمود وانا في الشغل» asked
        // «أكلم مين؟» with exactly one name in the sentence, and the phone never made the call.
        ok("«كلم محمود وانا في الشغل» is one person", !TwoPeople.asks("كلم محمود وانا في الشغل"));
        ok("«كلم محمود وانا مشغول» too", !TwoPeople.asks("كلم محمود وانا مشغول"));
        ok("«اتصل على محمود وانا في البيت» too", !TwoPeople.asks("اتصل على محمود وانا في البيت"));
        ok("«كلم محمود وبعدين نتكلم» too", !TwoPeople.asks("كلم محمود وبعدين نتكلم"));
        ok("«كلم محمود وانت جاي» too", !TwoPeople.asks("كلم محمود وانت جاي"));
        ok("«كلم ماما ومحمود» is still two people", TwoPeople.asks("كلم ماما ومحمود"));
        // 24 December: the shape of a word is not a person. With the book in hand, «كلم محمود وقالي» is one name, and
        // two real names in the phone stay a question.
        ai.ingobia.voice.TwoPeople.Book book = new ai.ingobia.voice.TwoPeople.Book() {
            public boolean person(String n) {
                return n.equals("محمود") || n.equals("طارق") || n.equals("ماما") || n.equals("نور");
            }
        };
        ok("with the book, «كلم محمود وقالي» is one name",
                "محمود".equals(ai.ingobia.voice.TwoPeople.singleName("كلم محمود وقالي", book)));
        ok("and «كلم ماما ومحمود» stays two people",
                ai.ingobia.voice.TwoPeople.singleName("كلم ماما ومحمود", book) == null);
        ok("and «كلم محمود وطارق» stays two people",
                ai.ingobia.voice.TwoPeople.singleName("كلم محمود وطارق", book) == null);
        ok("a word that is nobody is not a second name",
                "محمود".equals(ai.ingobia.voice.TwoPeople.singleName("كلم محمود وبعدين نتكلم", book)));
        ok("«اتصل على محمود وانا في البيت» is one name too",
                "محمود".equals(ai.ingobia.voice.TwoPeople.singleName("اتصل على محمود وانا في البيت", book)));
        ok("with no book the old answer stands",
                ai.ingobia.voice.TwoPeople.singleName("كلم محمود وقالي", null) == null);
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
