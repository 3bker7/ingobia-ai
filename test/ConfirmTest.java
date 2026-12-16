import ai.ingobia.voice.Confirm;

import java.util.ArrayList;
import java.util.List;

/**
 * Confirming the buttons of a screen with his eye: the names are listed, he ticks what is not a button, and nothing is
 * saved until he taps save.
 *
 * <p>Ahmed, 15 and 16 December: the name saved is the screen's own letters, so a tick removes that exact name and not
 * a lookalike; fewer than three names is not a screen and the save refuses; and a screen read and never confirmed
 * writes nothing at all.
 */
public class ConfirmTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static void eq(String want, String got, String label) {
        t(want.equals(got), label + (want.equals(got) ? "" : " — want «" + want + "» got «" + got + "»"));
    }

    static List<String> l(String... s) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < s.length; i++) out.add(s[i]);
        return out;
    }

    public static void main(String[] a) {
        List<String> screen = l("الستوري", "الإعدادات", "الإشعارات", "المزيد", "ستوري");

        // what he is shown: the screen's own letters, once each, in the order the screen has them
        List<String> shown = Confirm.offered(l(" الستوري ", "الإعدادات", "الستوري", "", "الإشعارات", "المزيد", "ستوري"));
        t(shown.size() == 5, "a repeated name is shown once: " + shown.size());
        eq("الستوري", shown.get(0), "the space around a name is taken off and the letters are not touched");
        t(shown.contains("ستوري") && shown.contains("الستوري"), "«ستوري» and «الستوري» are two different names");

        // nothing is saved unless he taps save: the walk is a reading
        t(Confirm.kept(screen, l("الستوري"), false).isEmpty(), "no tap on save, nothing saved");
        t(Confirm.kept(screen, l(), false).isEmpty(), "and nothing ticked without a tap saves nothing either");

        // a tick removes that exact name, and the rest keep their order
        List<String> kept = Confirm.kept(screen, l("الستوري", "المزيد"), true);
        t(kept.size() == 3, "two ticked, three left: " + kept.size());
        t(!kept.contains("الستوري") && !kept.contains("المزيد"), "the ticked ones are gone");
        t(kept.contains("ستوري"), "and the lookalike stays: «ستوري» is not «الستوري»");
        eq("الإعدادات", kept.get(0), "what is left keeps the screen's order");

        // the floor: fewer than three names is not a screen, and the save refuses
        t(Confirm.kept(screen, l("الستوري", "المزيد", "ستوري"), true).isEmpty(), "two left is not saved");
        t(!Confirm.canSave(screen, l("الستوري", "المزيد", "ستوري")), "and the save button is off");
        t(Confirm.canSave(screen, l("الستوري", "المزيد")), "three left, the save button is on");

        // what he reads, in his words
        eq("دي ٥ أسماء شفتهم على الشاشة — دوس على اللي مش زرار", Confirm.askLine(5), "the line above the list");
        eq("دي اسمين شفتهم على الشاشة — دوس على اللي مش زرار", Confirm.askLine(2), "two names, in the dual");
        eq("هحفظ ٥ زرار", Confirm.countLine(5, 0), "five kept, nothing dropped");
        eq("هحفظ ٣ زرار، وشلت اسمين", Confirm.countLine(5, 2), "three kept, two dropped");
        eq("مش هحفظ — فاضل اسمين، قليلين على شاشة", Confirm.countLine(5, 3), "under the floor it refuses and says why");

        // the eye path and the voice path end in the same place: the same kept list, saved the same way
        t(Confirm.kept(screen, l("المزيد"), true).equals(ai.ingobia.voice.ScreenMap.keep(screen, l("المزيد"))),
                "a tick and a spoken name remove the same name");
        System.out.println(bad == 0 ? "CONFIRM: PASS" : "CONFIRM: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
