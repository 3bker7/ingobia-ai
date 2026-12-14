import ai.ingobia.voice.PostWalk;
import ai.ingobia.voice.RoutePlan;
import ai.ingobia.voice.RouteState;
import ai.ingobia.voice.Template;

/**
 * The posting walk: it may not claim a step it has not seen, and it may not publish for him.
 */
public class PostWalkTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    public static void main(String[] a) {
        Template t = PostWalk.facebook();
        ok("the walk exists", t != null);
        ok("it is two steps: open the box, put the words in", t.size() == 2);
        ok("the second step is not a publish button",
                !t.step(1).label().contains("نشر"));
        ok("it names Facebook's own package", PostWalk.FACEBOOK.equals("com.facebook.katana"));

        // nothing is a route until a screen the phone read confirms it
        ok("before any walk it is a proposal", t.state() == RouteState.PROPOSED);
        ok("and there is no plan to run", t.plan() == null);
        ok("it may not act on his behalf", !t.mayAct(true));
        ok("an empty evidence line is not a confirmation", !t.confirmed(0, "  "));
        ok("the second step cannot be confirmed before the first", !t.confirmed(1, "شفت الخانة"));
        ok("the first step is confirmed by what the phone saw", t.confirmed(0, "شفت «في بالك حاجة؟»"));
        ok("still not whole with one step left", t.plan() == null);
        ok("and still cannot act", !t.mayAct(true));
        ok("the second step lands", t.confirmed(1, "شفت خانة الكتابة"));
        ok("now it is whole", t.whole());
        RoutePlan p = t.plan();
        ok("and it has a plan", p != null);
        ok("with two steps", p != null && p.steps.size() == 2);
        ok("still needing his press to act", !t.mayAct(false) && t.mayAct(true));

        // one step the phone could not find throws the whole walk away
        Template bad = PostWalk.facebook();
        bad.confirmed(0, "شفت الخانة");
        bad.failed(1, "مفيش خانة كتابة في الشاشة");
        ok("a step that failed throws the walk away", bad.discarded());
        ok("and it never becomes a plan", bad.plan() == null);
        ok("even with his press", !bad.mayAct(true));

        // his words, unchanged, and nothing invented when he said none
        ok("the words are carried", PostWalk.words("انشر بوست ع الفيسبوك النهاردة الجو حلو").equals("النهاردة الجو حلو"));
        ok("no words, no box filling", PostWalk.words("انشر بوست ع الفيسبوك").length() == 0);

        System.out.println("PostWalkTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
