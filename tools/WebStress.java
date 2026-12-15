// The longest run it can survive: ten pages per site, many sites, nothing caught and hidden.
// Needs the network, so it is a measurement tool and not a suite test.
//   javac -encoding UTF-8 -cp $ANDROID_JAR -d /tmp/ws $(sed -n 's/^PURE="\(.*\)"$/\1/p' test/run.sh) tools/WebStress.java
//   java -Dfile.encoding=UTF-8 -cp $ANDROID_JAR:/tmp/ws WebStress
import ai.ingobia.voice.BrainLog;
import ai.ingobia.voice.LinkStore;
import ai.ingobia.voice.Loop;
import ai.ingobia.voice.WebHand;

import java.io.File;

public class WebStress {

    public static void main(String[] a) throws Exception {
        String[][] sites = {
                {"ويكيبيديا: الذكاء الاصطناعي", "https://ar.wikipedia.org/w/index.php?search={q}", "الذكاء الاصطناعي"},
                {"ويكيبيديا: تعلم الآلة", "https://ar.wikipedia.org/w/index.php?search={q}", "تعلم الآلة"},
                {"ويكيبيديا: مصر", "https://ar.wikipedia.org/w/index.php?search={q}", "مصر"},
                {"اليوم السابع", "https://www.youm7.com/", "أخبار الرياضة"},
                {"بي بي سي عربي", "https://www.bbc.com/arabic", "أخبار العالم"},
                {"الجزيرة", "https://www.aljazeera.net/", "أخبار"},
                {"مصراوي", "https://www.masrawy.com/", "أخبار"},
                {"نموذج httpbin", "https://httpbin.org/forms/post", "customer"},
                {"صفحة أزرار", "https://www.selenium.dev/selenium/web/web-form.html", "submit"},
                {"صفحة بسيطة", "https://example.com/", "example"},
        };
        File dir = java.nio.file.Files.createTempDirectory("stress").toFile();
        int crashed = 0, fivePlus = 0;
        long worst = 0;
        String worstSite = "";
        for (int i = 0; i < sites.length; i++) {
            String name = sites[i][0], url = sites[i][1], goal = sites[i][2];
            LinkStore store = new LinkStore(new File(dir, "l" + i + ".tsv"));
            BrainLog brain = new BrainLog(new File(dir, "b" + i + ".jsonl"));
            long t0 = System.currentTimeMillis();
            String last = "";
            int pages = 0;
            try {
                WebHand hand = WebHand.search(url, goal);
                Loop.Result r = Loop.walk(hand, goal, store, brain, 89, "stress-" + i, 10);
                pages = r.pages;
                if (!r.steps.isEmpty()) last = r.steps.get(r.steps.size() - 1);
            } catch (Throwable t) {
                crashed++;
                last = "وقعت: " + t.getClass().getSimpleName() + " — " + t.getMessage();
            }
            long ms = System.currentTimeMillis() - t0;
            if (ms > worst) { worst = ms; worstSite = name; }
            if (pages >= 5) fivePlus++;
            System.out.println("== " + name + "  pages=" + pages + "/10  ms=" + ms);
            System.out.println("   آخر حاجة: " + last);
        }
        System.out.println("خمس صفحات أو أكتر: " + fivePlus + "/" + sites.length
                + " · وقعت: " + crashed + " · أطول لفة: " + worstSite + " " + worst + "ms");
    }
}
