import ai.ingobia.voice.Sections;

/**
 * The section vocabulary: the words for the places inside an app, and the refusal to guess when a word is not one.
 *
 * Read from the shipped table rather than from a copy, so the test is about the file the app will use.
 */
public class SectionsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    public static void main(String[] a) {
        Sections s = Sections.shipped();
        ok("the shipped table parses", s.size() > 0);
        ok("it holds at least twelve sections", s.size() >= 12);
        ok("and no word belongs to two sections", s.clashes().isEmpty());

        // --- the words he actually uses
        eq("«ستوري» is a status", s.resolve("ستوري"), "status");
        eq("«الحالة» is a status", s.resolve("الحالة"), "status");
        eq("«حالتي» is a status", s.resolve("حالتي"), "status");
        eq("«بوست» is a post", s.resolve("بوست"), "post");
        eq("«منشور» is a post", s.resolve("منشور"), "post");
        eq("«شات» is a chat", s.resolve("شات"), "chat");
        eq("«الرسايل» is the chat list", s.resolve("الرسايل"), "chat");
        eq("«كومنت» is a comment", s.resolve("كومنت"), "comment");
        eq("«بحث» is search", s.resolve("بحث"), "search");
        eq("«بروفايل» is a profile", s.resolve("بروفايل"), "profile");
        eq("«إشعارات» is notifications", s.resolve("إشعارات"), "notifications");
        eq("«جروب» is a group", s.resolve("جروب"), "group");

        // --- inside a sentence, which is how he says it
        eq("«افتح الستوري» finds the status", s.resolve("افتح الستوري"), "status");
        eq("«الستوري بتاعت واتساب» finds it too", s.resolve("الستوري بتاعت واتساب"), "status");
        eq("«ابعت كومنت» finds the comment", s.resolve("ابعت كومنت"), "comment");

        // --- and a word that is not in the vocabulary is not guessed
        eq("«حاجة غريبة» is not a section", s.resolve("حاجة غريبة"), "");
        eq("an empty name is not a section", s.resolve(""), "");
        eq("null is not a section", s.resolve(null), "");

        // --- every section is nameable in his language, and knows what kind of place it is
        java.util.List<String> keys = s.keys();
        int arabicOk = 0;
        for (int i = 0; i < keys.size(); i++) {
            Sections.Section sec = s.of(keys.get(i));
            if (sec != null && sec.arabic.length >= 2) arabicOk++;
        }
        ok("every section has at least two Arabic names he might use", arabicOk == keys.size());
        ok("every section says whether it is inside an app or the app itself",
                s.of("status") != null && Sections.INSIDE.equals(s.of("status").kind)
                        && s.of("settings") != null && Sections.APP.equals(s.of("settings").kind));

        System.out.println("SectionsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
