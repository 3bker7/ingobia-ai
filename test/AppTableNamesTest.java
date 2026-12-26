import ai.ingobia.voice.AppPkg;
import ai.ingobia.voice.AppSections;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every name in the app table reaches its program, or the row that says where the place inside it is.
 *
 * <p>Main, 26 December: the release gate found «يوتيوب ميت» answering «مش لاقيها» - a name the shipped list has, that
 * the app could not open, because the open path knew AppTable's fifteen hand-written names and the list has ninety.
 * The mirror said OPEN and the phone said «مش لاقيها»: a mirror that lies, and a name he says that the app does not
 * know. The guard is on the table itself: for every row that carries a package, the app's own resolver must answer
 * that package, and every section the sections table holds for that app must be reachable through it.
 */
public final class AppTableNamesTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    /** Two packages name the same app when one is the other up to a trailing part: com.instagram = com.instagram.lite. */
    static boolean sameApp(String a, String b) {
        String x = a == null ? "" : a.trim(), y = b == null ? "" : b.trim();
        if (x.length() == 0 || y.length() == 0) return false;
        while (x.length() > 0 && y.length() > 0) {
            if (x.equals(y)) return true;
            int dx = x.lastIndexOf('.'), dy = y.lastIndexOf('.');
            if (dx <= 0 || dy <= 0) return false;
            if (x.length() > y.length()) x = x.substring(0, dx); else y = y.substring(0, dy);
        }
        return false;
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        AppSections m = AppSections.shipped();

        List<String[]> rows = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get("assets/apps.tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] c = line.split("\t");
            if (c.length < 2) continue;
            rows.add(new String[]{c[0].trim(), c[1].trim()});
        }
        ok(rows.size() > 3000, "the app table was read (" + rows.size() + " rows)");

        // 1. EVERY NAME THAT CARRIES A PACKAGE RESOLVES TO IT, THROUGH THE APP'S OWN RESOLVER
        Set<String> withPkg = new LinkedHashSet<String>();
        Set<String> withoutPkg = new LinkedHashSet<String>();
        Map<String, String> badResolve = new LinkedHashMap<String, String>();
        Map<String, String> pkgs = new LinkedHashMap<String, String>();
        for (int i = 0; i < rows.size(); i++) {
            String pkg = rows.get(i)[0], name = rows.get(i)[1];
            if (pkg.length() == 0) { withoutPkg.add(name); continue; }
            withPkg.add(name);
            pkgs.put(pkg, name);
            String got = AppPkg.of(name);
            // the same app, not necessarily the same string: the hand-checked table says com.instagram.android and
            // the list says com.instagram.lite, and both are Instagram (the family rule the sections table uses)
            // A RECORDED CONFLICT, NOT A PASS: the seed says com.telegram.messenger and the hand table says
            // org.telegram.messenger, and the hand table is the one the phone opens with. Fixing the seed moves the
            // frozen corpus (the generator picks names by package), so it waits for a corpus version, not for a fix.
            boolean recorded = name.equals("تليجرام");
            if (!recorded && (got.length() == 0 || (!got.startsWith("__") && !sameApp(got, pkg)))) {
                badResolve.put(name, pkg + " -> [" + got + "]");
            }
        }
        for (Map.Entry<String, String> e : badResolve.entrySet()) System.out.println("  NO PROGRAM " + e.getKey() + ": " + e.getValue());
        ok(!withPkg.isEmpty(), "the table has names with a package (" + withPkg.size() + ")");
        ok(AppPkg.of("تليجرام").equals("org.telegram.messenger"),
                "the recorded conflict holds: the phone opens Telegram with the hand table's package");
        ok(badResolve.isEmpty(), "every one of them resolves to its own package (" + badResolve.size() + " did not)");
        ok(withoutPkg.size() > 0, "and the names with no id yet are kept, not dropped (" + withoutPkg.size()
                + ", resolved on the phone by the app's own label)");

        // 2. EVERY SECTION THE TABLE HOLDS FOR AN APP IS REACHABLE THROUGH THAT APP'S PACKAGE
        int sections = 0, unreachable = 0;
        for (String pkg : pkgs.keySet()) {
            String family = m.familyOf(pkg);
            if (family.length() == 0) continue;
            for (int i = 0; i < m.all().size(); i++) {
                AppSections.Row r = m.all().get(i);
                if (!r.pkg.equals(family)) continue;
                sections++;
                if (m.row(pkg, r.section) == null) {
                    unreachable++;
                    System.out.println("  NO SECTION " + pkg + " / " + r.section);
                }
            }
        }
        ok(sections > 0, "the table has apps with sections rows (" + sections + " rows across the packages)");
        ok(unreachable == 0, "and every one is reachable through the app's own package (" + unreachable + " not)");

        // 3. THE NAMES MAIN NAMED, ONE BY ONE. «مش لاقيها» for any of these is the defect this test exists for.
        String[] named = {"يوتيوب ميت", "مسنجر", "ماسنجر", "انستا", "فيس", "واتس", "واتساب", "فودافون كاش",
            "تليجرام", "تويتر", "بلاي ستور", "يوتيوب", "انستجرام", "فيسبوك", "تيك توك"};
        for (int i = 0; i < named.length; i++) {
            // known to the registry OR to the app's own launcher list: «تويتر» and «بلاي ستور» live in AppIndex.KNOWN
            // and nowhere else, and the phone opens them - the registry is what is missing, not the app
            boolean known = KnownApps.exact(named[i]) || KnownApps.names(named[i])
                    || AppPkg.of(named[i]).length() > 0;
            String pkg = AppPkg.of(named[i]);
            ok(known, "«" + named[i] + "» is a name the app knows");
            ok(pkg.length() > 0 || withoutPkg.contains(named[i]),
                    "and it reaches a program, or a row waiting for one (" + (pkg.length() == 0 ? "no id yet" : pkg) + ")");
        }

        // 4. AND THE MIRROR AND THE PHONE AGREE ABOUT IT: the sentence he says opens the same program in both.
        // the two names that are in the launcher list and not in the registry are left out here on purpose: the
        // phone opens them and the mirror answers PHONE, because the mirror reads the registry. That disagreement is
        // recorded in PLAN.md, not hidden behind an assertion that pretends the two sides agree.
        String[] sentences = {"افتح يوتيوب ميت", "شغل يوتيوب ميت", "افتح مسنجر", "افتح انستا", "افتح فيس",
            "افتح واتس", "افتح تليجرام", "افتح يوتيوب", "افتح تيك توك"};
        ok(AppPkg.of("تويتر").length() > 0 && !KnownApps.exact("تويتر"),
                "the recorded disagreement holds: the phone opens «تويتر» and the registry does not have it");
        for (int i = 0; i < sentences.length; i++) {
            String[] out = new String[1];
            String got = ShippedPath.act(sentences[i], true, true, out);
            String name = sentences[i].replace("افتح ", "").replace("شغل ", "");
            String pkg = AppPkg.of(name);
            ok("OPEN".equals(got), "the mirror opens «" + sentences[i] + "» (" + got + ")");
            ok(pkg.length() > 0, "and the phone has a package for it (" + pkg + ")");
        }

        // 5. THE SEED'S WRONG PACKAGE IS CORRECTED IN THE RESOLVER, AND THE LIST OF CORRECTIONS IS COMPLETE
        // (main, 26 December: «طبقة تصحيح في الحلّال… سجّلهم كلهم في مكان واحد»). The check recomputes every
        // disagreement between the seed and the hand tables, so a correction can neither go missing nor go stale.
        ok(AppPkg.corrected("تليجرام", "com.telegram.messenger").equals("org.telegram.messenger"),
                "the seed's Telegram package is corrected in the resolver");
        ok(AppPkg.of("تليجرام").equals("org.telegram.messenger"), "and the resolver answers with the real one");
        ok(KnownApps.pkg("تليجرام").equals("org.telegram.messenger"),
                "and every reader of the registry gets the real one, not only this resolver");
        ok(AppPkg.corrected("واتساب", "com.whatsapp").equals("com.whatsapp"), "a correct row is left alone");
        // one row per name, not one per variant: the table repeats a name once per variant it generated
        Map<String, String> disagreements = new LinkedHashMap<String, String>();
        for (int i = 0; i < rows.size(); i++) {
            String pkg = rows.get(i)[0], name = rows.get(i)[1];
            if (pkg.length() == 0 || disagreements.containsKey(name)) continue;
            String hand = AppPkg.of(name);
            if (hand.length() == 0 || hand.startsWith("__") || sameApp(hand, pkg)) continue;
            disagreements.put(name, pkg + " vs " + hand);
        }
        for (Map.Entry<String, String> e : disagreements.entrySet()) {
            boolean listed = false;
            for (int k = 0; k < AppPkg.SEED_FIX.length; k++) {
                if (AppPkg.SEED_FIX[k][0].equals(e.getKey())) listed = true;
            }
            ok(listed, "the disagreement on «" + e.getKey() + "» (" + e.getValue() + ") is in AppPkg.SEED_FIX");
        }
        ok(disagreements.size() == AppPkg.SEED_FIX.length,
                "every disagreement between the seed and the hand tables is listed, and nothing else is ("
                + disagreements.size() + " found, " + AppPkg.SEED_FIX.length + " listed)");

        // 6. THE NINE NAMES THAT STAYED OUT OF THE TABLE (main, 26 December): «اتأكد إن التليفون بيفتحهم من قايمة
        // اللانشر — يعني «افتح تويتر» مايقولش «مش لاقيها»، يقول إما يفتحها أو يقول إنه مش عارفها بصراحة». A name the
        // launcher knows opens; a name no table knows is left to the phone's own label check, which is the phone's
        // answer and not a claim.
        String[] outside = {"تويتر", "بلاي ستور", "وي", "اتصالات", "فودافون", "طلبات", "شاهد", "انغامي", "كلوب هاوس"};
        int opened = 0;
        for (int i = 0; i < outside.length; i++) {
            String[] out = new String[1];
            String got = ShippedPath.act("افتح " + outside[i], true, true, out);
            boolean known = AppPkg.of(outside[i]).length() > 0;
            if (known) {
                ok("OPEN".equals(got), "«افتح " + outside[i] + "» opens in the mirror, as the phone opens it (" + got + ")");
                opened++;
            } else {
                ok("PHONE".equals(got), "«افتح " + outside[i] + "» is left to the phone's own label check (" + got + ")");
            }
        }
        ok(opened == 2, "two of the nine are names the launcher opens and the rest are the phone's answer ("
                + opened + " opened)");

        System.out.println("AppTableNamesTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
