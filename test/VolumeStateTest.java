import ai.ingobia.voice.StateAsk;
import ai.ingobia.voice.Utilities;
import ai.ingobia.voice.Volume;

/**
 * «الصوت واطي» is a statement about the level; «وطي الصوت» is a command.
 *
 * <p>The owner's correction, 19 December: the 17 December rule read a state word alone as a complaint and moved the volume
 * the other way. He said it plainly - «واحد بيقولك الصوت واطي مش بيقولك وطّيه» - so the statement is answered with the level
 * and then the offer to change it, and a command still acts at once.
 */
public final class VolumeStateTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok(Volume.stateOnly("الصوت واطي"), "«الصوت واطي» is a statement");
        ok(Volume.stateOnly("الصوت عالي"), "«الصوت عالي» is a statement");
        ok("".equals(Volume.id("الصوت واطي")), "a statement moves nothing");
        ok(StateAsk.volume("الصوت واطي"), "the statement is answered with the level");
        ok("أعلّيه؟".equals(Volume.offer("الصوت واطي")), "and ends with the offer to raise it");
        ok("أوطّيه؟".equals(Volume.offer("الصوت عالي")), "and the other way for «عالي»");

        ok(!Volume.stateOnly("وطي الصوت"), "«وطي الصوت» is a command");
        ok(Utilities.VOLUME_DOWN.equals(Volume.id("وطي الصوت")), "and it lowers the volume");
        ok(Utilities.VOLUME_UP.equals(Volume.id("علي الصوت")), "«علي الصوت» raises it");
        ok(!Volume.stateOnly("خلي الصوت واطي"), "«خلي الصوت واطي» asks for the state, so it acts");
        ok(!StateAsk.volume("وطي الصوت"), "a command is never turned into a question");
        ok(!Volume.stateOnly("الصوت كام"), "a question about the level is not a statement");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
