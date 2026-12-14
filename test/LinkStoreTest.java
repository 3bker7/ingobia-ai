import ai.ingobia.voice.LinkStore;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The relations survive a restart, a damaged line is counted rather than invented, and a write that did not land
 * says so.
 */
public class LinkStoreTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        File dir = Files.createTempDirectory("links").toFile();
        File f = new File(dir, "links.tsv");

        LinkStore s = new LinkStore(f);
        t(s.links().count("الذكاء الاصطناعي", "تعلم الآلة") == 0, "a new store knows nothing");
        t(s.learn("الذكاء الاصطناعي فرع من علوم الحاسب وفيه تعلم الآلة"), "learning a page is kept");
        t(s.learn("تعلم الآلة جزء من الذكاء الاصطناعي"), "and a second page");

        // restart: what it taught itself is still there
        LinkStore again = new LinkStore(f);
        t(again.links().count("الذكاء الاصطناعي", "تعلم الآلة") >= 2,
                "after a restart the relation is still there: " + again.links().count("الذكاء الاصطناعي", "تعلم الآلة"));
        t(again.damaged() == 0, "and nothing was damaged on the way");

        // a step that worked on his phone is kept too, and stays confirmed
        t(again.worked("الذكاء الاصطناعي", "تعلم الآلة"), "confirming a relation is kept");
        LinkStore third = new LinkStore(f);
        t(third.links().confirmedCount("الذكاء الاصطناعي", "تعلم الآلة") == 1, "and it is still confirmed after a restart");

        // a damaged line is counted, not invented, and the good lines still load
        File g = new File(dir, "damaged.tsv");
        FileOutputStream out = new FileOutputStream(g);
        out.write(("s garbage\nc a|b notanumber\ns " + third.links().toLines().get(0).substring(2) + "\n")
                .getBytes(StandardCharsets.UTF_8));
        out.close();
        LinkStore d = new LinkStore(g);
        t(d.damaged() == 2, "two damaged lines are counted: " + d.damaged());

        // a write that cannot land says so, and does not pretend
        File nowhere = new File(new File(dir, "no-such-folder"), "links.tsv");
        LinkStore n = new LinkStore(nowhere);
        t(!n.save(), "a write to a folder that does not exist says it failed");

        System.out.println(bad == 0 ? "PASS LinkStoreTest" : "FAIL LinkStoreTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
