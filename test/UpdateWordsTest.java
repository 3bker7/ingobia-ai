import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

/** «حدّث نفسك» is a request to update the app, and «حدّثني عن البرنامج» is not. */
public final class UpdateWordsTest {

    static int pass = 0, fail = 0;

    static void type(String said, int want) {
        Command c = CommandParser.parse(said);
        int got = c == null ? Command.UNKNOWN : c.type;
        if (got == want) { pass++; return; }
        fail++;
        System.out.println("FAIL «" + said + "» -> " + got + ", wanted " + want);
    }

    public static void main(String[] a) {
        type("حدث نفسك", Command.UPDATE);
        type("حدّث نفسك", Command.UPDATE);
        type("حدث البرنامج", Command.UPDATE);
        type("فيه تحديث", Command.UPDATE);
        type("نزل التحديث", Command.UPDATE);
        type("اعمل تحديث", Command.UPDATE);
        type("حدث انجوبيا", Command.UPDATE);
        type("update", Command.UPDATE);

        // not an update: being told about something, and the other commands that share the words
        type("حدثني عن البرنامج", Command.UNKNOWN);
        type("قولي عن التطبيق", Command.UNKNOWN);
        type("افتح يوتيوب", Command.OPEN_APP);
        type("اتصل على محمود", Command.CALL);

        System.out.println("UpdateWordsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
