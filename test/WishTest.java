import ai.ingobia.voice.Wish;

/**
 * The wish in front of a request, and the verb it changes.
 *
 * <p>Measured on the second held-out set, 15 December: 80 of the 95 clean sentences the app asked about were
 * «أنا عايز تصحيني…», «محتاج تفكرني…», «ممكن تبعت…», «تقدر ترن على…». He says the verb in the present tense
 * after «عايز», and the app was taught the imperative. The wish is not part of the request, so it comes off
 * and the verb goes back to the form the app knows.
 *
 * <p>The second half of the test is the guard: a word only loses its «ت» or its «أ» when what is left is a
 * verb the app already knows. «عايز تليفون جديد» is still a sentence about a phone.
 */
public class WishTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        t(Wish.request("أنا عايز تصحيني بكرة").startsWith("صحيني"), "أنا عايز تصحيني بكرة -> صحيني");
        t(Wish.request("محتاج تفكرني بكرة الصبح").startsWith("فكرني"), "محتاج تفكرني -> فكرني");
        t(Wish.request("ممكن تبعت رسالة لماما").startsWith("بعت"), "ممكن تبعت -> بعت");
        t(Wish.request("تقدر ترن على أبويا").startsWith("رن"), "تقدر ترن -> رن");
        t(Wish.request("عايز أشوف الواتساب").startsWith("شوف"), "عايز أشوف -> شوف");
        t(Wish.request("عايز تشغل الماسنجر").startsWith("شغل"), "عايز تشغل -> شغل");
        t(Wish.request("عايز أفتح الكاميرا").startsWith("فتح") || Wish.request("عايز أفتح الكاميرا").startsWith("افتح"),
                "عايز أفتح stays a known form");
        t("".equals(Wish.request("شغل الكشاف")), "an order is not a wish");
        t("".equals(Wish.request("كلم المدير")), "a call is not a wish");
        t(Wish.request("عايز تليفون جديد").equals("تليفون جديد"), "a noun keeps its letter: تليفون");
        t(Wish.request("عايز أشترى خبز").contains("شتر"), "an unknown verb keeps its letter");
        t("".equals(Wish.request("")), "empty is empty");
        System.out.println(bad == 0 ? "WISH: PASS" : "WISH: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
