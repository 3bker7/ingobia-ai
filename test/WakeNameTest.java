import ai.ingobia.voice.Lead;
import ai.ingobia.voice.Talk;
import ai.ingobia.voice.WakeName;
import java.util.List;

/**
 * The name in «إعدادات AI» is the name the app answers to.
 *
 * <p>Ahmed, 16 December: the row saved a name and the app only ever listened for «يا إنجوبيا», so the screen
 * promised something that did not happen. These checks are about the promise: change the name, and what the app
 * hears changes with it.
 */
public final class WakeNameTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // --- the name he chose is a shape the app listens for
        List<String> withAhmed = WakeName.variants("أحمد");
        ok("the chosen name is one of the shapes: " + withAhmed, withAhmed.contains("احمد"));
        ok("and the app's own name stays a way in, so a rename never locks him out",
                withAhmed.contains("انجوبيا"));
        ok("the default name is the app's own", WakeName.variants("").contains("انجوبيا"));
        ok("«يا» in front is not part of the name", WakeName.variants("يا أحمد").contains("احمد"));
        ok("a name of spaces is not a name", WakeName.variants("   ").contains("انجوبيا"));

        // --- what the app hears with the new name
        ok("he calls it by the new name and it hears him", WakeName.has("يا أحمد ابعت رسالة", "أحمد"));
        ok("and the sentence after the name is what is left",
                "ابعت رسالة".equals(WakeName.strip("يا أحمد ابعت رسالة", "أحمد")));
        ok("the app's own name still works", WakeName.has("يا انجوبيا ابعت رسالة", "أحمد"));
        ok("a sentence with no name at all is not a call", !WakeName.has("ابعت رسالة لأمي", "أحمد"));
        ok("and stripping leaves it alone", "ابعت رسالة لأمي".equals(WakeName.strip("ابعت رسالة لأمي", "أحمد")));
        ok("another name is not this app's name", !WakeName.has("يا محمود ابعت رسالة", "أحمد"));

        // --- the same name reaches the two rules that look for it by hand
        ok("a sentence that opens with his name is a request, not talk",
                !Talk.declarative("يا أحمد عايز أكلم سارة", "أحمد"));
        ok("and a sentence about his past stays talk, name or no name",
                Talk.declarative("كنت عايز أكلم سارة", "أحمد"));
        ok("his name in front of a request is taken off before the parser reads it",
                "ابعت رسالة لأمي".equals(Lead.strip("يا أحمد ابعت رسالة لأمي", "أحمد")));
        ok("with the default name nothing changes",
                "ابعت رسالة لأمي".equals(Lead.strip("ابعت رسالة لأمي", "")));

        // --- and the name on its own is a call, not a request with nothing in it
        ok("a name alone is still a call", WakeName.has("يا أحمد", "أحمد"));
        ok("and nothing is left of it", WakeName.strip("يا أحمد", "أحمد").length() == 0);

        System.out.println("WakeNameTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
