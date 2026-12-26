import ai.ingobia.voice.AppSections;
import ai.ingobia.voice.AppTable;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Needs;
import ai.ingobia.voice.SectionPath;
import ai.ingobia.voice.ShippedPath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Every sentence the app says is a sentence he can hear: no empty slot, no doubled space, and nothing that says
 * «مش لاقي» without naming what it could not find.
 *
 * <p>Main, 26 December: «جملة فيها خانة فاضية = عيب… اعمل حارس على كل الجمل اللي بتتقال». The line that reached the
 * phone was «مش لاقي «» في انستجرام، اللي لاقيته «الرئيسية»، «عمر». أفتح انستجرام نفسه؟» - a row the app could not
 * find was still asked for a word, and the empty slot went out as a sentence. It is measured from the code, not from
 * a screen: every line every set produces, plus every composer called with the worst input it can be given.
 */
public final class SaidCleanTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    /** The sentence column of every set the app is measured on. */
    static final String[][] SETS = {
        {"data/corpus/compose.tsv", "0"}, {"data/corpus/compose_held.tsv", "2"}, {"data/corpus/compose_held2.tsv", "2"},
        {"data/corpus/compose_held3.tsv", "2"}, {"data/corpus/compose_held4.tsv", "2"}, {"data/corpus/compose_train.tsv", "2"},
        {"data/corpus/detail.tsv", "1"}, {"data/corpus/expenses.tsv", "2"}, {"data/corpus/foreign-blind.tsv", "2"},
        {"data/corpus/foreign-eg.tsv", "2"}, {"data/corpus/heldout.tsv", "2"}, {"data/corpus/heldout2.tsv", "2"},
        {"data/corpus/heldout_seed2.tsv", "2"}, {"data/corpus/misheard.tsv", "1"}, {"data/corpus/real-eg.tsv", "2"},
        {"data/corpus/records-pass.tsv", "2"}, {"data/corpus/talk.tsv", "1"}, {"data/corpus/time.tsv", "1"},
        {"data/corpus/train.tsv", "2"}, {"data/corpus/understanding.tsv", "2"},
    };

    /** The line as a comparison reads it: folded, punctuation off, spaces collapsed. */
    static String flat(String s) {
        return ai.ingobia.voice.NameSlot.fold(s == null ? "" : s).replaceAll("[\\p{Punct}؟،«»]", " ").replaceAll("\\s+", " ").trim();
    }

    /** What is wrong with a line, or "" when nothing is. */
    static String wrong(String line) {
        if (line == null) return "";
        if (line.indexOf("«»") >= 0) return "an empty slot «»";
        if (line.indexOf("  ") >= 0) return "a doubled space";
        if (line.indexOf(" \u00a0") >= 0 || line.indexOf("\u00a0 ") >= 0) return "a stray no-break space";
        if (line.startsWith(" ") || line.endsWith(" ")) return "a line that starts or ends with a space";
        if (line.indexOf("مش لاقي برنامج") >= 0) {
            // main, 26 December: the failure line tells the truth - the name he said, the place, and that it is not
            // there. «مش لاقيها» on its own leaves him standing in front of a program with no idea what happened.
            if (line.indexOf("«»") >= 0) return "«مش لاقي برنامج» with an empty name";
            if (line.indexOf("على التليفون") < 0) return "«مش لاقي برنامج» without saying where it is missing";
        }
        if (line.indexOf("مش لاقي") >= 0) {
            // «مش لاقي» must name what it did not find, either in quotes or with a word right after it
            String after = line.substring(line.indexOf("مش لاقي") + "مش لاقي".length()).trim();
            if (after.length() == 0) return "«مش لاقي» and nothing after it";
            if (after.startsWith("«»")) return "«مش لاقي» with an empty name";
        }
        return "";
    }

    private static List<String> labels(String... l) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < l.length; i++) out.add(l[i]);
        return out;
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");

        // 1. EVERY LINE THE APP SAYS ON THE MEASURED SETS (main, 26 December: «حارس على كل الجمل اللي بتتقال»).
        // The echo rule was tried here as a shape rule and is NOT shipped: a statement answered with itself is a
        // real echo only on a branch where the app composes the line, and on 26 December the same shape covered
        // twelve branches whose line is the phone's answer the mirror does not have (CALC, SEARCH, CALL, ALARM,
        // NOTE, SEND, PHONE, STATE, SPLIT, CANNOT, SAY, SHOT) - 40+ false failures. Separating them needs the
        // branch to say whether it speaks or answers, which is a decision, not a measurement; it is recorded in
        // PLAN.md as the next step for the echo guard.
        int rows = 0, said = 0, statements = 0;
        Set<String> branchRows = new LinkedHashSet<String>();
        Set<String> bad = new LinkedHashSet<String>();
        // per branch: how many statement rows it got, and how many of them came back as the sentence itself
        java.util.Map<String, int[]> perBranch = new java.util.TreeMap<String, int[]>();
        Set<String> echoedOnSpeaking = new LinkedHashSet<String>();
        for (int f = 0; f < SETS.length; f++) {
            List<String> lines;
            try { lines = Files.readAllLines(Paths.get(SETS[f][0]), StandardCharsets.UTF_8); } catch (Exception e) { continue; }
            int col = Integer.parseInt(SETS[f][1]);
            for (String line : lines) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] c = line.split("\t");
                if (c.length <= col) continue;
                rows++;
                String said0 = c[col].trim();
                String[] out = new String[1];
                String branch = ShippedPath.act(said0, true, true, out);
                String got = out[0] == null ? "" : out[0].trim();
                if (branch != null && branch.length() > 0) branchRows.add(branch);
                if (got.length() == 0) continue;
                said++;
                String why = wrong(got);
                if (why.length() > 0) bad.add(why + " | «" + said0 + "» -> «" + got + "»");
                boolean question = said0.endsWith("؟") || said0.endsWith("?");
                if (question) continue;
                statements++;
                int[] st = perBranch.get(branch);
                if (st == null) { st = new int[2]; perBranch.put(branch, st); }
                st[0]++;
                if (flat(got).equals(flat(said0))) {
                    st[1]++;
                    if (ShippedPath.speaks(branch)) echoedOnSpeaking.add(branch + " | «" + said0 + "»");
                }
            }
        }
        for (String b : bad) System.out.println("  BAD " + b);
        ok(rows > 1000, "the sets were read (" + rows + " rows)");
        ok(said > 1000, "and the app said something on most of them (" + said + ")");
        ok(bad.isEmpty(), "no line has an empty slot, a doubled space, or «مش لاقي» with nothing named (" + bad.size() + " bad)");
        ok(statements > 1000, "and most rows are statements (" + statements + ")");

        // THE GUARD MAIN ASKED FOR, ON THE BRANCH'S OWN DECLARATION (main, 26 December). A branch that speaks must
        // never answer with the sentence; a branch that answers is allowed to, because the line is the sentence it
        // will act on or the phone's answer the mirror does not have. Three self-checks keep the declaration from
        // rotting: every branch that appears is classified, no speaking branch echoes, and every answering branch
        // does echo at least once (if it stops, it started speaking).
        for (String e : echoedOnSpeaking) System.out.println("  ECHO " + e);
        ok(echoedOnSpeaking.isEmpty(), "no branch that speaks answers with the sentence itself ("
                + echoedOnSpeaking.size() + " echoes)");
        Set<String> unclassified = new LinkedHashSet<String>();
        Set<String> answersNeverEcho = new LinkedHashSet<String>();
        for (java.util.Map.Entry<String, int[]> e : perBranch.entrySet()) {
            String b = e.getKey();
            int[] st = e.getValue();
            if (!ShippedPath.speaks(b) && !ShippedPath.answers(b)) unclassified.add(b);
            if (ShippedPath.speaks(b) && ShippedPath.answers(b)) unclassified.add(b + " (both)");
            if (ShippedPath.answers(b) && st[1] == 0) answersNeverEcho.add(b);
        }
        for (String b : unclassified) System.out.println("  UNCLASSIFIED " + b);
        for (String b : answersNeverEcho) System.out.println("  ANSWERS BUT NEVER ECHOES " + b);
        int echoTotal = 0;
        for (int[] st : perBranch.values()) echoTotal += st[1];
        ok(echoTotal > 0, "the rule is exercised: the answering branches do echo on the sets (" + echoTotal + " rows)");
        ok(unclassified.isEmpty(), "every branch the sets reach is declared speaking or answering ("
                + perBranch.size() + " branches, " + unclassified.size() + " unclassified)");
        ok(answersNeverEcho.isEmpty(), "and every branch declared as answering does answer with the sentence ("
                + answersNeverEcho.size() + " stopped)");

        // 2. THE COMPOSERS, CALLED WITH THE WORST INPUT THEY CAN GET. A guard that only reads the sets misses the
        // line nobody reaches today and everybody reaches tomorrow.
        AppSections m = AppSections.shipped();
        String[] worst = {
            SectionPath.missed("انستجرام", null, labels("الرئيسية")),
            SectionPath.missed("انستجرام", null, null),
            SectionPath.missed("", null, labels()),
            SectionPath.missed("انستجرام", m.row("com.instagram", "status"), labels("الرئيسية")),
            SectionPath.stop("انستجرام", null, "عمر", labels("الرئيسية"), true).said,
            SectionPath.stop("انستجرام", null, "عمر", labels("الرئيسية"), false).said,
            SectionPath.stop("انستجرام", null, "", labels(), true).said,
            SectionPath.stop("", null, "", null, false).said,
            SectionPath.ask("", "", ""),
            SectionPath.ask(null, null, null),
            Needs.ask(""),
            Needs.ask(null),
        };
        // and the not-found line, one composer, naming the program he said
        String[] names = {"وي", "اتصالات", "فودافون", "طلبات", "شاهد", "انغامي", "كلوب هاوس", "تويتر"};
        for (int i = 0; i < names.length; i++) {
            String line = ai.ingobia.voice.AppPkg.notFound(names[i]);
            ok(line.indexOf("«" + names[i] + "»") >= 0, "the not-found line names the program he said: «" + line + "»");
            ok(line.indexOf("على التليفون") >= 0, "and says where it is missing: «" + line + "»");
            ok(wrong(line).length() == 0, "and it is a clean line");
        }
        int badWorst = 0;
        for (int i = 0; i < worst.length; i++) {
            String why = wrong(worst[i]);
            if (why.length() > 0) { badWorst++; System.out.println("  BAD (worst input) " + why + " | «" + worst[i] + "»"); }
            ok(worst[i] != null && worst[i].trim().length() > 0, "a sentence comes out of every call (" + i + ")");
        }
        ok(badWorst == 0, "and none of them has an empty slot or a missing name (" + badWorst + " bad)");

        // 3. THE APP THAT HAS A ROW REACHES IT WHATEVER THE PHONE CALLS IT (main, 26 December: a rule on any
        // package, not a list of variants). com.instagram.android, com.instagram.lite and com.instagram are one app.
        String[] variants = {"com.instagram", "com.instagram.android", "com.instagram.lite", "com.instagram.pro",
            "com.facebook", "com.facebook.katana", "com.facebook.lite", "com.whatsapp", "com.whatsapp.business"};
        int reached = 0;
        for (int i = 0; i < variants.length; i++) {
            AppSections.Row r = m.row(variants[i], "status");
            if (r != null) reached++;
            ok(r != null, "«" + variants[i] + "» reaches its status row (via " + (r == null ? "nothing" : r.pkg) + ")");
        }
        ok(reached == variants.length, "every package name reaches the row its family has (" + reached + " of " + variants.length + ")");
        ok(m.row("com.whatsapp", "status").pkg.equals("com.whatsapp"), "an exact package still answers with itself");
        ok(m.row("com.unknown.app", "status") == null, "an app the table does not have still has no row");
        ok(m.row("com.instagram.android", "nonsense") == null, "and a section it does not have is still nothing");

        // 4. AND THE PHONE'S OWN NAME FOR THE APP IS ONE OF THOSE VARIANTS: the name table, the registry and the
        // sections table must agree about every app that has a row at all.
        String[] appNames = {"انستجرام", "فيسبوك", "واتساب"};
        for (int i = 0; i < appNames.length; i++) {
            String pkg = AppTable.pkgFor(appNames[i]);
            ok(pkg.length() > 0, "the name table knows «" + appNames[i] + "» (" + pkg + ")");
            ok(m.row(pkg, "status") != null, "and «" + appNames[i] + "» (" + pkg + ") reaches its status row");
        }

        // 5. HIS OWN COMMANDS EACH HAVE A BRANCH, AND EVERY BRANCH THEY REACH HAS A ROW IN THE SETS (main, 26
        // December: «أي حاجة أحمد طلبها بالاسم لازم يكون ليها صف واحد على الأقل في مجموعات القياس»). The count is
        // printed, and the ratchet is the number: an uncovered branch is a thing he asked for that nothing measures.
        String[][] his = {{"data/his-correct.tsv", "0"}, {"data/his-touched.tsv", "0"},
            {"data/his-examples.tsv", "0"}, {"data/his-examples.tsv", "1"}, {"data/taught.tsv", "1"}};
        Set<String> branches = new LinkedHashSet<String>();
        int hisN = 0;
        for (int f = 0; f < his.length; f++) {
            List<String> lines;
            try { lines = Files.readAllLines(Paths.get(his[f][0]), StandardCharsets.UTF_8); } catch (Exception e) { continue; }
            int col = Integer.parseInt(his[f][1]);
            for (String line : lines) {
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] c = line.split("\t");
                if (c.length <= col) continue;
                hisN++;
                String got = ShippedPath.act(c[col].trim(), true, true, new String[1]);
                if (got != null && got.length() > 0) branches.add(got);
            }
        }
        ok(hisN > 200, "his own sentences were read (" + hisN + ")");
        int uncovered = 0;
        for (String b : branches) {
            if (!branchRows.contains(b)) { uncovered++; System.out.println("  NO ROW: " + b); }
        }
        ok(uncovered == 0, "every branch his own sentences reach has a row in the sets (" + branches.size()
                + " branches, " + uncovered + " uncovered)");

        System.out.println("SaidCleanTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
