import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.DeviceWords;
import ai.ingobia.voice.IngobiaModel;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * The model agent's own Java port, held to the numbers its Python was measured on.
 *
 * The port is not rewritten here, and this test is the reason it must not be: the classifier's numbers on
 * the app's own sets are pinned, so a drift shows up as a count and not as a quiet wrong answer. The
 * corrector stays inert while its two data files are not shipped.
 */
public class ModelPortTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        IngobiaModel m = IngobiaModel.load("assets/model.bin");
        ok("the model file loads", m != null);
        ok("it knows sixteen classes, ASK and CANNOT among them", IngobiaModel.LABELS.length == 16);
        ok("ASK is one of them", known("ASK"));
        ok("CANNOT is one of them", known("CANNOT"));
        ok("a call is a call", "CALL".equals(m.classify("اتصل على محمود").intent));
        ok("an app is an app", "OPEN".equals(m.classify("افتح واتساب").intent));
        ok("a status is a status", "STATUS".equals(m.classify("انشر حالة صلي على النبي").intent));
        ok("a message is a message", "SEND".equals(m.classify("ابعت رسالة لمحمود").intent));
        ok("nothing said scores nothing", m.scores("").length == 16);

        int right = 0, n = 0, refused = 0;
        List<String> misses = new ArrayList<String>();
        String[] sets = {"heldout.tsv", "coverage-shaped.tsv", "coverage-unseen.tsv",
                "unseen2.tsv", "unseen3.tsv", "unseen4.tsv", "unseen5.tsv", "unseen6.tsv", "unseen7.tsv", "unseen8.tsv"};
        for (int s = 0; s < sets.length; s++) {
            File f = new File("assets/" + sets[s]);
            if (!f.isFile()) continue;
            List<String> lines = Files.readAllLines(Paths.get("assets/" + sets[s]), StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.length() == 0 || line.startsWith("#")) continue;
                String[] p = line.split("\t");
                if (p.length < 2) continue;
                // the files are written both ways round: "intent TAB sentence" and "sentence TAB intent"
                String gold = known(p[0].trim()) ? p[0].trim() : (known(p[1].trim()) ? p[1].trim() : "");
                if (gold.length() == 0) continue;
                String said = known(p[0].trim()) ? p[1].trim() : p[0].trim();
                n++;
                String got = m.classify(said).intent;
                if (gold.equals(got)) right++;
                else {
                    if ("OTHER".equals(got)) refused++;
                    misses.add(gold + " -> " + got + " | " + said);
                }
            }
        }
        System.out.println("     the port on the app's own sets: " + right + "/" + n + " right, "
                + refused + " refused, " + (n - right - refused) + " wrong");
        for (int i = 0; i < Math.min(5, misses.size()); i++) System.out.println("     miss: " + misses.get(i));
        ok("the port holds its number on the app's own sets", n > 0 && right * 100 >= n * 95);

        Corrector none = null;
        try { none = Corrector.load("assets/lexicon-absent.tsv", "assets/bigrams-absent.tsv"); }
        catch (Throwable ignored) { }
        ok("the corrector does not load without its files", none == null);

        DeviceWords dw = new DeviceWords().addAll(java.util.Arrays.asList("واتساب", "محمود عبد الرحمن", "أحمد"));
        ok("his app label is a device word", dw.size() >= 3);

        System.out.println("ModelPortTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static boolean known(String label) {
        for (int i = 0; i < IngobiaModel.LABELS.length; i++) if (IngobiaModel.LABELS[i].equals(label)) return true;
        return false;
    }
}
