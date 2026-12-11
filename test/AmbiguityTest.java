import ai.ingobia.voice.Ambiguity;
import ai.ingobia.voice.Command;

import java.util.ArrayList;
import java.util.List;

/** Two hearings that mean two different things: ask, never trust the top one. */
public class AmbiguityTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    static Command cmd(int type, String target) {
        Command c = new Command();
        c.type = type;
        c.target = target;
        return c;
    }

    public static void main(String[] a) {
        // ---- one hypothesis is not an ambiguity: today's path, unchanged ----
        List<Command> one = new ArrayList<Command>();
        one.add(cmd(Command.CALL, "محمود"));
        ok("one hearing is not a conflict", !Ambiguity.conflicts(one));
        ok("an empty list is not a conflict", !Ambiguity.conflicts(new ArrayList<Command>()));
        ok("null is not a conflict", !Ambiguity.conflicts(null));

        // ---- the same command heard twice is not a conflict either ----
        List<Command> same = new ArrayList<Command>();
        same.add(cmd(Command.CALL, "محمود"));
        same.add(cmd(Command.CALL, "محمود"));
        ok("the same command twice is not a conflict", !Ambiguity.conflicts(same));
        eq("and it is one shape", "" + Ambiguity.shapes(same).size(), "1");

        // ---- two different recipients is a conflict ----
        List<Command> people = new ArrayList<Command>();
        people.add(cmd(Command.CALL, "محمود"));
        people.add(cmd(Command.CALL, "محمد"));
        ok("two recipients is a conflict", Ambiguity.conflicts(people));
        ok("and the log says which two", Ambiguity.describe(people).contains("محمود"));

        // ---- two different verbs is a conflict ----
        List<Command> verbs = new ArrayList<Command>();
        verbs.add(cmd(Command.CALL, "محمود"));
        verbs.add(cmd(Command.WA_MESSAGE, "محمود"));
        ok("two verbs is a conflict", Ambiguity.conflicts(verbs));

        // ---- an unparsed alternative is not evidence of anything ----
        List<Command> unknown = new ArrayList<Command>();
        unknown.add(cmd(Command.CALL, "محمود"));
        unknown.add(cmd(Command.UNKNOWN, ""));
        ok("an unknown alternative is ignored", !Ambiguity.conflicts(unknown));

        ok("what he hears", Ambiguity.SAY.contains("قولها تاني"));

        System.out.println("AmbiguityTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
