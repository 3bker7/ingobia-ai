// not a suite test: a probe: it measures memory by hand
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** Where the memory goes: the model on its own, and a recogniser with and without the dictionary. */
public class RamProbe {
    public static void main(String[] a) throws Exception {
        String dir = a[0];
        LibVosk.setLogLevel(LogLevel.WARNINGS);
        System.out.println("baseline        " + rss() + " MB");
        long t0 = System.currentTimeMillis();
        Model m = new Model(dir);
        System.out.println("+model          " + rss() + " MB  (load " + (System.currentTimeMillis() - t0) + " ms)");
        Recognizer free = new Recognizer(m, 16000f);
        System.out.println("+free recogn.   " + rss() + " MB");
        free.close();
        System.gc(); Thread.sleep(200);
        System.out.println(" free closed    " + rss() + " MB");
        List<String> phrases = new ArrayList<String>();
        for (int i = 1; i < a.length; i++) phrases.add(a[i]);
        String g = ai.ingobia.voice.Grammar.json(phrases);
        long t1 = System.currentTimeMillis();
        Recognizer gram = new Recognizer(m, 16000f, g);
        System.out.println("+dict recogn.   " + rss() + " MB  (" + phrases.size() + " phrases, build " + (System.currentTimeMillis() - t1) + " ms)");
        short[] silence = new short[16000];
        long t2 = System.currentTimeMillis();
        for (int i = 0; i < 10; i++) gram.acceptWaveForm(silence, silence.length);
        System.out.println("  10s silence   " + (System.currentTimeMillis() - t2) + " ms, " + rss() + " MB");
        gram.close();
        m.close();
        System.gc(); Thread.sleep(300);
        System.out.println("all closed      " + rss() + " MB");
    }

    static long rss() {
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/self/status")));
            String line;
            while ((line = r.readLine()) != null) if (line.startsWith("VmRSS:")) return Long.parseLong(line.replaceAll("[^0-9]", "")) / 1024L;
        } catch (Throwable ignored) {
        } finally {
            if (r != null) try { r.close(); } catch (Throwable ignored) { }
        }
        return -1;
    }
}
