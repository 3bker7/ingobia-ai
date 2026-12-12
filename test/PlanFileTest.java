import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * PLAN.md is the one place he can look at, so its shape is checked like code.
 *
 * Every row carries four things: its state, why it exists, what it produced, and where the detail lives. A row
 * may only say خلص when its report names a commit, and no row may say خلص with an empty result. That is the same
 * rule the CI enforces from the commit side; this is the file side of it.
 */
public class PlanFileTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String latin(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
            else b.append(c);
        }
        return b.toString();
    }

    static final class Row {
        int num;
        String title = "";
        String state = "", why = "", result = "", report = "", evidence = "";
    }

    static List<Row> rows(String text) {
        List<Row> out = new ArrayList<Row>();
        String[] lines = text.split("\n");
        Row cur = null;
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i].trim();
            if (l.startsWith("### ")) {
                String head = latin(l.substring(4)).trim();
                int at = head.indexOf(')');
                if (at > 0) {
                    cur = new Row();
                    try { cur.num = Integer.parseInt(head.substring(0, at).trim()); } catch (Throwable t) { cur = null; }
                    if (cur != null) {
                        cur.title = head.substring(at + 1).trim();
                        out.add(cur);
                    }
                    continue;
                }
            }
            if (cur == null) continue;
            if (l.startsWith("**الحالة:**")) cur.state = value(l);
            else if (l.startsWith("**السبب:**")) cur.why = value(l);
            else if (l.startsWith("**النتيجة:**")) cur.result = value(l);
            else if (l.startsWith("**التقرير:**")) cur.report = value(l);
            else if (l.startsWith("**الدليل:**")) cur.evidence = value(l);
        }
        return out;
    }

    /** What is written after the bold label: `**الحالة:** خلص` gives خلص, without the stars. */
    static String value(String line) {
        String v = line.substring(line.indexOf(':') + 1);
        while (v.length() > 0 && (v.charAt(0) == '*' || v.charAt(0) == ' ' || v.charAt(0) == '\t')) {
            v = v.substring(1);
        }
        return v.trim();
    }

    static boolean namesACommit(String s) {
        for (int i = 0; i + 7 <= s.length(); i++) {
            int j = i;
            while (j < s.length() && "0123456789abcdef".indexOf(Character.toLowerCase(s.charAt(j))) >= 0) j++;
            if (j - i >= 7 && j - i <= 40) {
                boolean left = i == 0 || !Character.isLetterOrDigit(s.charAt(i - 1));
                boolean right = j >= s.length() || !Character.isLetterOrDigit(s.charAt(j));
                if (left && right) return true;
            }
            i = Math.max(i, j - 1);
        }
        return false;
    }

    static int distinct(List<Row> rows) {
        java.util.Set<Integer> seen = new java.util.HashSet<Integer>();
        for (int i = 0; i < rows.size(); i++) seen.add(Integer.valueOf(rows.get(i).num));
        return seen.size();
    }

    public static void main(String[] a) {
        String text = "";
        try {
            text = new String(Files.readAllBytes(new File(root(), "PLAN.md").toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) { }
        ok("PLAN.md exists at the root", text.length() > 0);

        String script = "";
        try {
            script = new String(Files.readAllBytes(new File(root(), "test/run.sh").toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) { }
        List<Row> rows = rows(text);
        ok("it has at least 30 rows", rows.size() >= 30);
        int done = 0;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            String at = "row " + r.num;
            ok(at + " has a state", r.state.length() > 0);
            ok(at + " has a state from the four",
                    "خلص".equals(r.state) || "شغال".equals(r.state)
                            || "الجاي".equals(r.state) || "بعدين".equals(r.state));
            ok(at + " says why it exists", r.why.length() > 0);
            ok(at + " says what it produced, or what is still missing", r.result.length() > 0);
            ok(at + " says where the detail lives", r.report.length() > 0);
            // every row that says خلص names what kind of proof it has, and a named test is checked to be real
            if ("خلص".equals(r.state)) {
                ok(at + " names its kind of evidence", r.evidence.length() > 0);
                String kind = r.evidence.split(" ")[0].trim();
                ok(at + " uses one of the five kinds of evidence",
                        "اختبار".equals(kind) || "تشغيل".equals(kind) || "قياس".equals(kind)
                                || "نشر".equals(kind) || "مستند".equals(kind));
                if ("اختبار".equals(kind)) {
                    java.util.List<String> named = new java.util.ArrayList<String>();
                    java.util.regex.Matcher m = java.util.regex.Pattern
                            .compile("test/[A-Za-z0-9_]+\\.java").matcher(r.evidence);
                    while (m.find()) named.add(m.group());
                    ok(at + " names a test file when its evidence is a test", named.size() > 0);
                    for (int t = 0; t < named.size(); t++) {
                        String path = named.get(t);
                        ok(at + " names a test that exists: " + path, new File(root(), path).exists());
                        String name = path.substring("test/".length(), path.length() - ".java".length());
                        ok(at + " names a test the suite runs: " + name, script.indexOf("run " + name + " ") > 0);
                    }
                }
            }
            if ("خلص".equals(r.state)) {
                done++;
                ok(at + " is done only with a commit named in its report", namesACommit(r.report));
                ok(at + " is done only with a result that is not empty", r.result.length() > 10);
            }
        }
        ok("some rows are already done", done > 0);

        int max = 0;
        for (int i = 0; i < rows.size(); i++) max = Math.max(max, rows.get(i).num);
        ok("the rows are numbered up to at least 30", max >= 30);
        ok("no row appears twice", distinct(rows) == rows.size());

        System.out.println("PlanFileTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
