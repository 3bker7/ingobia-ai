// not a suite test: a probe: it prints what the vocabulary does, asserts nothing
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Which words this model actually knows. Vosk prints "Ignoring word missing in vocabulary" for every
 * word a grammar asks for and the model does not have, so one run over a candidate list gives the
 * vocabulary we can build a grammar from — and the words that must be respelled or dropped.
 */
public class VocabProbe {
    public static void main(String[] a) throws Exception {
        String modelDir = a[0];
        String listFile = a[1];
        List<String> words = new ArrayList<String>();
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(listFile), "UTF-8"));
        String line;
        while ((line = r.readLine()) != null) {
            String w = line.trim();
            if (w.length() > 0 && !words.contains(w)) words.add(w);
        }
        r.close();
        StringBuilder g = new StringBuilder("[");
        for (int i = 0; i < words.size(); i++) {
            if (i > 0) g.append(',');
            g.append('"').append(words.get(i).replace("\"", "\\\"")).append('"');
        }
        g.append("]");
        LibVosk.setLogLevel(LogLevel.INFO);
        Model m = new Model(modelDir);
        Recognizer rec = new Recognizer(m, 16000f, g.toString());
        rec.close();
        m.close();
        System.out.println("asked " + words.size() + " words");
    }
}
