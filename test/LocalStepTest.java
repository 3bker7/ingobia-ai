import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.LocalStep;
import ai.ingobia.voice.RouteSession;
import ai.ingobia.voice.Skel;

import java.util.ArrayList;
import java.util.List;

/**
 * The local brain's hand: a step that names a control, resolved against the screen that is actually in front.
 *
 * No model named the view id, so the id comes from the map the phone built and the screen it can read now. When
 * the screen cannot offer the control the answer is "" and a sentence he can act on, never a guess and never a
 * tap at a remembered place.
 */
public class LocalStepTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Skel screen(String id) {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        raws.add(new Skel.Raw("Button", id, 900, 1700, 120, 120, true, false, false, "", "زر"));
        raws.add(new Skel.Raw("Text", "com.example:id/title", 40, 100, 600, 90, false, false, false, "عنوان", ""));
        return Skel.of(raws, 1080, 1920, 60);
    }

    static Skel withField(String id) {
        List<Skel.Raw> raws = new ArrayList<Skel.Raw>();
        raws.add(new Skel.Raw("EditText", id, 900, 1700, 120, 120, false, true, false, "", "زر"));
        raws.add(new Skel.Raw("Text", "com.example:id/title", 40, 100, 600, 90, false, false, false, "عنوان", ""));
        return Skel.of(raws, 1080, 1920, 60);
    }

    /** One screen of one app, as the map stores it: package, signature, title, then one row per control. */
    static AppMap mapFor(String pkg, Skel skel, String label, String id, String kind) {
        String key = RouteSession.key(pkg, skel);
        return AppMap.decode(pkg + "\t" + key + "\tWhatsApp\t" + label + "\t" + id + "\t" + kind + "\t");
    }

    public static void main(String[] args) {
        String pkg = "com.whatsapp";
        String label = "الحالة";
        Skel here = screen("com.whatsapp:id/status");
        AppMap map = mapFor(pkg, here, label, "com.whatsapp:id/status", "CLICK");

        // --- a control the screen names is found, and the id is the map's answer
        ok("the label resolves to the control's id",
                LocalStep.resolve(map, pkg, here, label).equals("com.whatsapp:id/status"));
        ok("and it is a move that goes", LocalStep.move(map, pkg, here, label).go());
        ok("with nothing to say", LocalStep.why(map, pkg, here, label).length() == 0);

        // --- a screen the map has never seen is not a place to guess
        Skel other = screen("com.whatsapp:id/other");
        ok("an unknown screen resolves to nothing", LocalStep.resolve(map, pkg, other, label).length() == 0);
        ok("and says the screen is unknown", LocalStep.why(map, pkg, other, label).indexOf("مش معروفة") >= 0);

        // --- a control that is not on this screen is not invented
        ok("a label that is not on the screen resolves to nothing",
                LocalStep.resolve(map, pkg, here, "حاجة تانية").length() == 0);
        ok("and says it cannot find it", LocalStep.why(map, pkg, here, "حاجة تانية").indexOf("مش لاقي") >= 0);

        // --- a field is not a button, and pressing it is not what the step meant
        Skel field = withField("com.whatsapp:id/type");
        AppMap fieldMap = mapFor(pkg, field, "الكتابة", "com.whatsapp:id/type", "EDIT");
        ok("a text field is not pressed", LocalStep.resolve(fieldMap, pkg, field, "الكتابة").length() == 0);
        ok("and says it is a place to write", LocalStep.why(fieldMap, pkg, field, "الكتابة").indexOf("كتابة") >= 0);

        // --- nothing at all is still a sentence, not a crash
        ok("no map is a refusal", LocalStep.resolve(null, pkg, here, label).length() == 0);
        ok("and says the app is not known yet", LocalStep.why(null, pkg, here, label).indexOf("ماعرفش") >= 0);
        ok("an empty map is the same", LocalStep.resolve(new AppMap(), pkg, here, label).length() == 0);
        ok("a screen that cannot be read is a refusal",
                LocalStep.resolve(map, pkg, null, label).length() == 0);
        ok("and says the screen cannot be read", LocalStep.why(map, pkg, null, label).indexOf("مش قادر أقرا") >= 0);
        ok("a step with no label is a refusal", LocalStep.resolve(map, pkg, here, "").length() == 0);
        ok("and says the step has no name", LocalStep.why(map, pkg, here, "").indexOf("مالهاش اسم") >= 0);

        System.out.println("LocalStepTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
