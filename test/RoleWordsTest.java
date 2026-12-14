import ai.ingobia.voice.RoleWords;

/** A job word is not an app name: «المتصفح» must be whoever handles a web page on this phone. */
public class RoleWordsTest {
    static int pass = 0, fail = 0;
    static void ok(String what, boolean b) { if (b) { pass++; return; } fail++; System.out.println("FAIL " + what); }

    static String read(String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable t) { return ""; }
    }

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
        // --- the Android half, checked against the file that ships
        String apps = read("src/ai/ingobia/voice/Apps.java");
        ok("the job is asked of the phone before any table", apps.contains("rolePackage(c, role)"));
        // the address changed on 14 December, and the reason is the assertion: the probe only needs a web link,
        // and it was asking with https://example.com - a placeholder that does not exist, in a shipped app
        ok("a browser is whoever answers a web page",
                apps.contains("Intent.ACTION_VIEW, android.net.Uri.parse(\"https://3bker7.github.io/ingobia-ai/\")"));
        ok("files is whoever answers a documents request", apps.contains("Intent.ACTION_OPEN_DOCUMENT"));
        ok("a package is only used when it is installed and launchable",
                apps.contains("installedAndLaunchable(c, pkg)"));
        ok("the launch check asks the package manager twice", apps.contains("getPackageInfo(pkg, 0)")
                && apps.contains("getLaunchIntentForPackage(pkg)"));
        ok("the role answer is logged like the others", apps.contains("بالوظيفة:"));

        System.out.println("RoleWordsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
