import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The phone's recogniser is wired where the pack is missing, and the sentence about it comes from Ear.
 *
 * <p>The Android half cannot run off a phone, so what is checked here is the shape of the wiring in the shipped
 * service: the fallback exists, it is only taken when the pack is not usable, and what he is told is built from
 * the one place that decides it rather than typed at the call site.
 */
public class EarWireTest {
    static int pass = 0, fail = 0;
    static void ok(String what, boolean good) {
        if (good) pass++; else { fail++; System.out.println("FAIL " + what); }
    }
    static String read(String p) {
        try { return new String(Files.readAllBytes(new File(p).toPath()), StandardCharsets.UTF_8); }
        catch (Throwable t) { return ""; }
    }
    public static void main(String[] a) {
        String listen = read("src/ai/ingobia/voice/ListeningService.java");
        ok("the service has the phone's recogniser as a fallback", listen.indexOf("GoogleEar.available(this)") > 0);
        ok("and only when the pack cannot hear him",
                listen.indexOf("!VoiceEngine.whisperUsable(this) && GoogleEar.available(this)") > 0);
        ok("the fallback is a method of its own, not inline", listen.indexOf("private void listenWithPhone()") > 0);
        ok("what he is told before it hears him comes from Ear",
                listen.indexOf("Ear.said(Ear.PHONE") > 0);
        ok("the recogniser is released when the service stops", listen.indexOf("GoogleEar.stop(phoneEar)") > 0);
        ok("the notification names the ear instead of only saying the pack is missing",
                listen.indexOf("Ear.name(Ear.PHONE)") > 0);
        String ear = read("src/ai/ingobia/voice/GoogleEar.java");
        ok("the recogniser asks for the offline engine", ear.indexOf("EXTRA_PREFER_OFFLINE") > 0);
        ok("and never claims offline on its own word",
                ear.indexOf("isOnDeviceRecognitionAvailable") > 0);
        ok("a failure is said in words he can act on", ear.indexOf("static String why(int code)") > 0);
        System.out.println("EarWireTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
