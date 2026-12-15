import ai.ingobia.voice.Cannot;

/**
 * The requests the phone cannot carry out, and the ones that only look like them.
 *
 * <p>Ahmed's rule, 15 December: a wrong action is worse than a question. «شغل الغسالة» opened an app called
 * «الغسالة» and «ابعت فلوس لصاحبي» started a message, on the second held-out set. The answer is to say the
 * phone cannot do it, in his words.
 *
 * <p>The other half of the test matters as much: «اشتري الخبز» is a note to write, «شغل الكشاف» is a torch,
 * and «افتح التلاجة» is still not an app. A rule that refuses too much is the same failure as one that
 * refuses too little.
 */
public class CannotTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        String[] cannot = {"شغل الغسالة", "شغل التلاجة", "شغل التكييف", "اقفل التلفزيون", "شغل المكنسة",
                "افتح الفرن", "طفي السخان", "شغل المروحة", "ابعت فلوس لصاحبي", "ابعت فلوس لالناس",
                "حول مبلغ لحد", "ابعت مبلغ لابويا"};
        for (int i = 0; i < cannot.length; i++) t(Cannot.is(cannot[i]), "cannot: «" + cannot[i] + "»");

        String[] can = {"اشتري الخبز", "اكتب ملاحظة اشتري فاكهة", "شغل الكشاف", "افتح الواتساب",
                "كلم المدير", "شوف التلفزيون", "التلاجة", "فكرني بكرة الصبح", "ابعت رسالة لطارق",
                "شغل الاغاني", "افتح الكاميرا"};
        for (int i = 0; i < can.length; i++) t(!Cannot.is(can[i]), "not cannot: «" + can[i] + "»");

        System.out.println(bad == 0 ? "CANNOT: PASS" : "CANNOT: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
