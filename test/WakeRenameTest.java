import ai.ingobia.voice.WakeRename;

/**
 * «ناديني كذا»: the name he says out loud, the sentence said back once, and the shapes that are not a rename.
 *
 * <p>main, 26 December: the wake name is his, said in his own voice, saved on the phone like the kinship answer, and
 * the app's own name stays a way in forever.
 */
public class WakeRenameTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        // 1. the shapes he can say
        t(WakeRename.parse("ناديني سامي").equals("سامي"), "«ناديني سامي» gives the name سامي");
        t(WakeRename.parse("نادوني سامي").equals("سامي"), "«نادوني» is the same request");
        t(WakeRename.parse("خلي اسمك سامي").equals("سامي"), "«خلي اسمك سامي» is the same request");
        t(WakeRename.parse("غير اسمك لـسامي").equals("سامي"), "«غير اسمك لـسامي» gives the name, not the «لـ»");
        t(WakeRename.parse("اسمك سامي").equals("سامي"), "«اسمك سامي» is the same request");

        // 2. what is not a rename
        t(WakeRename.parse("افتح واتساب").equals(""), "an ordinary command is not a rename");
        t(WakeRename.parse("ناديني").equals(""), "«ناديني» alone has no name in it");
        t(WakeRename.parse("").equals(""), "nothing is not a rename");
        t(WakeRename.parse("ناديني في").equals(""), "a function word is not a name");

        // 3. what he hears: the name once, and only once
        t(WakeRename.said("سامي").equals("من هنا ورايح ناديني سامي"),
                "the sentence says the name back once - got «" + WakeRename.said("سامي") + "»");
        t(!WakeRename.said("سامي").contains("إنجوبيا"), "and it does not confuse him with the old name");
        t(WakeRename.failed().contains("مش قادر"), "a failure says it did not save, and where else to set it");

        // 4. the app's own name stays a way in (the list is what the listener matches, not what the store holds)
        t(ai.ingobia.voice.WakeName.variants("سامي").contains("انجوبيا"),
                "the app's own name is still one of the shapes the listener answers to");

        System.out.println(bad == 0 ? "PASS WakeRenameTest" : "FAIL WakeRenameTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
