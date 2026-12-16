import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Waw;

/**
 * A «و» stuck to the front of the first word is one request joined to what came before, and it must not go silent.
 *
 * <p>Measured, 16 December: seven of ten joined sentences said nothing at all while the plain sentence worked. And the
 * fix must be one way only: a real word that begins with «و» keeps its letters, because its sentence already works.
 */
public class WawTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        t(Waw.glued("وافتح واتساب"), "«وافتح» is a joined «و»");
        t(Waw.glued(" وكلم ماما"), "and so is «وكلم» after a space");
        t(!Waw.glued("افتح واتساب"), "a word that starts with anything else is not joined");
        t(!Waw.glued("و"), "a «و» on its own is not a joined word");
        t(!Waw.glued("و افتح"), "a «و» with a space after it is a word of its own, not a prefix");

        t(Waw.strip("وافتح واتساب").equals("افتح واتساب"), "stripping gives the word underneath");

        // the seven that went silent now read like the plain sentence
        String[] joined = {"وافتح واتساب", "واقفل النور", "وكلم ماما", "وشغل يوتيوب",
            "وابعت رسالة لمحمود", "ونبهني بعد ساعة", "وافتح الكاميرا"};
        String[] plain = {"افتح واتساب", "اقفل النور", "كلم ماما", "شغل يوتيوب",
            "ابعت رسالة لمحمود", "نبهني بعد ساعة", "افتح الكاميرا"};
        for (int i = 0; i < joined.length; i++) {
            t(Waw.maybe(joined[i]).equals(plain[i]), "«" + joined[i] + "» reads as «" + plain[i] + "»");
        }

        // a real word that begins with «و» is never touched, whatever it does
        String[] real = {"واحد", "وقت", "وردة", "وصلت", "وحش"};
        for (int i = 0; i < real.length; i++) {
            t(Waw.maybe(real[i]).equals(real[i]), "«" + real[i] + "» keeps its letters");
        }
        t(Waw.maybe("افتح واتساب").equals("افتح واتساب"), "a sentence that already works is left alone");

        // and the reading it lands on is an action, not a question
        t(CommandParser.parse(Waw.maybe("وافتح واتساب")).type != Command.UNKNOWN, "the joined sentence lands on a real intent");
        System.out.println(bad == 0 ? "WAW: PASS" : "WAW: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
