import ai.ingobia.voice.Target;

/**
 * A verb that changes something in the world does not run at a thing it cannot place.
 *
 * <p>His rule, 15 December: «كلم المطر» made a call. What is not known is asked about, and medicine, health and
 * fire always ask. A reminder about medicine is the reminder he asked for, not a dangerous action.
 */
public class TargetTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        t(Target.mustAsk("كلم المطر"), "a thing after a call verb is a question");
        t(Target.mustAsk("اتصل بالدستور"), "and with the preposition glued on");
        t(Target.mustAsk("كلم المطر واسأله على الإجازة"), "and inside a longer sentence");
        t(!Target.mustAsk("كلم محمود"), "a name is a person");
        t(!Target.mustAsk("كلم ماما"), "and so is «ماما»");
        t(!Target.mustAsk("ابعت لماما رسالة"), "a message to his mother runs");
        t(!Target.mustAsk("فكرني آخد الدوا قبل النوم"), "a reminder about medicine is the reminder he asked for");
        t(!Target.mustAsk("احسب ٢٠ في ٣"), "a calculator has no target to place");
        t(!Target.mustAsk(""), "nothing said is nothing");
        t(!Target.mustAsk("اتصل بالدكتور"), "a person named by their job is a person: «الدكتور»");
        t(!Target.mustAsk("كلم المدير"), "and so is «المدير»");
        // with a list of names the app can tell a person from a thing by name, not only by «ال»
        try {
            ai.ingobia.voice.Target.load(new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("tools/names-placeholder.tsv")), "UTF-8"));
        } catch (Throwable ignored) { }
        t(ai.ingobia.voice.Target.known() > 5, "the names list is there: " + ai.ingobia.voice.Target.known());
        t(!Target.mustAsk("كلم محمود"), "a name in the list is a person");
        t(Target.mustAsk("كلم المطر"), "a thing is still a question");
        t(Target.mustAsk("ابعت لسيارة رسالة"), "and a thing without «ال» too, once there is a list to check against");
        System.out.println(bad == 0 ? "TARGET: PASS" : "TARGET: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
