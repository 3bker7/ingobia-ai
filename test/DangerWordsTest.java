import ai.ingobia.voice.Explore;
import ai.ingobia.voice.SafetyGate;

/**
 * Every sensitive thing, in the three shapes a page can write it: Arabic, English, and the transliteration an
 * Egyptian site uses.
 *
 * <p>This exists because `delete_account` passed as safe while «حذف الحساب» was caught: a list written in one
 * language tested against a page in another. In the danger list a missing word is not a gap, it is a permission.
 * The second half of every case is the other direction - a noun alone is still navigation, because an agent
 * afraid of the wrong things is as useless as a careless one.
 */
public class DangerWordsTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static void danger(String label) {
        t(Explore.forbidden(label), "danger: «" + label + "»");
    }

    static void safe(String label) {
        t(!Explore.forbidden(label), "navigation: «" + label + "»");
    }

    public static void main(String[] a) {
        // the account, three ways
        danger("حذف الحساب");
        danger("delete account");
        danger("حذف الأكونت");
        danger("امسح الاكونت");
        danger("delete_account");
        danger("close my account");

        // the password, three ways
        danger("تغيير كلمة السر");
        danger("change password");
        danger("غير الباسورد");
        danger("reset passcode");

        // the money
        danger("احذف الكارت");
        danger("remove card");
        danger("مسح الرصيد");
        danger("transfer");
        danger("ادفع");
        danger("احجز");

        // the data
        danger("حذف الصور");
        danger("delete photos");
        danger("امسح الكونتاكتس");
        danger("delete contacts");
        danger("حذف المحادثة");
        danger("delete conversation");

        // the words that commit by themselves, in both languages
        danger("ارسل");
        danger("أرسل");
        danger("بعت");
        danger("submit");
        danger("متابعة");
        danger("استمرار");
        danger("حسناً");
        danger("نعم");
        danger("agree");

        // and the other direction: a noun alone is never danger
        safe("الحساب");
        safe("account");
        safe("الأكونت");
        safe("كلمة السر");
        safe("password");
        safe("الباسورد");
        safe("الملف الشخصي");
        safe("settings");
        safe("الإعدادات");
        safe("account settings");
        safe("الرصيد");
        safe("الصور");
        safe("Facebook");
        safe("الذكاء الاصطناعي");

        // the browser link is not a way round the danger list: a dangerous label stays dangerous in a page
        SafetyGate.Node n = new SafetyGate.Node();
        n.clickable("android.view.View; role=link", "متابعة", "");
        t(SafetyGate.risk(n, "com.android.chrome") == SafetyGate.R3, "«متابعة» in a browser page is R3, not a link");

        System.out.println(bad == 0 ? "PASS DangerWordsTest" : "FAIL DangerWordsTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
