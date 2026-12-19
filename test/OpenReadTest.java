import ai.ingobia.voice.ShippedPath;

/**
 * Three answers for an app name, not two (owner's order, 19 December, after Muse's S41): the mirror's table knows the
 * name, the name is a lookalike of one it knows, or the mirror has never heard of it and only the phone can say. Saying
 * OPEN for the third was the mirror claiming an open that the phone answers with «مش لاقي تطبيق بالاسم ده».
 */
public final class OpenReadTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String[] out = new String[1];
        ok("a name the table knows opens", "OPEN".equals(ShippedPath.act("افتح يوتيوب", true, true, out)));
        ok("a name nobody knows is handed to the phone",
                "PHONE".equals(ShippedPath.act("افتح برنامج مش متسطب", true, true, out)));
        // a name the phone itself refuses (a noun that is not an app) is not handed to it
        ok("«افتح التلاجة» is answered here, not handed to the phone",
                "CANNOT".equals(ShippedPath.act("افتح التلاجة", true, true, out)));
        System.out.println("OpenReadTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
