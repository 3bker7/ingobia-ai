import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Shot;

/**
 * «خد لقطة شاشة» (owner's fifth list, 19 December): the words reach the taking, and the three answers are all said out
 * loud - taken, this Android cannot, or the access permission is not on. The taking itself is a device test.
 */
public final class ShotTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        ok("«خد لقطة شاشة» asks for the screen", CommandParser.parse("خد لقطة شاشة").type == Command.SHOT);
        ok("«اعمل سكرين شوت» too", CommandParser.parse("اعمل سكرين شوت").type == Command.SHOT);
        ok("«صور الشاشة» too", CommandParser.parse("صور الشاشة").type == Command.SHOT);
        ok("«خد صورة» is not the screen", CommandParser.parse("خد صورة").type != Command.SHOT);
        ok("«افتح الصور» is not the screen", CommandParser.parse("افتح الصور").type != Command.SHOT);
        ok("«الشاشة دي مش شغالة» is not a shot", !Shot.asks("الشاشة دي مش شغالة"));
        // every answer is a sentence he can hear, never silence
        ok("taking is said", Shot.TAKING.length() > 0);
        ok("done is said", Shot.DONE.length() > 0);
        ok("an old Android is told why", Shot.OLD.length() > 0);
        ok("a missing permission is told why", Shot.NO_ACCESS.length() > 0);
        System.out.println("ShotTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
