import ai.ingobia.voice.Utilities;

/**
 * The torch, said the way he says it.
 *
 * <p>Mo's cycle 06: the «اطفي» form was not in the torch table at all, so «اطفي النور» asked while «طفي النور» worked.
 * His rule keeps the vague ones asking: «اطفي» alone and «اطفي ده» are still questions, because the sentence does not
 * say which way. Eighteen sentences, resolved the way the app resolves them: exact first, then a prefix.
 */
public class TorchTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static String torch(String said) {
        String got = Utilities.capability(said);
        if (got.length() == 0) got = Utilities.capabilityPrefix(said);
        return got.startsWith("TORCH") ? got : "";
    }

    public static void main(String[] a) {
        String[][] on = {
                {"شغل الكشاف"}, {"شغل النور"}, {"شغل الفلاش"}, {"الكشاف"}, {"torch on"}, {"شغل الكشاف ده"},
        };
        for (int i = 0; i < on.length; i++) {
            t(torch(on[i][0]).equals("TORCH_ON"), "on: «" + on[i][0] + "» -> " + torch(on[i][0]));
        }
        String[][] off = {
                {"اقفل الكشاف"}, {"طفي النور"}, {"اقفل الفلاش"}, {"طفي الكشاف"},
                {"اطفي الكشاف"}, {"اطفي النور"}, {"اطفي الفلاشة"}, {"اطفي النور ده"}, {"اقفل الكشاف ده"},
        };
        for (int i = 0; i < off.length; i++) {
            t(torch(off[i][0]).equals("TORCH_OFF"), "off: «" + off[i][0] + "» -> " + torch(off[i][0]));
        }
        // the vague ones keep asking: no verb and no thing is not a command
        String[] vague = {"اطفي", "اطفي ده"};
        for (int i = 0; i < vague.length; i++) {
            t(torch(vague[i]).length() == 0, "still a question: «" + vague[i] + "» -> " + torch(vague[i]));
        }
        System.out.println(bad == 0 ? "PASS TorchTest" : "FAIL TorchTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
