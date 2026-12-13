// not a suite test: it is driven by test/picture-e2e.sh, which feeds it a real engine's output from an image
import ai.ingobia.voice.PictureRead;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * One line of the real path, from the engine's own output to a number: reads the text on stdin exactly as the
 * engine produced it, runs the same decision code the app runs, and prints the amount or the reason.
 *
 * It exists so the end-to-end test can start from an image file rather than from a string a test made up.
 */
public class PictureE2E {
    public static void main(String[] args) throws Exception {
        StringBuilder sb = new StringBuilder();
        BufferedReader r = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        String l;
        while ((l = r.readLine()) != null) sb.append(l).append('\n');
        PictureRead.Result res = PictureRead.read(sb.toString(), 1765584000000L);
        if (res.ok()) System.out.println("AMOUNT=" + res.plan.lines.get(0).piastres);
        else System.out.println("REASON=" + res.reason);
    }
}
