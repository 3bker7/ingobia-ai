import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Talk;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * Talk is not a request: thirty sentences where he is talking about himself, and the pair that separates them.
 *
 * <p>His evaluation of the Muse file, 15 December: «افتكرت أكلم المدير» made a call. The number below is the one
 * that matters - how many of the thirty the shipped path acted on - and it was seven before the rule and one after.
 */
public class TalkTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        List<String> lines = Files.readAllLines(Paths.get("data/corpus/talk.tsv"), StandardCharsets.UTF_8);
        int n = 0, acted = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 2) continue;
            n++;
            t(Talk.declarative(f[1]), "talk, not a request: «" + f[1] + "»");
            String[] out = new String[1];
            String did = ShippedPath.act(f[1], true, true, out);
            boolean isAction = !("NOTHING".equals(did) || "ASK".equals(did) || "SPLIT".equals(did)
                    || "INSIDE".equals(did) || "CANNOT".equals(did) || did.length() == 0);
            if (isAction) {
                acted++;
                System.out.println("     acted on: " + did + " «" + f[1] + "»");
            }
        }
        t(n >= 30, "the declarative sentences are there: " + n);
        t(acted == 0, "none of them is acted on: " + acted + " of " + n);

        // the pair that separates the two families: «فكرني» is a request, «افتكرت» is him talking
        t(!Talk.declarative("فكرني أكلم المدير بكرة"), "«فكرني أكلم المدير بكرة» is a request");
        t(Talk.declarative("افتكرت أكلم المدير"), "«افتكرت أكلم المدير» is talk");
        t(!Talk.declarative("اتصل على محمود"), "an order is not talk");
        t(!Talk.declarative("أنا عايز أكلم سارة"), "«أنا عايز» is a request");
        t(Talk.declarative("كنت عايز أكلم سارة"), "«كنت عايز» is his past");
        t(!Talk.declarative("خلاص حط موعد الأحد الجاي"), "«خلاص» opens a request, it does not close a statement");
        System.out.println(bad == 0 ? "TALK: PASS" : "TALK: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
