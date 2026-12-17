import ai.ingobia.voice.AskWhen;

/**
 * The narrow ask rule: a request that certainly names no thing is asked about, and a command is never turned into
 * a question - the classifier decides first, and this rule only speaks where the answer rests on one word.
 */
public final class AskWhenTest {

    static int pass = 0, fail = 0;

    static void yes(String said) {
        if (AskWhen.sure(said)) { pass++; return; }
        fail++;
        System.out.println("FAIL should ask: «" + said + "»");
    }

    static void no(String said) {
        if (!AskWhen.sure(said)) { pass++; return; }
        fail++;
        System.out.println("FAIL should not ask: «" + said + "»");
    }

    public static void main(String[] a) {
        // the held-out «ask» sentences this rule is sure about
        yes("ابحث عن"); yes("احسب لي"); yes("افتح البرنامج"); yes("افتح برنامج"); yes("افتح حاجة");
        yes("اكتب حاجة"); yes("بعت رسالة"); yes("حط مؤقت"); yes("دور على حاجة"); yes("رن على حد");
        yes("سجل حاجة"); yes("شغل التطبيق"); yes("شغل حاجة"); yes("فكرني في معاد"); yes("كلم حد");
        yes("نبهني في ميعاد");

        // commands and ordinary sentences: never a question
        no("افتح يوتيوب"); no("كلم محمود"); no("ابعت رسالة لمحمود"); no("احسب ٢٥ في ٤"); no("شغل قرآن");
        no("فكرني بعد ساعة"); no("نبهني ٧ الصبح"); no("حط مؤقت ١٠ دقايق"); no("اكتب ملاحظة اشتري فول");
        no("ايه أحسن موبايل في السعر ده"); no("الستوري بتاعت الواتساب"); no("افتح الواتساب وابعت لمحمود");
        no("اضرب"); no("وريني"); no("حط"); no("");

        System.out.println("AskWhenTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
