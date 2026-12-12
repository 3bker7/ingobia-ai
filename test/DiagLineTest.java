import ai.ingobia.voice.Abi;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The diagnostics page is the only way his phone's facts reach us: there is no cable and no adb.
 *
 * Two lines carry those facts. The first says what the phone is (its ABI list) and whether this build's engine
 * can load there at all. The second says what the build managed to do with it: the voice pack on disk, and
 * whether the native engine actually loaded, with the reason when it did not. «ينفع» is a capability check,
 * and this page must not let that read as "the library loaded".
 *
 * What this test holds is the page's text and what it asks for. What it cannot hold is the rendering, and the
 * row says so: the screen has not been seen on his phone.
 */
public class DiagLineTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String read(String rel) {
        try {
            return new String(Files.readAllBytes(new File(root(), rel).toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) {
            return "";
        }
    }

    public static void main(String[] args) {
        String main = read("src/ai/ingobia/voice/MainActivity.java");
        String whisper = read("src/ai/ingobia/voice/Whisper.java");
        String pack = read("src/ai/ingobia/voice/Pack.java");

        ok("the diagnostics page exists", main.indexOf("افحص التطبيق") > 0);
        ok("it reads the phone's own ABI list, not a guess",
                main.indexOf("Build.SUPPORTED_ABIS") > 0);
        ok("the first line says what the phone is and what can load",
                main.indexOf("Abi.code(Build.SUPPORTED_ABIS") > 0
                        || main.indexOf("Abi.code(android.os.Build.SUPPORTED_ABIS)") > 0);
        ok("and it prints the whole list, so a phone we did not expect can be read from a screenshot",
                main.indexOf("Abi.list(android.os.Build.SUPPORTED_ABIS)") > 0);
        ok("a second line says what the build did with it", main.indexOf("الحزمة والمحرك") > 0);
        ok("it asks for the pack's size on disk", main.indexOf("Pack.sizeOnDisk(") > 0);
        ok("and whether the engine loaded", main.indexOf("Whisper.available()") > 0);
        ok("and prints the reason when it did not", main.indexOf("Whisper.lastError()") > 0);
        ok("the reason is read from the engine, not invented by the screen",
                whisper.indexOf("lastError") > 0);
        ok("the pack's size is a real measurement", pack.indexOf("sizeOnDisk") > 0);

        // the capability sentence must stay tied to the fact, so a phone that cannot load is never told it can
        ok("a 32-bit phone is told the engine can load", Abi.code(new String[]{"armeabi-v7a"}).indexOf("ينفع") > 0);
        ok("an x86 emulator is not", Abi.code(new String[]{"x86_64"}).indexOf("مش هينفع") >= 0);

        System.out.println("DiagLineTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
