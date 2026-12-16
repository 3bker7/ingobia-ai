import java.io.File;

/**
 * After a command that had to open another app, Ingobia comes back in front of it.
 *
 * <p>Ahmed, 16 December: he published a WhatsApp status, the app opened WhatsApp, and afterwards Ingobia was
 * nowhere - the result was spoken behind him. These checks hold the way back in place.
 */
public final class BackToAppTest {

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

    static String read(String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(root(), path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return "";
        }
    }

    public static void main(String[] a) {
        String status = read("src/ai/ingobia/voice/ConfirmStatus.java");
        ok("the status screen brings the app back", status.indexOf("comeBack()") >= 0);
        ok("and the way back is a real activity start", status.indexOf("startActivity(i)") >= 0);
        ok("it targets the first screen, not a blank task", status.indexOf("new Intent(this, Home.class)") >= 0);
        ok("it reorders instead of opening a second copy",
                status.indexOf("FLAG_ACTIVITY_REORDER_TO_FRONT") >= 0);
        ok("and it happens before the screen closes",
                status.indexOf("comeBack();") > 0 && status.indexOf("comeBack();") < status.lastIndexOf("finish();"));
        ok("the come-back can never throw the result away", status.indexOf("catch (Throwable ignored) { }") >= 0);

        // --- and the download button is where he can see it, not buried
        String enter = read("src/ai/ingobia/voice/EnterScreen.java");
        ok("the ear card carries the download", enter.indexOf("packBlock()") >= 0);
        ok("and it downloads for real", enter.indexOf("Pack.download(") >= 0);
        String plan = read("src/ai/ingobia/voice/EnterPlan.java");
        ok("the button only exists while the voice is missing", plan.indexOf("return packReady ? \"\" : PACK_BUTTON;") >= 0);

        System.out.println("BackToAppTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
