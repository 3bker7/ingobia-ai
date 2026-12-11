import ai.ingobia.voice.Wav;
import java.io.File;
import java.io.FileInputStream;

/** The clip that ships in the app must be the shape the engine expects: 16 kHz mono, 3-5 s, small. */
public class WavTest {
    static int bad = 0;
    static void ok(boolean cond, String label) {
        if (!cond) bad++;
        System.out.println((cond ? "OK   " : "BAD  ") + label);
    }
    public static void main(String[] a) throws Exception {
        File f = new File("assets/model-test.wav");
        ok(f.exists(), "the clip is in assets");
        ok(f.length() < 300 * 1024, "the clip is under 300 KB (" + f.length() + " bytes)");
        Wav.Clip c = Wav.read(new FileInputStream(f));
        ok(c.rate == 16000, "16 kHz (" + c.rate + ")");
        ok(c.channels == 1, "mono (" + c.channels + ")");
        ok(c.ms() >= 3000 && c.ms() <= 5000, "3-5 seconds (" + c.ms() + " ms)");
        long loud = 0;
        for (int i = 0; i < c.pcm.length; i++) loud += Math.abs((int) c.pcm[i]);
        ok(loud / Math.max(1, c.pcm.length) > 200, "it is not silence (avg " + (loud / Math.max(1, c.pcm.length)) + ")");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
