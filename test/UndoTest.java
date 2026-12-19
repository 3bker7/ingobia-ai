import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Undo;

/**
 * «ارجع اللي عملته» (owner's fifth list, 19 December). Only what can honestly be taken back is kept: a reminder the app
 * set. A message that has left is not undoable, and the app says so instead of pretending.
 */
public final class UndoTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        // the words he uses
        ok("«ارجع اللي عملته» is an undo", CommandParser.parse("ارجع اللي عملته").type == Command.UNDO);
        ok("«رجّع اللي عملته» too", CommandParser.parse("رجّع اللي عملته").type == Command.UNDO);
        ok("«تراجع» on its own too", CommandParser.parse("تراجع").type == Command.UNDO);
        ok("«الغي آخر حاجة عملتها» too", CommandParser.parse("الغي آخر حاجة عملتها").type == Command.UNDO);
        // a blind set of thirty sentences for the five new features found these still asking (19 December)
        ok("«شيل آخر حاجة عملتها» too", CommandParser.parse("شيل آخر حاجة عملتها").type == Command.UNDO);
        ok("«امسح اللي عملته» too", CommandParser.parse("امسح اللي عملته").type == Command.UNDO);
        // and what is not an undo
        ok("«ارجع البيت» is not an undo", CommandParser.parse("ارجع البيت").type != Command.UNDO);
        ok("«رجّع المنبه» is not an undo", CommandParser.parse("رجّع المنبه").type != Command.UNDO);
        ok("«كلم مها» is not an undo", CommandParser.parse("كلم مها").type != Command.UNDO);
        // a bare «شيل» names nothing: it is not an undo, and «شيل التذكير» is the named cancel, not this
        ok("a bare «شيل» is not an undo", !Undo.asks("شيل"));
        ok("«شيل التذكير» is not an undo", !Undo.asks("شيل التذكير"));
        // a day that has passed is not the last thing (Muse's fifth set, S22, 19 December)
        ok("«ارجع اللي عملته امبارح» is not the last thing", Undo.pastDay("ارجع اللي عملته امبارح"));
        ok("«أمس» too", Undo.pastDay("ارجع اللي عملته أمس"));
        ok("and it is said out loud instead", CommandParser.parse("ارجع اللي عملته امبارح").text.equals(Undo.PAST));
        ok("«ارجع اللي عملته» is still the last thing", !Undo.pastDay("ارجع اللي عملته"));
        // the undo's own limits (Muse's fifth set, S20 and S23, 19 December): an alarm, a sent message, two things
        ok("«ارجع آخر منبه» is refused", Undo.ONLY_REMINDER.equals(CommandParser.parse("ارجع آخر منبه").text));
        ok("«ارجع آخر رسالة بعتها» too", Undo.ONLY_REMINDER.equals(CommandParser.parse("ارجع آخر رسالة بعتها").text));
        ok("«ارجع آخر حاجتين» is one thing only", Undo.ONE_ONLY.equals(CommandParser.parse("ارجع آخر حاجتين").text));
        ok("«ارجع التلاتة» too", Undo.ONE_ONLY.equals(CommandParser.parse("ارجع التلاتة").text));
        ok("and the plain undo carries no refusal", CommandParser.parse("ارجع اللي عملته").text.length() == 0);
        // the window: five minutes, and nothing to take back says so
        Undo.clear();
        ok("nothing remembered means nothing to take back", !Undo.has(1000L));
        ok("and the app says it out loud", Undo.NOTHING.length() > 0);
        Undo.remember(Undo.REMINDER, 5000L, "الدوا", 1000L);
        ok("a reminder just set can be taken back", Undo.has(1000L + 60000L));
        ok("with its moment and its words", Undo.at(2000L) == 5000L && "الدوا".equals(Undo.what(2000L)));
        ok("a day later it is not the last thing any more", !Undo.has(1000L + Undo.TTL_MS + 1));
        ok("the line names the moment", Undo.line(5000L, "الدوا").contains("شلت التذكير"));
        System.out.println("UndoTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
