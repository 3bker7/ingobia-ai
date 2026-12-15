import ai.ingobia.voice.Stuck;

/**
 * Stuck in front of an unknown place: search with a network, say so without one, and never invent the way.
 *
 * <p>Ahmed, 15 December: no «مش قادر», and no path the app is not sure of. The three outcomes say three
 * different things, and only one of them ends in an action.
 */
public class StuckTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        t(Stuck.line(false, false).equals(Stuck.NO_NET), "offline says it needs a network");
        t(Stuck.line(false, true).equals(Stuck.NO_NET), "offline never claims it learned anything");
        t(Stuck.line(true, false).equals(Stuck.NOT_SURE), "searched and not sure is a question, not a path");
        t(Stuck.line(true, true).equals(Stuck.FOUND), "searched and sure is the only one that acts");
        t(!Stuck.FOUND.equals(Stuck.NOT_SURE) && !Stuck.NOT_SURE.equals(Stuck.NO_NET),
                "the three outcomes are said differently");
        t(Stuck.worthSearching(true, false), "worth searching when there is a network and no map");
        t(!Stuck.worthSearching(false, false), "not worth searching offline");
        t(!Stuck.worthSearching(true, true), "and not when the app already has the map");
        t(Stuck.NO_NET.indexOf("نت") > 0, "the offline line names what is missing: " + Stuck.NO_NET);
        t(Stuck.NOT_SURE.indexOf("مؤكدة") > 0, "the unsure line says the answer was not certain: " + Stuck.NOT_SURE);
        System.out.println(bad == 0 ? "STUCK: PASS" : "STUCK: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
