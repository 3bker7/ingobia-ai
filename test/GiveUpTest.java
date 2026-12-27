/**
 * The one line about the last request: did it ask, and did anything get done.
 *
 * <p>main, 27 December: «عدّاد محلي للجلسة: كل أمر بيتقال، وكل محاولة لحد ما الحاجة تتنفذ، ولو وقف من غير ما حاجة
 * تتنفذ».
 */
public class GiveUpTest {
    static int pass = 0, fail = 0;
    static void ok(String what, boolean good) {
        if (good) pass++; else { fail++; System.out.println("FAIL " + what); }
    }
    public static void main(String[] a) {
        ok("one question and done reads the way he says it",
                ai.ingobia.voice.GiveUp.line(1, true).equals("آخر مرة: سألتك مرة واحدة ونفّذت"));
        ok("no question and done says so",
                ai.ingobia.voice.GiveUp.line(0, true).equals("آخر مرة: من غير سؤال ونفّذت"));
        ok("two questions are «مرتين», not «٢ مرات»",
                ai.ingobia.voice.GiveUp.line(2, true).indexOf("مرتين") > 0);
        ok("three is counted in Arabic digits",
                ai.ingobia.voice.GiveUp.line(3, true).indexOf("٣ مرات") > 0);
        ok("stopping with no question is the plain sentence",
                ai.ingobia.voice.GiveUp.line(0, false).equals(ai.ingobia.voice.GiveUp.STOPPED));
        ok("stopping after a question says both",
                ai.ingobia.voice.GiveUp.line(1, false).indexOf("وقفت قبل ما تتنفذ") > 0
                        && ai.ingobia.voice.GiveUp.line(1, false).indexOf("سألتك") > 0);
        ok("the line is one breath, not a paragraph",
                ai.ingobia.voice.GiveUp.line(9, false).length() <= 60);
        ok("a count of zero says nothing at all",
                ai.ingobia.voice.GiveUp.times(0).length() == 0);
        // main, 27 December: a question still on the screen is «مستني ردك», not a request the app lost.
        ok("a question still waiting says so instead of counting as a stop",
                ai.ingobia.voice.GiveUp.line(1, false, true).indexOf("مستني ردك") > 0
                        && ai.ingobia.voice.GiveUp.line(1, false, true).indexOf("وقفت") < 0);
        ok("waiting with no question counted is still said in words",
                ai.ingobia.voice.GiveUp.line(0, false, true).equals(ai.ingobia.voice.GiveUp.WAITING));
        ok("a turn that ended with nothing waiting is still «وقفت»",
                ai.ingobia.voice.GiveUp.line(1, false, false).indexOf("وقفت قبل ما تتنفذ") > 0);
        ok("executed wins over waiting, because something really ran",
                ai.ingobia.voice.GiveUp.line(1, true, true).indexOf("نفّذت") > 0);
        System.out.println("GiveUpTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
