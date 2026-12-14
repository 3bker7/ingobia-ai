import ai.ingobia.voice.AppTerms;

/**
 * Row 17: the app's own words, and the two rules that stop them becoming guesses.
 *
 * <p>Before this, «اشنر» meant nothing to the parser and the model answered NOTE, VOLUME and CALL for the same
 * meaning. A term is now data: a word, the app it belongs to, and the action. Unknown means nothing, and a word
 * that means two things in two apps is ambiguous rather than picked.
 */
public class AppTermsTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    public static void main(String[] a) {
        ok("اشنر means share", AppTerms.SHARE.equals(AppTerms.meaning("اشنر", "")));
        ok("and it still means share inside Facebook, where he would use it", AppTerms.SHARE.equals(AppTerms.meaning("اشنر", "com.facebook.katana")));

        // the app wins over the general meaning
        ok("شير is a post inside Facebook", AppTerms.POST.equals(AppTerms.meaning("شير", "com.facebook.katana")));
        ok("and a plain share anywhere else", AppTerms.SHARE.equals(AppTerms.meaning("شير", "com.whatsapp")));
        ok("ارفع is a file to send in WhatsApp", AppTerms.SEND_FILE.equals(AppTerms.meaning("ارفع", "com.whatsapp")));
        ok("and an upload elsewhere", AppTerms.UPLOAD.equals(AppTerms.meaning("ارفع", "com.instagram.android")));

        // ambiguity is stated, not resolved
        ok("شير means two things depending on the app", AppTerms.ambiguous("شير"));
        ok("اشنر means one thing everywhere", !AppTerms.ambiguous("اشنر"));

        // an unknown word means nothing, and an empty or null is not a term
        ok("an unknown word means nothing", AppTerms.meaning("كلمني", "").length() == 0);
        ok("an empty term means nothing", AppTerms.meaning("", "").length() == 0);
        ok("a null term means nothing", AppTerms.meaning(null, null).length() == 0);
        ok("an unknown word is not ambiguous", !AppTerms.ambiguous("كلمني"));

        // the table is data and it is small on purpose
        ok("the table has rows", AppTerms.size() >= 8);

        System.out.println("AppTermsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
