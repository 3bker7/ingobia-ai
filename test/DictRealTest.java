import ai.ingobia.voice.Dict;

/** The real bundled table: parsed, counted, and every model row proven inert. */
public class DictRealTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    public static void main(String[] a) throws Exception {
        String path = a.length > 0 ? a[0] : "assets/appdict.tsv";
        byte[] raw = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path));
        Dict d = Dict.parse(new String(raw, "UTF-8"));

        eq("the real table has 272 data rows", "" + d.rows.size(), "272");
        eq("nothing is rejected", "" + d.rejected, "0");
        eq("label rows", "" + d.countKind(Dict.LABEL), "205");
        eq("deeplink rows", "" + d.countKind(Dict.DEEPLINK), "24");
        eq("hides_tree rows", "" + d.countKind(Dict.HIDES_TREE), "26");
        eq("oem_path rows", "" + d.countKind(Dict.OEM_PATH), "17");
        eq("documented", "" + d.countConfidence(Dict.DOCUMENTED), "6");
        eq("community", "" + d.countConfidence(Dict.COMMUNITY), "24");
        eq("model", "" + d.countConfidence(Dict.MODEL), "242");

        // the rule that matters: not one recalled row can open anything
        int modelCanOpen = 0, canOpen = 0, hints = 0;
        for (int i = 0; i < d.rows.size(); i++) {
            Dict.Row r = d.rows.get(i);
            if (r.isModel() && Dict.mayDriveAction(r)) modelCanOpen++;
            if (Dict.mayDriveAction(r)) canOpen++;
            if (Dict.mayHint(r)) hints++;
        }
        eq("no model row can open anything", "" + modelCanOpen, "0");
        System.out.println("     can open: " + canOpen + ", hint only: " + (hints - canOpen)
                + ", rows with a hint: " + d.rows.size() + " total");
        System.out.println("     " + d.describe());
        ok("some rows can open, so the table is not inert by accident", canOpen > 0);
        ok("and far fewer than the whole table", canOpen < d.rows.size() / 4);

        System.out.println("DictRealTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
