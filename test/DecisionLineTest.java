import ai.ingobia.voice.DecisionLine;

/**
 * The decision line, and the rule that makes it worth writing: an act must name what it used.
 */
public class DecisionLineTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        String line = DecisionLine.of("open_chat", new String[]{"kb:whatsapp#new_chat"},
                new String[]{"kb:whatsapp#search", "kb:whatsapp#menu"},
                new String[][]{{"kb:whatsapp#menu", "not_visible"}, {"kb:whatsapp#search", "role_only"}},
                DecisionLine.ACT);
        ok("the line has every field", line.indexOf("decision=") >= 0 && line.indexOf("used=") >= 0
                && line.indexOf("considered=") >= 0 && line.indexOf("rejected=") >= 0
                && line.indexOf("outcome=") >= 0);
        ok("it is one line", line.indexOf('\n') < 0);
        ok("the used entry is there", line.indexOf("kb:whatsapp#new_chat") >= 0);
        ok("the reasons are the closed codes", line.indexOf("not_visible") >= 0 && line.indexOf("role_only") >= 0);
        ok("no spaces inside the tokens", line.split(" ").length == 5);

        // the rule
        boolean threw = false;
        try {
            DecisionLine.of("send", new String[]{}, new String[]{"kb:chat#box"}, null, DecisionLine.ACT);
        } catch (IllegalStateException e) {
            threw = true;
        }
        ok("acting on nothing throws", threw);

        // being considered is not use
        threw = false;
        try {
            DecisionLine.of("send", null, new String[]{"kb:chat#box"}, null, DecisionLine.ACT);
        } catch (IllegalStateException e) {
            threw = true;
        }
        ok("considered alone does not satisfy the rule", threw);

        // the other outcomes may have nothing used, because they act on nothing
        ok("an ask with nothing used is allowed",
                DecisionLine.of("send", null, null, null, DecisionLine.ASK).indexOf("outcome=ask") >= 0);
        ok("a refusal with nothing used is allowed",
                DecisionLine.of("send", null, null, null, DecisionLine.REFUSE).indexOf("outcome=refuse") >= 0);
        ok("a note with nothing used is allowed",
                DecisionLine.of("guess", null, null, null, DecisionLine.NOTE).indexOf("outcome=note") >= 0);

        // an invented reason becomes "other" rather than a new code nobody agreed to
        String odd = DecisionLine.of("x", new String[]{"kb:a"}, null,
                new String[][]{{"kb:b", "because_i_said_so"}}, DecisionLine.ASK);
        ok("an unknown reason becomes other", odd.indexOf("kb:b:other") >= 0);

        // an outcome outside the set is refused
        boolean bad = false;
        try { DecisionLine.of("x", new String[]{"kb:a"}, null, null, "done"); }
        catch (IllegalArgumentException e) { bad = true; }
        ok("an outcome outside the closed set throws", bad);

        System.out.println("DecisionLineTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
