import ai.ingobia.voice.Abi;

/** The engine's native libraries are 64-bit only, and the app must know that before it offers 30.7 MB. */
public class AbiTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a 64-bit phone can run the engine", Abi.engineSupported(new String[]{"arm64-v8a"}));
        ok("a 64-bit phone that also lists 32-bit can run it",
                Abi.engineSupported(new String[]{"arm64-v8a", "armeabi-v7a", "armeabi"}));
        ok("a 32-bit phone can now", Abi.engineSupported(new String[]{"armeabi-v7a", "armeabi"}));
        ok("a 32-bit phone is told the engine works",
                Abi.code(new String[]{"armeabi-v7a", "armeabi"}).indexOf("ينفع") > 0);
        ok("and it is not told it cannot", Abi.code(new String[]{"armeabi-v7a"}).indexOf("مش هينفع") < 0);
        ok("an x86 emulator cannot, because no library is built for it",
                !Abi.engineSupported(new String[]{"x86_64"}));
        ok("an empty list is not a yes", !Abi.engineSupported(new String[0]));
        ok("a null list is not a yes", !Abi.engineSupported(null));

        ok("the report line names the ABI", Abi.code(new String[]{"armeabi-v7a"}).indexOf("armeabi-v7a") == 0);
        ok("an x86 phone is told the engine cannot load",
                Abi.code(new String[]{"x86_64"}).indexOf("مش هينفع") > 0);
        ok("and says it can where it can", Abi.code(new String[]{"arm64-v8a"}).indexOf("ينفع") > 0);
        ok("with nothing known it still answers", Abi.code(null).length() > 0);
        ok("the sentence for the phone it cannot work on is not empty", Abi.CANNOT.length() > 20);

        System.out.println("AbiTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
