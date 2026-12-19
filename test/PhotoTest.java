import ai.ingobia.voice.Photo;
import ai.ingobia.voice.ShippedPath;

/**
 * «خد صورة» is the camera, opened in his hand.
 *
 * <p>Owner's seventh set, U35 (19 December): the app asked a question. The shutter stays his - the app does not take pictures
 * behind his back - but the request is carried out by putting the camera in front of him.
 */
public final class PhotoTest {

    static int pass = 0, fail = 0;

    static void ok(boolean c, String what) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ok(Photo.rewrite("خد صورة").length() > 0, "«خد صورة» is a photo request");
        ok(Photo.rewrite("صورلي صورة").length() > 0, "«صورلي صورة» is too");
        ok(Photo.rewrite("خد لقطة شاشة").length() == 0, "a screenshot is not a photo");

        String[] out = new String[1];
        ok("OPEN".equals(ShippedPath.act("خد صورة", true, true, out)), "«خد صورة» opens the camera");
        ok(ShippedPath.detail("خد صورة").indexOf("CAMERA") >= 0, "and the detail names the camera");
        ok("SHOT".equals(ShippedPath.act("خد لقطة شاشة", true, true, out)), "«خد لقطة شاشة» is still the screenshot");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
