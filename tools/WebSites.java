// The loop on real pages, not just Wikipedia: a news site, a page of real buttons, a test form, and a plain page.
// Needs the network, so it is a measurement tool and not a suite test. Run it from the tools box with Java 11:
//   javac -encoding UTF-8 -cp $ANDROID_JAR -d /tmp/ws $(sed -n 's/^PURE="\(.*\)"$/\1/p' test/run.sh) tools/WebSites.java
//   java -Dfile.encoding=UTF-8 -cp $ANDROID_JAR:/tmp/ws WebSites
import ai.ingobia.voice.BrainLog;
import ai.ingobia.voice.LinkStore;
import ai.ingobia.voice.Loop;
import ai.ingobia.voice.WebHand;

import java.io.File;

public class WebSites {

    public static void main(String[] a) throws Exception {
        String[][] sites = {
                {"ويكيبيديا (بحث)", "https://ar.wikipedia.org/w/index.php?search={q}", "الذكاء الاصطناعي"},
                {"اليوم السابع", "https://www.youm7.com/", "أخبار الرياضة"},
                {"بي بي سي عربي", "https://www.bbc.com/arabic", "أخبار العالم"},
                {"صفحة فيها أزرار حقيقية", "https://www.selenium.dev/selenium/web/web-form.html", "submit"},
                {"نموذج اختبار", "https://httpbin.org/forms/post", "customer"},
                {"صفحة بسيطة", "https://example.com/", "example"},
        };
        File dir = java.nio.file.Files.createTempDirectory("sites").toFile();
        int ok = 0;
        for (int i = 0; i < sites.length; i++) {
            String name = sites[i][0], url = sites[i][1], goal = sites[i][2];
            LinkStore store = new LinkStore(new File(dir, "l" + i + ".tsv"));
            BrainLog brain = new BrainLog(new File(dir, "b" + i + ".jsonl"));
            long t0 = System.currentTimeMillis();
            String out;
            int pages = 0;
            try {
                WebHand hand = WebHand.search(url, goal);
                ai.ingobia.voice.DeadEnds dead = new ai.ingobia.voice.DeadEnds(new File(dir, "dead-" + i + ".tsv"));
                Loop.Result r = Loop.walk(hand, goal, store, brain, 89, "site-" + i, 5, dead);
                pages = r.pages;
                out = r.answer;
                for (int k = 0; k < r.steps.size(); k++) System.out.println("   · " + r.steps.get(k));
                if (pages >= 5) ok++;
            } catch (Throwable t) {
                out = "وقعت: " + t.getClass().getSimpleName() + " — " + t.getMessage();
            }
            long ms = System.currentTimeMillis() - t0;
            System.out.println("== " + name + "  pages=" + pages + " ms=" + ms);
            System.out.println("   " + out.replace('\n', ' '));
        }
        System.out.println("sites that reached five pages: " + ok + "/" + sites.length);
    }
}
