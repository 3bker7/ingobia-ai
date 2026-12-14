import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * The two rules that have to hold before the gesture permission comes back.
 *
 * <p>docs/SECURITY-AUDIT.md names four steps before {@code canPerformGestures} returns, and the first two are about
 * trusting the caller: {@code Live.read} used to label a tree with the package the caller expected instead of the one
 * on screen, and {@code Live.tap} dispatched a gesture at raw coordinates with no check at all. This test pins both
 * from the source, because a gesture that lands in the wrong app cannot be tested by calling it.
 */
public final class LiveGateTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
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

    static String body(String src, String decl) {
        int i = src.indexOf(decl);
        if (i < 0) return "";
        int j = i + decl.length();
        int depth = 1;
        while (j < src.length() && depth > 0) {
            char c = src.charAt(j);
            if (c == '{') depth++;
            else if (c == '}') depth--;
            j++;
        }
        return src.substring(i, j);
    }

    public static void main(String[] a) {
        String live = read("src/ai/ingobia/voice/Live.java");
        ok("Live is readable", live.length() > 0);

        String readBody = body(live, "public static Screen read(");
        ok("the read does not take its package from the caller",
                readBody.indexOf("String pkg = expectedPkg") < 0);
        ok("it reads the package in front", readBody.indexOf("foreground(") >= 0);
        ok("and a different app in front is a refused read", readBody.indexOf("return null") >= 0);

        String tapBody = body(live, "public static void tap(");
        ok("a tap names the app it expects", tapBody.indexOf("String expectedPkg") >= 0);
        ok("and the app in front is checked before anything is dispatched",
                tapBody.indexOf("foreground(") >= 0 && tapBody.indexOf("Touch.REFUSED") >= 0);
        ok("the check comes before the gesture is built",
                tapBody.indexOf("foreground(") < tapBody.indexOf("GestureDescription"));

        // the point tap is behind the same approval the node tap passes, in the same method, after the gate
        String service = read("src/ai/ingobia/voice/WhatsAppStatusService.java");
        int gate = service.indexOf("RouteTap.decide(expectedPkg, fg");
        int point = service.indexOf("tapPoint(expectedPkg");
        ok("the service decides through RouteTap", gate > 0);
        ok("and the point tap comes after that decision, not instead of it", point > gate);
        ok("the point tap is waited for and silence is a failure",
                service.indexOf("latch.await(Live.GESTURE_TIMEOUT_MS") > 0
                        && service.indexOf("result[0] == Touch.RAN") > 0);

        String listening = read("src/ai/ingobia/voice/ListeningService.java");
        ok("the real caller passes the front package it saw", listening.indexOf("Live.read(svc,") >= 0);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
