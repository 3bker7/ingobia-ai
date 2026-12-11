import ai.ingobia.voice.Typing;

import java.util.ArrayList;
import java.util.List;

/** The only place that types: a search step, the field the route names, and nothing else. */
public class TypingTest {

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

    static List<Typing.Field> screen(String... spec) {
        List<Typing.Field> out = new ArrayList<Typing.Field>();
        for (int i = 0; i + 2 < spec.length + 1 && i + 2 <= spec.length; i += 3) {
            out.add(new Typing.Field(spec[i], spec[i + 1], spec[i + 2]));
        }
        return out;
    }

    public static void main(String[] a) throws Exception {
        // ---- the named search field is typed into ----
        List<Typing.Field> route = screen(
                "com.facebook.katana:id/search_edit", "بحث", "EDIT",
                "com.facebook.katana:id/profile", "الملف الشخصي", "CLICK");
        Typing.Decision d = Typing.forSearch("SEARCH", route);
        ok("a search step may type", d.typing());
        eq("into the field the route names", d.field == null ? "" : d.field.id, "com.facebook.katana:id/search_edit");
        eq("and it says nothing when it will type", d.say, "");

        // ---- anything that is not a search may not type ----
        eq("a status step may not type", Typing.forSearch("STATUS", route).say, Typing.NOT_A_SEARCH);
        eq("a send step may not type", Typing.forSearch("SEND", route).say, Typing.NOT_A_SEARCH);
        eq("an open step may not type", Typing.forSearch("OPEN", route).say, Typing.NOT_A_SEARCH);
        ok("and none of them returns a field",
                !Typing.forSearch("STATUS", route).typing() && !Typing.forSearch("SEND", route).typing());

        // ---- a field whose purpose the route does not name is not typed into ----
        List<Typing.Field> unnamed = screen("com.x:id/edit", "اكتب رسالة", "EDIT");
        ok("a message box is not a search field", !Typing.forSearch("SEARCH", unnamed).typing());
        eq("and it says the field is unknown", Typing.forSearch("SEARCH", unnamed).say, Typing.NO_FIELD);
        List<Typing.Field> noId = screen("", "بحث", "EDIT");
        ok("a field the route cannot name again is refused", !Typing.forSearch("SEARCH", noId).typing());

        // ---- only a field can be typed into ----
        List<Typing.Field> button = screen("com.x:id/search_button", "بحث", "CLICK");
        ok("a search button is not a field", !Typing.forSearch("SEARCH", button).typing());

        // ---- and an empty route types nothing ----
        ok("no route types nothing", !Typing.forSearch("SEARCH", new ArrayList<Typing.Field>()).typing());
        ok("a null route types nothing", !Typing.forSearch("SEARCH", null).typing());

        eq("what he hears after typing", Typing.typedLine("أحمد"), "كتبت «أحمد» في البحث — دوس بحث");

        // ---- the guard is only real if the call site hands it the step's own verb ----
        String planRun = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("src/ai/ingobia/voice/PlanRun.java")), java.nio.charset.StandardCharsets.UTF_8);
        ok("the call site passes the step's verb, not a constant", planRun.indexOf("Typing.forSearch(stepVerb") >= 0);
        ok("and the constant never comes back", planRun.indexOf("Typing.forSearch(\"SEARCH\"") < 0);

        System.out.println("TypingTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
