import ai.ingobia.voice.Providers;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * His rule, as a test: nothing audio, image or video ever leaves the phone. Speech becomes text on the
 * device, and only the text travels.
 *
 * Two halves. The body builder is checked directly: a body is JSON text or it is refused. And the sources
 * are checked for a second way out - any other writer of a request body, or any multipart/media string in
 * the sender - because a rule that lives in one file can be bypassed by adding a file next to it.
 */
public class CloudTextTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        // ---- a real body passes ----
        String body = Providers.chatBody("gpt-4o-mini", "كلام المستخدم: «اتصل على محمود»", false);
        ok("a real chat body is text JSON", Providers.isTextJson(body));
        ok("and it carries the sentence", body.indexOf("اتصل على محمود") > 0);

        // ---- and nothing that could be media ----
        ok("a base64 blob is refused", !Providers.isTextJson("{\"m\":\"iVBORw0KGgoAAAANSUhEUg\"}"));
        ok("a data URL is refused", !Providers.isTextJson("{\"m\":\"data:audio/wav;base64,AAAA\"}"));
        ok("a JPEG signature is refused", !Providers.isTextJson("{\"m\":\"/9j/4AAQSkZJRg\"}"));
        ok("a RIFF (wav) header is refused", !Providers.isTextJson("{\"m\":\"RIFF....WAVEfmt\"}"));
        ok("an Ogg header is refused", !Providers.isTextJson("{\"m\":\"OggS....\"}"));
        ok("a multipart body is refused", !Providers.isTextJson("{\"m\":\"--boundary=xyz\"}"));
        ok("an octet-stream claim is refused", !Providers.isTextJson("{\"t\":\"application/octet-stream\"}"));
        ok("plain text that is not an object is refused", !Providers.isTextJson("hello"));
        ok("null is refused", !Providers.isTextJson(null));
        ok("empty is refused", !Providers.isTextJson(""));
        ok("the content type it sends is JSON", Providers.CONTENT_TYPE.equals("application/json"));

        // ---- one way out of the app, and it is that one ----
        File dir = new File("src/ai/ingobia/voice");
        File[] files = dir.listFiles();
        ok("the sources are there", files != null && files.length > 50);
        List<String> writers = new ArrayList<String>();
        List<String> contentTypes = new ArrayList<String>();
        for (int i = 0; files != null && i < files.length; i++) {
            if (!files[i].getName().endsWith(".java")) continue;
            String src = new String(Files.readAllBytes(files[i].toPath()), StandardCharsets.UTF_8);
            if (src.indexOf("getOutputStream") >= 0) writers.add(files[i].getName());
            String[] lines = src.split("\n");
            for (int k = 0; k < lines.length; k++) {
                if (lines[k].indexOf("\"Content-Type\"") >= 0) {
                    contentTypes.add(files[i].getName() + ": " + lines[k].trim());
                }
            }
        }
        for (int i = 0; i < contentTypes.size(); i++) System.out.println("   CONTENT TYPE — " + contentTypes.get(i));
        ok("the only place a request body is written is Cloud.java",
                writers.size() == 1 && writers.get(0).equals("Cloud.java"));
        // and the only content type any request claims is the JSON one, set in the guarded method
        ok("exactly one place sets a content type", contentTypes.size() == 1);
        ok("it is Cloud.java", contentTypes.size() == 1 && contentTypes.get(0).startsWith("Cloud.java"));
        ok("and it uses the JSON constant", contentTypes.size() == 1
                && contentTypes.get(0).indexOf("Providers.CONTENT_TYPE") > 0);

        String cloud = new String(Files.readAllBytes(new File(dir, "Cloud.java").toPath()), StandardCharsets.UTF_8);
        ok("Cloud writes through one guarded method", cloud.indexOf("writeText(") > 0);
        ok("and refuses a body that is not text JSON", cloud.indexOf("isTextJson") > 0);

        System.out.println("     writers: " + writers + ", content types: " + contentTypes.size());
        System.out.println("CloudTextTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
