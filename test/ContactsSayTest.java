import ai.ingobia.voice.ContactsSay;
import java.util.ArrayList;
import java.util.List;

/**
 * His contacts, read out loud, with the limits main set on 21 December.
 *
 * <p>The count and the first three names; names only, never a number or an email; a question about one person is
 * answered with whether he is there and nobody else; an empty book or a refused permission is said plainly. The
 * danger is somebody sitting next to him, and the limit is the answer to it, not refusing the capability.
 */
public final class ContactsSayTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static List<String> names(String... n) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < n.length; i++) out.add(n[i]);
        return out;
    }

    public static void main(String[] a) {
        ok(ContactsSay.asks("وريني اسماء الناس اللي عندي"), "«وريني اسماء الناس اللي عندي» asks about the contacts");
        ok(ContactsSay.asks("قولي اسماء جهات الاتصال"), "and «قولي اسماء جهات الاتصال»");
        ok(ContactsSay.asks("في مين في جهات الاتصال؟"), "and «في مين في جهات الاتصال؟»");
        ok(!ContactsSay.asks("افتح واتساب"), "«افتح واتساب» does not");

        // the count and three names, never the list
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 143; i++) many.add("اسم" + i);
        String said143 = ContactsSay.list(many);
        ok(said143.contains("١٤٣"), "143 names are said as a count: " + said143);
        ok(said143.contains("اسم0") && said143.contains("اسم1") && said143.contains("اسم2"),
                "with the first three");
        ok(!said143.contains("اسم3"), "and not the fourth");
        String three = ContactsSay.list(names("محمود", "سارة", "بابا"));
        ok(three.contains("محمود") && three.contains("سارة") && three.contains("بابا"), "three names are read: " + three);
        String one = ContactsSay.list(names("محمود"));
        ok(one.contains("محمود") && one.contains("اسم"), "one name is read: " + one);
        ok(ContactsSay.EMPTY.equals(ContactsSay.list(names())), "an empty book says it is empty");
        ok(ContactsSay.EMPTY.equals(ContactsSay.list(null)), "and so does a missing one");

        // one person: whether he is there, and nothing about anybody else
        ok("أيوه، محمود عندك".equals(ContactsSay.found("محمود", true)), "a name he has is confirmed");
        ok("مفيش حد اسمه محمود عندك".equals(ContactsSay.found("محمود", false)), "and one he does not is said so");
        ok("محمود".equals(ContactsSay.about("فيه حد اسمه محمود؟")), "the name asked about is read");
        ok("".equals(ContactsSay.about("وريني اسماء الناس اللي عندي")), "and a question about the book has no name");

        // nothing but a name can come out of this: no number reaches the sentence
        String line = ContactsSay.list(names("محمود", "سارة", "بابا"));
        ok(!line.matches(".*[0-9٠-٩]{5,}.*"), "no number in the answer");

        System.out.println("ContactsSayTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
