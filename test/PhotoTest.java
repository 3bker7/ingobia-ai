import ai.ingobia.voice.Photo;
import ai.ingobia.voice.ShippedPath;

/**
 * «خد صورة»: which picture.
 *
 * <p>Owner's seventh set, U35: first it asked a question and that was wrong (19 December), then it opened the camera and
 * that was wrong too (his second look, 20 December). The sentence names a picture and not which one, so the app asks:
 * «صورة بالكاميرا ولا لقطة شاشة؟». A sentence that says «بالكاميرا» opens the camera, and «لقطة شاشة» is Shot's.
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
        // «خد صورة» alone asks which picture (owner, 20 December): the camera in his hand or the screen he is looking at
        ok(Photo.asks("خد صورة"), "«خد صورة» alone asks which picture");
        ok(Photo.rewrite("خد صورة").length() == 0, "and it is not turned into the camera before he answers");
        ok(!Photo.asks("خد صورة بالكاميرا"), "«بالكاميرا» is the camera and asks nothing");
        ok(Photo.rewrite("خد صورة بالكاميرا").length() > 0, "and it opens the camera");
        ok(!Photo.asks("خد لقطة شاشة"), "a screenshot is not this question");
        ok(Photo.QUESTION.indexOf("لقطة شاشة") >= 0, "the question offers both: «" + Photo.QUESTION + "»");
        ok(Photo.rewrite("صورلي صورة").length() == 0, "«صورلي صورة» asks too");
        ok(Photo.rewrite("خد لقطة شاشة").length() == 0, "a screenshot is not a photo");

        String[] out = new String[1];
        ok("ASK".equals(ShippedPath.act("خد صورة", true, true, out)), "«خد صورة» asks, and does not open the camera");
        ok(ShippedPath.detail("خد صورة").indexOf("لقطة شاشة") >= 0, "and the detail carries the question");
        ok("OPEN".equals(ShippedPath.act("خد صورة بالكاميرا", true, true, out)), "«خد صورة بالكاميرا» opens the camera");
        ok("SHOT".equals(ShippedPath.act("خد لقطة شاشة", true, true, out)), "«خد لقطة شاشة» is still the screenshot");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
