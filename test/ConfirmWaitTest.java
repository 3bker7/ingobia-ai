import java.io.File;

/**
 * A question the app asks him stays on the screen until he answers it.
 *
 * <p>Ahmed's screen review, 19 December, item 3: the confirm screens closed themselves. A confirm that closes on a
 * timer takes his choice away and says nothing about what happened - he is left not knowing whether the call was
 * made or the message went, which is the silence he said is the worst answer. So the timer is gone from every
 * screen whose closing means "he did not answer": the question waits for «اتصل» / «ابعت» / «إلغاء», and back still
 * works.
 *
 * <p>The one exception is a screen that is waiting on something that expires by itself: «الخطة» is cancelled after
 * 30 seconds, and it says so before it closes («مفيش حاجة اتعملت»). That is not silence, so it stays.
 */
public final class ConfirmWaitTest {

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

    static String read(File r, String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(r, path).toPath()),
                    java.nio.charset.Charset.forName("UTF-8"));
        } catch (Exception e) {
            System.out.println("could not read " + path + ": " + e);
            return "";
        }
    }

    static boolean has(File r, String path, String needle) {
        return read(r, path).indexOf(needle) >= 0;
    }

    public static void main(String[] a) {
        File r = root();
        // the two dangerous ones lose the timer altogether (Ahmed, 19 December); the rest keep it only shown and
        // said, and CountdownTest holds that half
        String[] waits = {
            "src/ai/ingobia/voice/ConfirmCall.java",
            "src/ai/ingobia/voice/ChooseContact.java",
        };
        // --- none of them closes itself while the question is unanswered
        for (int i = 0; i < waits.length; i++) {
            String path = waits[i];
            ok("no unanswered timer in " + path, !has(r, path, "AUTO_CLOSE_MS"));
        }

        // --- and each of them still has its own two ways out, so waiting is not a trap
        ok("the call question still dials", has(r, "src/ai/ingobia/voice/ConfirmCall.java", "public void onClick(View v) { dial(); }"));
        ok("and still has «إلغاء»", has(r, "src/ai/ingobia/voice/ConfirmCall.java", "إلغاء"));
        ok("the status question still has its publish button",
                has(r, "src/ai/ingobia/voice/ConfirmStatus.java", "posted"));
        ok("the route question still has its go button",
                has(r, "src/ai/ingobia/voice/ConfirmRoute.java", "goButton"));
        ok("the number choice still closes on a press",
                has(r, "src/ai/ingobia/voice/ChooseContact.java", "finish()"));
        ok("the app question still has «ده مش هو»",
                has(r, "src/ai/ingobia/voice/ChooseApp.java", "ده مش هو"));

        // --- item 10 (19 December): the sentence he must check is the biggest thing on the screen
        String cs = read(r, "src/ai/ingobia/voice/ConfirmStatus.java");
        ok("the sentence to publish is at least 22sp", cs.indexOf("body.setTextSize(22)") >= 0);
        ok("and nothing on that screen is smaller than 18sp",
                cs.indexOf("setTextSize(17)") < 0 && cs.indexOf("setTextSize(15)") < 0 && cs.indexOf("setTextSize(11)") < 0);

        // --- the one that does close on a timer is the plan, and it says what happened before it goes
        ok("the plan still expires", has(r, "src/ai/ingobia/voice/ConfirmPlan.java", "AUTO_CLOSE_MS"));
        ok("and it says nothing was done before it closes",
                has(r, "src/ai/ingobia/voice/ConfirmPlan.java", "مفيش حاجة اتعملت"));
        ok("and it cancels the pending thing, so nothing runs late",
                has(r, "src/ai/ingobia/voice/ConfirmPlan.java", "Pending.cancel"));

        // --- the timer that stays is not the confirm's: no confirm screen may speak a result it did not get
        // the result is announced from the press, never from a clock: it comes after the dial, not before it
        String call = read(r, "src/ai/ingobia/voice/ConfirmCall.java");
        int dialAt = call.indexOf("private void dial()");
        ok("the call question announces the result only from the press", dialAt > 0
                && call.indexOf("Notice.result", dialAt) > dialAt);

        System.out.println("ConfirmWaitTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
