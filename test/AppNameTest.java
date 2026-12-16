import ai.ingobia.voice.AppTable;
import ai.ingobia.voice.ProfileTarget;

/**
 * The apps he names, in the words he says them: Arabic, Latin, and the «لايت» versions.
 *
 * <p>Ahmed, 16 December: he has Facebook Lite and the app could not find it. These are the names that have to land
 * on a package, and the one phrase that is a place inside an app rather than a program.
 */
public final class AppNameTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void pkg(String said, String want) {
        String got = AppTable.pkgFor(said);
        ok("«" + said + "» -> " + want + " (got " + got + ")", want.equals(got));
    }

    public static void main(String[] a) {
        // --- the common apps, in Arabic
        pkg("واتساب", "com.whatsapp");
        pkg("واتس", "com.whatsapp");
        pkg("فيسبوك", "com.facebook.katana");
        pkg("انستجرام", "com.instagram.android");
        pkg("يوتيوب", "com.google.android.youtube");
        pkg("تليجرام", "org.telegram.messenger");
        pkg("تيك توك", "com.zhiliaoapp.musically");
        pkg("ماسنجر", "com.facebook.orca");

        // --- and the lite ones, which are the ones he actually has
        pkg("فيسبوك لايت", "com.facebook.lite");
        pkg("فيس لايت", "com.facebook.lite");
        pkg("facebook lite", "com.facebook.lite");

        // --- the same apps in Latin, and one that is not in the table at all
        pkg("facebook", "com.facebook.katana");
        pkg("whatsapp", "com.whatsapp");
        pkg("instagram", "com.instagram.android");
        ok("a name nobody knows gives nothing, not a guess", AppTable.pkgFor("برنامج غريب جدا").length() == 0);
        ok("an empty name gives nothing", AppTable.pkgFor("").length() == 0);
        ok("and nothing at all gives nothing", AppTable.pkgFor(null).length() == 0);

        // --- «الصفحة الشخصية» is a place inside an app, not an app
        ok("the profile is recognised", ProfileTarget.is("الصفحة الشخصية"));
        ok("the misheard shape is recognised too", ProfileTarget.is("السلامة الشخصية"));
        ok("«صفحتي» is the same thing", ProfileTarget.is("صفحتي"));
        ok("«حسابي» is the same thing", ProfileTarget.is("حسابي"));
        ok("and «البروفايل»", ProfileTarget.is("البروفايل"));
        ok("but a real app is not the profile", !ProfileTarget.is("فيسبوك لايت"));
        ok("and nothing is not the profile", !ProfileTarget.is(""));
        ok("the sentence says what it is instead of «مش لاقي برنامج»",
                ProfileTarget.sentence("الصفحة الشخصية").indexOf("مش برنامج") >= 0);
        ok("and it names what each app calls it", ProfileTarget.sentence("الصفحة الشخصية").indexOf("الملف الشخصي") >= 0);

        System.out.println("AppNameTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
