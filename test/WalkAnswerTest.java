import ai.ingobia.voice.Deep;
import java.util.ArrayList;
import java.util.List;

/** A walk answers with what the pages said, and the path stays there to be checked. */
public final class WalkAnswerTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        List<String> path = new ArrayList<String>();
        path.add("ذكاء اصطناعي");
        path.add("ذكاء عام اصطناعي");
        List<Deep.Claim> claims = new ArrayList<Deep.Claim>();
        claims.add(new Deep.Claim("الذكاء الاصطناعي هو فرع من علوم الحاسب.", "ذكاء اصطناعي"));

        String with = Deep.walked(path, 2, claims);
        ok("the sentence the pages said is in the answer: " + with, with.contains("فرع من علوم الحاسب"));
        ok("with its page as the source", with.contains("المصدر") && with.contains("ذكاء اصطناعي"));
        ok("and the count of pages comes first: " + with, with.startsWith("قريت صفحتين"));
        ok("and the path is still there to check", with.contains("الطريق") && with.contains("ذكاء عام اصطناعي"));

        String without = Deep.walked(path, 2, new ArrayList<Deep.Claim>());
        ok("no sentences is said plainly, not dressed up: " + without, without.contains("مالقيتش فيهم حاجة"));
        ok("and the path is still shown", without.contains("الطريق"));

        String none = Deep.walked(new ArrayList<String>(), 0, new ArrayList<Deep.Claim>());
        ok("nothing at all still says nothing was read", none.contains("مالقيتش فيهم حاجة")
                && none.startsWith("قريت ولا صفحة"));
        ok("a null claims list does not crash", Deep.walked(path, 1, null).contains("مالقيتش"));

        System.out.println("WalkAnswerTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
