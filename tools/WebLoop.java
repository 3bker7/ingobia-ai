// Runs the real loop on the live web from a computer: needs the network, so it is a measurement tool, not a suite
// test. How to run it (tools box, Java 11):
//   javac -cp $ANDROID_JAR -d /tmp/wl $(sed -n "s/^PURE=\"\(.*\)\"$/\1/p" test/run.sh) tools/WebLoop.java
//   java -Dfile.encoding=UTF-8 -cp $ANDROID_JAR:/tmp/wl WebLoop
import ai.ingobia.voice.BrainLog;
import ai.ingobia.voice.LinkStore;
import ai.ingobia.voice.Loop;
import ai.ingobia.voice.WebHand;

import java.io.File;
import java.nio.file.Files;

/**
 * The same loop, on a computer: a page fetched and read, a link followed by its address, no emulator and no Chrome.
 *
 * <p>What it measures is the loop itself - which result it opens, whether the page it opens is the page it meant, what
 * it gathers from it, and whether the answer is made of sentences that were really on those pages - because that is
 * the part his phone and a computer share.
 */
public class WebLoop {

    public static void main(String[] a) throws Exception {
        String[] goals = {"الذكاء الاصطناعي", "تعلم الآلة"};
        File dir = Files.createTempDirectory("webloop").toFile();
        int failed = 0;
        for (int i = 0; i < goals.length; i++) {
            String goal = goals[i];
            File links = new File(dir, "links" + i + ".tsv");
            File brainFile = new File(dir, "brain" + i + ".jsonl");
            LinkStore store = new LinkStore(links);
            BrainLog brain = new BrainLog(brainFile);
            WebHand hand = WebHand.search("https://ar.wikipedia.org/w/index.php?search={q}", goal);
            long t0 = System.currentTimeMillis();
            Loop.Result r = Loop.walk(hand, goal, store, brain, 89, "web-" + i, 5);
            long ms = System.currentTimeMillis() - t0;
            System.out.println("== " + goal);
            System.out.println("   pages=" + r.pages + " claims=" + r.claims + " mode=" + r.mode
                    + " ms=" + ms + " ended at=" + hand.url());
            System.out.println("   answer: " + r.answer);
            System.out.println("   brain rows: " + brain.countChain("web-" + i));
            if (r.claims == 0) failed++;
        }
        System.out.println(failed == 0 ? "PASS WebLoop" : "FAIL WebLoop: " + failed + " goals found nothing");
        if (failed != 0) System.exit(1);
    }
}
