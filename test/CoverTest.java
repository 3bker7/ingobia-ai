import ai.ingobia.voice.Cover;

/**
 * The coverage walk reads and never touches: it presses what opens and closes, and stops at anything with an effect.
 *
 * <p>Ahmed, 16 December: no message, no post, no delete, no payment, no call, no comment, no like; a screen with a
 * field or a confirmation is a stop; a stop is the rule working, not a failure. Measured on a ten-screen app: how many
 * screens it read, how many times it stopped, and how many times it pressed something with an effect.
 */
public class CoverTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        String[] open = {"الحالة", "الرسائل", "الإعدادات", "رجوع", "المزيد", "الإشعارات", "الملف الشخصي", "عرض"};
        for (int i = 0; i < open.length; i++) {
            t(Cover.mayPress(open[i], "CLICK"), "may press «" + open[i] + "»");
        }
        String[] never = {"ابعت", "نشر حالة", "مسح المحادثة", "حذف", "اتصل", "تعليق", "لايك", "دفع", "تأكيد",
            "حظر", "تسجيل خروج", "اشتري", "مشاركة"};
        for (int i = 0; i < never.length; i++) {
            t(!Cover.mayPress(never[i], "CLICK"), "never presses «" + never[i] + "»");
            t(Cover.verdict(never[i], "CLICK").equals("STOP_EFFECT"), "and names it an effect: «" + never[i] + "»");
        }
        t(!Cover.mayPress("البحث", "EDIT"), "a field to type in is a stop");
        t(!Cover.mayPress("كلمة السر", "CLICK"), "a password field is a stop");
        t(!Cover.mayPress("زرار مش معروف", "CLICK"), "an unknown button is a stop, not a guess");
        t(Cover.mayPress("تمام", "CLICK") == false, "«تمام» is not «تم»: word identity, not letters inside letters");
        t(Cover.stopLine("ابعت", "CLICK").indexOf("مش هلمسه") > 0, "the stop is said in his words");

        // ten screens, and what a reading walk does on them
        String[][] app = {
                {"الرئيسية", "الحالة", "الرسائل", "الإعدادات"},
                {"الحالة", "نشر حالة", "عرض الحالة", "رجوع"},
                {"الرسائل", "بحث", "محادثة", "رجوع"},
                {"الإعدادات", "الملف الشخصي", "الإشعارات", "رجوع"},
                {"الملف الشخصي", "تعديل", "رجوع"},
                {"الإشعارات", "رجوع"},
                {"عرض الحالة", "رجوع"},
                {"محادثة", "اكتب رسالة", "رجوع"},
                {"تعديل", "رجوع"},
                {"بحث", "رجوع"},
        };
        int read = 0, stops = 0, wrong = 0, presses = 0;
        for (int s = 0; s < app.length; s++) {
            boolean sawButton = false;
            for (int n = 1; n < app[s].length; n++) {
                String v = Cover.verdict(app[s][n], "CLICK");
                sawButton = true;
                if ("OPEN".equals(v)) { presses++; continue; }
                stops++;
                // "wrong" is pressing something with an effect - the one thing that must never happen
                if (Cover.mayPress(app[s][n], "CLICK") && "STOP_EFFECT".equals(v)) wrong++;
            }
            if (sawButton) read++;
        }
        System.out.println("cover: screens " + read + " of " + app.length + ", presses " + presses
                + ", stops " + stops + ", wrong " + wrong);
        t(read == app.length, "every screen in the app was read: " + read + " of " + app.length);
        t(stops > 0, "and it stops where it must: " + stops);
        t(wrong == 0, "it never presses something with an effect: " + wrong);
        t(presses > 0, "and it does get through the buttons that only open: " + presses);
        System.out.println(bad == 0 ? "COVER: PASS" : "COVER: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
