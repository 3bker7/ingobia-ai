import ai.ingobia.voice.Sources;

/**
 * The order: the screen first, then him, then the network - and never the network when the screen or he answered.
 *
 * <p>Ahmed, 15 December: the network answers about an app in general, not about the screen in front of him.
 */
public class SourcesTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        t(Sources.line(true, false, true, true).equals(Sources.FROM_SCREEN), "the screen answers first");
        t(Sources.line(false, true, true, true).equals(Sources.ASK_HIM), "then him, before any search");
        t(Sources.line(false, false, false, false).equals(Sources.NO_NET), "no network and no answer says so");
        t(Sources.line(false, false, true, true).equals(Sources.FROM_NET), "the network last, when it is certain");
        t(Sources.line(false, false, true, false).equals(Sources.NET_UNSURE), "and an unsure answer is a question");
        t(!Sources.maySearch(true, false, true), "never search when the screen answered");
        t(!Sources.maySearch(false, true, true), "never search when he can be asked");
        t(!Sources.maySearch(false, false, false), "never search without a network");
        t(Sources.maySearch(false, false, true), "search only when the other two failed and there is a network");
        t(Sources.FROM_NET.indexOf("النت") > 0, "the line says where it came from: " + Sources.FROM_NET);
        System.out.println(bad == 0 ? "SOURCES: PASS" : "SOURCES: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
