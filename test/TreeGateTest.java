import ai.ingobia.voice.Capture;
import ai.ingobia.voice.Dict;
import ai.ingobia.voice.TreeGate;

/**
 * The hides_tree rows, used for the one decision they can actually make: whether reading this app's
 * screen is worth trying, and whether an empty reading means "nothing there" or "nothing visible".
 *
 * The cases that matter are the ones where getting it wrong would lie to him: an app that hides its
 * whole tree must not be reported as an empty screen, and an app that only hides part of it must not
 * have a button declared missing.
 */
public class TreeGateTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, Object got, Object want) {
        ok(what + " (got " + got + ", want " + want + ")", got == null ? want == null : got.equals(want));
    }

    static Dict dict(String... lines) {
        StringBuilder sb = new StringBuilder("kind\tapp\tkey\tvalue_ar\tvalue_en\tnode_hint\tsource\tconfidence\tnote\n");
        for (int i = 0; i < lines.length; i++) sb.append(lines[i]).append('\n');
        return Dict.parse(sb.toString());
    }

    public static void main(String[] a) throws Exception {
        // ---- the real table, as shipped ----
        Dict real = Dict.parse(new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("assets/appdict.tsv")), java.nio.charset.StandardCharsets.UTF_8));

        TreeGate.Verdict w = TreeGate.forApp(real, "com.whatsapp", "WhatsApp", false);
        eq("WhatsApp is partly hidden, so a capture is worth trying", w.kind, TreeGate.WORTH_TRYING_DOUBT);
        ok("the WhatsApp verdict names a row", w.row.length() > 0);
        ok("the WhatsApp verdict has a sentence to say", w.sentence.length() > 0);

        TreeGate.Verdict g = TreeGate.forApp(real, "com.example.notes", "Notes", false);
        eq("an app with no row is read normally", g.kind, TreeGate.WORTH_TRYING);
        eq("nothing to say about an app with no row", g.sentence, "");

        // an empty reading on a partly hidden app must not claim the screen is empty
        ok("an empty reading on WhatsApp does not say «مفيش حاجة أتعلمها هنا»",
                !TreeGate.emptyReading(w).equals(Capture.NOTHING));
        ok("an empty reading on a plain app still says it plainly",
                TreeGate.emptyReading(g).equals(Capture.NOTHING));

        // the lite app is its own app and must not answer for the base one
        TreeGate.Verdict lite = TreeGate.forApp(real, "com.facebook.lite", "Facebook Lite", false);
        eq("Facebook Lite is matched on its own name", lite.kind, TreeGate.WORTH_TRYING_DOUBT);
        TreeGate.Verdict fb = TreeGate.forApp(real, "", "Facebook", false);
        ok("the Facebook row is not the Lite row", !fb.row.equals(lite.row));

        // ---- a whole subtree hidden: the capture is not worth trying at all ----
        Dict whole = dict("hides_tree\tBanking\tyes\t\t\t\t\tdocumented\tthe whole window is a secure surface");
        TreeGate.Verdict b = TreeGate.forApp(whole, "com.bank.app", "Banking", false);
        eq("a documented whole-hidden row stops the capture", b.kind, TreeGate.NOT_WORTH_TRYING);
        ok("the skip is said out loud", b.sentence.length() > 0);
        ok("the skip sentence is not the empty-screen sentence", !b.sentence.equals(Capture.NOTHING));

        Dict guessed = dict("hides_tree\tBanking\tyes\t\t\t\t\tmodel\ta guess");
        TreeGate.Verdict gb = TreeGate.forApp(guessed, "com.bank.app", "Banking", false);
        eq("a model-written whole-hidden row only adds doubt", gb.kind, TreeGate.WORTH_TRYING_DOUBT);

        // a community row is allowed to stop it, and one that was contradicted twice is not
        Dict community = dict("hides_tree\tBanking\tyes\t\t\t\t\thttps://example\tcommunity\treported");
        eq("a community whole-hidden row stops the capture",
                TreeGate.forApp(community, "com.bank.app", "Banking", false).kind, TreeGate.NOT_WORTH_TRYING);

        Dict contradicted = dict("hides_tree\tBanking\tyes\t\t\t\t\thttps://example\tcommunity\treported");
        contradicted.rows.get(0).contradictions = 2;
        eq("a row contradicted twice is ignored", 
                TreeGate.forApp(contradicted, "com.bank.app", "Banking", false).kind, TreeGate.WORTH_TRYING);

        // ---- the generic Flutter condition, the one that can be checked on the phone ----
        Dict flutterRow = dict("hides_tree\tany Flutter app\tpartial\t\t\t\thttps://example\tcommunity\tFlutter semantics");
        eq("a Flutter app gets doubt when the runtime is there",
                TreeGate.forApp(flutterRow, "com.example.app", "Some App", true).kind, TreeGate.WORTH_TRYING_DOUBT);
        eq("the same app with no Flutter runtime is read normally",
                TreeGate.forApp(flutterRow, "com.example.app", "Some App", false).kind, TreeGate.WORTH_TRYING);

        // ---- worst wins when an app carries two rows ----
        Dict two = dict("hides_tree\tBanking\tpartial\t\t\t\t\tdocumented\tpartly hidden",
                        "hides_tree\tBanking\tyes\t\t\t\t\tdocumented\tfully hidden");
        eq("the worst row decides", TreeGate.forApp(two, "com.bank.app", "Banking", false).kind,
                TreeGate.NOT_WORTH_TRYING);

        // ---- every app the real table names resolves from its package ----
        eq("WhatsApp Business is its own app", TreeGate.canonical("com.whatsapp.w4b"), "whatsappbusiness");
        eq("YouTube Music is not YouTube", TreeGate.canonical("com.google.android.apps.youtube.music"), "youtubemusic");
        eq("an unknown package falls back to its last segment", TreeGate.canonical("com.acme.notes"), "notes");

        // ---- every named app in the real table is reachable by its own name: a row that can never be
        // found is a row that silently does nothing ----
        int named = 0, unreachable = 0;
        for (int i = 0; i < real.rows.size(); i++) {
            Dict.Row r = real.rows.get(i);
            if (!Dict.HIDES_TREE.equals(r.kind) || r.dropped()) continue;
            if (r.app.toLowerCase(java.util.Locale.ROOT).startsWith("any ")) continue;
            named++;
            if (TreeGate.forApp(real, "", r.app, false).kind == TreeGate.WORTH_TRYING) unreachable++;
        }
        eq("every named app row is found by its own name", unreachable, 0);
        ok("the real table has the named apps it says it has", named >= 20);

        System.out.println("TreeGateTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
