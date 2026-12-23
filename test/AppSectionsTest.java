import ai.ingobia.voice.AppSections;
import ai.ingobia.voice.Sections;

import java.util.ArrayList;
import java.util.List;

/**
 * The per-app name table, and the rule that makes a written name safe (main's decision, 23 December).
 *
 * <p>A row written from public knowledge is <b>unverified</b> and may not act on its own. It may build a path and
 * walk it; on arrival the app reads the screen it stopped on and looks for the row's own words. A match is the only
 * thing that makes the row <b>verified</b>, because the screen is the evidence. No match means no execution, and the
 * sentence names what was missing and what was there instead.
 */
public final class AppSectionsTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    private static List<String> labels(String... l) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < l.length; i++) out.add(l[i]);
        return out;
    }

    public static void main(String[] a) throws Exception {
        AppSections m = AppSections.shipped();
        Sections vocab = Sections.shipped();
        ok(m.size() >= 15, "the shipped table has rows for the three apps (" + m.size() + ")");
        ok(vocab.size() >= 8, "and the vocabulary it points at is the shipped one (" + vocab.size() + ")");

        // every shipped row starts unverified: nothing in the file has seen a screen
        int unverified = 0;
        for (int i = 0; i < m.all().size(); i++) if (AppSections.UNVERIFIED.equals(m.all().get(i).state)) unverified++;
        ok(unverified == m.size(), "every shipped row is unverified (" + unverified + " of " + m.size() + ")");

        // the app's own word for the section, which is the whole reason the table exists
        ok(m.words("com.whatsapp", "status")[0].equals("الحالة"), "WhatsApp calls a story «الحالة»");
        ok(m.words("com.instagram", "status")[0].equals("ستوري"), "Instagram calls it «ستوري»");
        ok(m.words("com.instagram", "profile").length > 0, "and it has a name for the profile");

        // the table's own check: names, never a route; known sections; a state; an anchor
        List<String> defects = AppSections.defects(m, vocab);
        ok(defects.isEmpty(), "the shipped table has no defects" + (defects.isEmpty() ? "" : ": " + defects));

        // a route written into the name table is the thing this file keeps out
        AppSections bad = AppSections.parse(
                "pkg\tsection\twords\tanchor\tstate\tnote\n"
                + "com.instagram\tstory\tستوري\tالقصص\tunverified\ttap the second ring\n");
        ok(!AppSections.defects(bad, vocab).isEmpty(), "a note that describes a tap is a defect");
        AppSections bad2 = AppSections.parse(
                "pkg\tsection\twords\tanchor\tstate\tnote\n"
                + "com.instagram\tstory\tستوري\t2\tunverified\ta number in the anchor\n");
        ok(!AppSections.defects(bad2, vocab).isEmpty(), "a coordinate is a defect");
        AppSections bad3 = AppSections.parse(
                "pkg\tsection\twords\tanchor\tstate\tnote\n"
                + "com.instagram\tnonsense\tكلمة\tكلمة\tunverified\t\n");
        ok(!AppSections.defects(bad3, vocab).isEmpty(), "a section the vocabulary does not know is a defect");
        AppSections bad4 = AppSections.parse(
                "pkg\tsection\twords\tanchor\tstate\tnote\n"
                + "com.instagram\tstory\tستوري\t\tunverified\t\n");
        ok(!AppSections.defects(bad4, vocab).isEmpty(), "a row with no anchor is a defect, because arrival could never be checked");

        // the arrival check: the screen is the evidence
        AppSections.Row wa = m.row("com.whatsapp", "status");
        AppSections.Arrival there = AppSections.arrival(wa, labels("Chats", "الحالات", "المكالمات"), "واتساب");
        ok(there.arrived, "the words on the screen mean the app arrived");
        ok(AppSections.VERIFIED.equals(wa.seen().state), "and that is what makes the row verified");
        ok(!AppSections.mayExecuteAlone(wa), "an unverified row may not act on its own");
        ok(AppSections.mayExecuteAlone(wa.seen()), "the same row, seen on a screen, may");

        AppSections.Arrival not = AppSections.arrival(wa, labels("Chats", "Calls", "Settings"), "واتساب");
        ok(!not.arrived, "a screen without the word is not an arrival");
        ok(not.said.indexOf("مش لاقي") >= 0 && not.said.indexOf("الحالات") >= 0,
                "and the sentence names what it was looking for");
        ok(not.said.indexOf("اللي لاقيته") >= 0 && not.said.indexOf("Chats") >= 0,
                "and what was actually there");

        // one word claimed by two sections in the same app is a defect, exactly as a clash in the vocabulary is
        AppSections clash = AppSections.parse(
                "pkg\tsection\twords\tanchor\tstate\tnote\n"
                + "com.instagram\tstory\tستوري\tالقصص\tunverified\t\n"
                + "com.instagram\tpost\tستوري\tالمنشورات\tunverified\t\n");
        ok(!AppSections.defects(clash, vocab).isEmpty(), "one word for two sections in one app is a defect");

        System.out.println("AppSectionsTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
