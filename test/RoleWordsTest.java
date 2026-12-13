import ai.ingobia.voice.RoleWords;

/** A job word is not an app name: «المتصفح» must be whoever handles a web page on this phone. */
public class RoleWordsTest {
    static int pass = 0, fail = 0;
    static void ok(String what, boolean b) { if (b) { pass++; return; } fail++; System.out.println("FAIL " + what); }

    public static void main(String[] args) {
        ok("المتصفح is the browser job", RoleWords.role("المتصفح") == RoleWords.BROWSER);
        ok("افتح المتصفح too", RoleWords.role("افتح المتصفح") == RoleWords.BROWSER);
        ok("براوزر", RoleWords.role("براوزر") == RoleWords.BROWSER);
        ok("انترنت", RoleWords.role("انترنت") == RoleWords.BROWSER);
        ok("الملفات is the files job", RoleWords.role("الملفات") == RoleWords.FILES);
        ok("ملفاتي", RoleWords.role("ملفاتي") == RoleWords.FILES);
        ok("مدير الملفات", RoleWords.role("مدير الملفات") == RoleWords.FILES);
        ok("a real app name is not a job", RoleWords.role("فيس بوك") == RoleWords.NONE);
        ok("يوتيوب is not a job", RoleWords.role("يوتيوب") == RoleWords.NONE);
        ok("an empty phrase is nothing", RoleWords.role("") == RoleWords.NONE);
        System.out.println("RoleWordsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
