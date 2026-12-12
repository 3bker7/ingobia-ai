import ai.ingobia.voice.Skel;

import java.util.ArrayList;
import java.util.List;

/**
 * The screen as structure, never as content. This is the test that has to hold before anything about a
 * screen may leave the phone: Arabic words, names, numbers and message text go in, and the encoded
 * skeleton comes out with none of them in it.
 */
public class SkelTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Skel.Raw raw(String cls, String id, int x, int y, int w, int h, boolean clickable,
                        boolean editable, String text, String desc) {
        return new Skel.Raw(cls, id, x, y, w, h, clickable, editable, false, text, desc);
    }

    /** A WhatsApp-like screen full of the things that must never leave: names, a message, a number. */
    static List<Skel.Raw> chat() {
        List<Skel.Raw> r = new ArrayList<Skel.Raw>();
        r.add(raw("android.widget.FrameLayout", "", 0, 0, 1080, 1920, false, false, "", ""));
        r.add(raw("android.widget.TextView", "com.whatsapp:id/conversation_contact_name",
                40, 120, 600, 90, false, false, "محمود عبد الرحمن", ""));
        r.add(raw("android.widget.TextView", "com.whatsapp:id/message_text",
                60, 400, 700, 120, false, false, "انا في الطريق والسلام عليكم", ""));
        r.add(raw("android.widget.TextView", "com.whatsapp:id/date",
                60, 520, 200, 60, false, false, "١٢/١٢/٢٠٢٦", ""));
        r.add(raw("android.widget.EditText", "com.whatsapp:id/entry",
                60, 1750, 800, 100, true, true, "اكتب رسالة", ""));
        r.add(raw("android.widget.ImageButton", "com.whatsapp:id/send",
                900, 1750, 120, 100, true, false, "", "Send"));
        return r;
    }

    public static void main(String[] a) {
        Skel s = Skel.of(chat(), 1080, 1920, 60);
        String enc = s.encode();

        // ---- the structure is there ----
        ok("the contact name node is kept by its id", s.hasId("conversation_contact_name"));
        ok("the message field is kept as a field", s.hasRole("field"));
        ok("the send button is kept", s.hasId("send"));
        ok("the screen is not empty", !s.empty());

        // ---- and the content is not ----
        String[] secrets = {"محمود", "عبد", "الرحمن", "الطريق", "السلام", "عليكم", "١٢", "٢٠٢٦", "اكتب", "رسالة"};
        for (int i = 0; i < secrets.length; i++) {
            ok("«" + secrets[i] + "» does not survive", enc.indexOf(secrets[i]) < 0);
        }
        ok("no Arabic letter survives at all", noArabic(enc));
        ok("no Arabic-Indic digit survives at all", noArabicDigits(enc));
        ok("no Latin content word survives", enc.indexOf("Send") < 0);

        // ---- but the shape does: a plan needs to know a field and a button were there ----
        String fieldLine = lineWith(enc, "field|entry|");
        String sendLine = lineWith(enc, "button|send|");
        ok("the field is kept as a field", fieldLine.length() > 0);
        ok("and says it can be typed into", fieldLine.indexOf("|ce-|") > 0);
        ok("the send button is kept as a button", sendLine.length() > 0);
        ok("and says it can be tapped", sendLine.indexOf("|c--|") > 0);

        // ---- the digest is stable, and changes when the structure does ----
        Skel again = Skel.of(chat(), 1080, 1920, 60);
        ok("the same screen gives the same digest", s.digest().equals(again.digest()));
        List<Skel.Raw> changed = chat();
        changed.add(raw("android.widget.Button", "com.whatsapp:id/ok", 100, 900, 200, 80, true, false, "تمام", ""));
        ok("a different screen gives a different digest", !s.digest().equals(Skel.of(changed, 1080, 1920, 60).digest()));

        // ---- the grid makes a plan resolution-independent ----
        Skel small = Skel.of(chat(), 540, 960, 60);
        ok("the same screen at half the size lands in the same cells",
                s.nodes.get(s.nodes.size() - 1).cell.equals(small.nodes.get(small.nodes.size() - 1).cell));

        // ---- a text of the same length as another is the same marker: length is not content ----
        List<Skel.Raw> one = new ArrayList<Skel.Raw>();
        one.add(raw("android.widget.TextView", "x", 0, 0, 100, 100, false, false, "محمود", ""));
        List<Skel.Raw> two = new ArrayList<Skel.Raw>();
        two.add(raw("android.widget.TextView", "x", 0, 0, 100, 100, false, false, "سارة", ""));
        ok("two different names of the same length are the same skeleton",
                Skel.of(one, 1080, 1920, 60).encode().equals(Skel.of(two, 1080, 1920, 60).encode()));

        // ---- nothing read at all is empty, and empty is not a pass ----
        ok("an unreadable screen is empty", Skel.of(new ArrayList<Skel.Raw>(), 1080, 1920, 60).empty());
        ok("a null list is empty too", Skel.of(null, 1080, 1920, 60).empty());

        // ---- the bound holds ----
        List<Skel.Raw> many = new ArrayList<Skel.Raw>();
        for (int i = 0; i < 500; i++) many.add(raw("android.widget.Button", "b" + i, 0, 0, 10, 10, true, false, "", ""));
        ok("a long screen is bounded", Skel.of(many, 1080, 1920, 60).nodes.size() == 60);

        System.out.println("SkelTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static boolean noArabic(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0600' && c <= '\u06FF') return false;
            if (c >= '\u0660' && c <= '\u0669') return false;
        }
        return true;
    }

    static boolean noArabicDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') return false;
        }
        return true;
    }

    /** The encoded line that starts with this prefix, or "" when there is none. */
    static String lineWith(String enc, String prefix) {
        String[] lines = enc.split("\n");
        for (int i = 0; i < lines.length; i++) if (lines[i].startsWith(prefix)) return lines[i];
        return "";
    }
}
