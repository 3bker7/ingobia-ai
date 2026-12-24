import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Recipient;

import java.util.HashMap;
import java.util.Map;

/** Who the message is for: resolved against the contacts, and refused when two people fit. */
public class RecipientTest {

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

    /** A contact list where only whole, real names resolve. */
    static final class Book implements Recipient.Lookup {
        final Map<String, String> exact = new HashMap<String, String>();
        Book add(String name, String key) { exact.put(name, key); return this; }
        public String resolve(String name) {
            String k = exact.get(name);
            return k == null ? "" : k;
        }
    }

    /**
     * «بابا» and «بنتي» begin with «ب» and are not «بـ» + a name (20 December, sweeping every call form against every
     * person word: «كلم بابا» was spoken back as «ابا»).
     */
    static void kin() {
        ok("«بابا» is a person he names by his place", ai.ingobia.voice.Target.kin("بابا"));
        ok("«بنتي» too", ai.ingobia.voice.Target.kin("بنتي"));
        ok("«باسم» is not one of them", !ai.ingobia.voice.Target.kin("باسم"));
        eq("a call keeps the family word whole", ai.ingobia.voice.CommandParser.parse("كلم بابا").target, "بابا");
        eq("and the «بـ» of a name still comes off", ai.ingobia.voice.CommandParser.parse("اتصل بماما").target, "ماما");
    }

    public static void main(String[] a) {
        // the app always has its program table loaded, and the recipient reader uses it to skip a channel word
        try { KnownApps.load("assets/apps.tsv"); } catch (Exception e) { System.out.println("FAIL " + e); }
        kin();
        Book b = new Book()
                .add("عبد الرحمن", "c1")
                .add("محمود", "c2")
                .add("سارة", "c3")
                .add("محمد علي", "c4")
                .add("محمد", "c5");

        // ---- the case that motivated this: a two-word name that starts like another contact ----
        Recipient.Result r = Recipient.split("ابعت رسالة لعبد الرحمن أنا في الطريق", b);
        ok("it resolved", r.found());
        eq("to the two-word name", r.name, "عبد الرحمن");
        eq("with the body after it", r.body, "أنا في الطريق");
        // the old behaviour would have taken «عبد» as the name: that is what this replaces
        ok("and not to the first word alone", !r.name.equals("عبد"));

        // ---- a single word name ----
        Recipient.Result one = Recipient.split("ابعت رسالة لمحمود تمام", b);
        eq("a one-word name", one.name, "محمود");
        eq("and its body", one.body, "تمام");

        // ---- two candidates that resolve to two different people: it does not pick ----
        Recipient.Result two = Recipient.split("ابعت رسالة لمحمد علي أنا جاي", b);
        ok("two real names is an ambiguity", two.ambiguous);
        eq("and it says so", two.say, Recipient.AMBIGUOUS);
        ok("and it picked nobody", !two.found());

        // ---- a name that is not a contact resolves to nothing, and nothing is invented ----
        Recipient.Result none = Recipient.split("ابعت رسالة لفلان الفلاني كلام", b);
        ok("an unknown name resolves to nothing", !none.found());
        ok("and is not called ambiguous", !none.ambiguous);

        // ---- a sentence with no body ----
        Recipient.Result bare = Recipient.split("ابعت رسالة لسارة", b);
        eq("the name is still resolved", bare.name, "سارة");
        eq("and there is no body", bare.body, "");

        // ---- a body marker between the name and the words ----
        Recipient.Result marked = Recipient.split("ابعت رسالة لمحمود بتقول أنا وصلت", b);
        eq("the marker is not part of the body", marked.body, "أنا وصلت");

        // ---- a body that begins with «قول» keeps it ----
        Recipient.Result keeps = Recipient.split("ابعت رسالة لمحمود قول اني جاي", b);
        eq("a body starting with «قول» keeps the word", keeps.body, "قول اني جاي");
        ok("and the person is still resolved", keeps.found());

        // ---- nothing to parse stays nothing ----
        ok("an empty sentence resolves to nothing", !Recipient.split("", b).found());
        ok("null resolves to nothing", !Recipient.split(null, b).found());
        ok("no contact list resolves to nothing", !Recipient.split("ابعت رسالة لمحمود", null).found());

        // ---- a name that begins with the letters a preposition is made of keeps its letters ----
        Book letters = new Book()
                .add("كريم", "k1")
                .add("باسم", "k2")
                .add("لمياء", "k3")
                .add("ريم", "k4")
                .add("اسم", "k5")
                .add("مياء", "k6");
        eq("«كريم» is not «ريم»", Recipient.split("ابعت رسالة كريم اني جاي", letters).name, "كريم");
        eq("«باسم» is not «اسم»", Recipient.split("ابعت رسالة باسم اني جاي", letters).name, "باسم");
        eq("«لمياء» is not «مياء»", Recipient.split("ابعت رسالة لمياء اني جاي", letters).name, "لمياء");
        // and the glued preposition still comes off when the word as said is nobody
        eq("«للعبد» still finds «عبد»",
                Recipient.split("ابعت رسالة لمحمود اني جاي", b).name, "محمود");
        eq("a glued preposition on a two-word name still works",
                Recipient.split("ابعت رسالة لعبد الرحمن اني جاي", b).name, "عبد الرحمن");

        // «لـطارق» with the tatweel: only the «ل» was coming off and the book was asked for «ـطارق»، so a message
        // addressed to طارق asked «أبعت لمين؟» (found 24 December, driving split with the mirror's own book)
        Book tatweel = new Book().add("طارق", "n1").add("هدير", "n2").add("نور", "n3").add("محمود", "n4")
                .add("مراتي", "n5").add("ابني", "n6");
        eq("«لـطارق» is طارق", Recipient.split("ابعت رسالة لـطارق قوله اني جاي", tatweel).name, "طارق");
        eq("and the message behind the seam is kept", Recipient.split("ابعت رسالة لـطارق قوله اني جاي", tatweel).body, "اني جاي");
        eq("«لـهدير» is هدير", Recipient.split("ابعت واتس لـهدير قولها اني وصلت", tatweel).name, "هدير");
        eq("«لـنور» is نور", Recipient.split("ابعت رسالة لـنور فيها اني هتأخر", tatweel).name, "نور");
        // a program on the way to the person is not the person: «ابعت واتس لـهدير» started the name at «واتس»
        eq("«واتس» is a program, not the recipient",
                Recipient.split("ابعت واتس لـهدير قولها اني وصلت", tatweel).name, "هدير");
        // and a name that is nobody still resolves to nobody, so the app asks
        eq("a name the book does not have stays nobody",
                Recipient.split("ابعت رسالة لـسلمى اني جاي", tatweel).name, "");

        // the seam between the name and the message: a speaking verb carrying the person is the seam, a bare «قول» is
        // not - a message can begin with it. The forms with the pronoun were going out inside the message (24 December)
        eq("«قوله» is the seam, not the message",
                Recipient.split("ابعت رسالة لـطارق قوله اني جاي", tatweel).body, "اني جاي");
        eq("«قولها» is the seam", Recipient.split("ابعت واتس لـهدير قولها اني وصلت", tatweel).body, "اني وصلت");
        eq("«قوله» before one word", Recipient.split("ابعت واتس لـمحمود قوله تمام", tatweel).body, "تمام");
        eq("«بلغه» is the seam too", Recipient.split("ابعت رسالة لـطارق بلغه اني جاي", tatweel).body, "اني جاي");
        eq("a bare «قول» stays in the message",
                Recipient.split("ابعت رسالة لـطارق قول اني جاي", tatweel).body, "قول اني جاي");
        eq("and a message with no seam keeps its words",
                Recipient.split("ابعت رسالة لـنور فيها اني هتأخر", tatweel).body, "اني هتأخر");

        // the «و» that opens the message body is not a conjunction: one send, not two requests (main, 24 December)
        eq("the seam joins", Recipient.joinSeam("ابعت لمحمود وقوله اني جاي"), "ابعت لمحمود قوله اني جاي");
        eq("and it joins for «قولها» too", Recipient.joinSeam("ابعت واتس لـهدير وقولها اني وصلت"),
                "ابعت واتس لـهدير قولها اني وصلت");
        eq("a real second request is left alone", Recipient.joinSeam("ابعت رسالة لـطارق وافتح لينكد ان"),
                "ابعت رسالة لـطارق وافتح لينكد ان");
        eq("a «و» on an ordinary word is left alone", Recipient.joinSeam("افتح الكاميرا وصور"), "افتح الكاميرا وصور");
        eq("one send through the shipped path",
                ai.ingobia.voice.ShippedPath.detail("ابعت لمحمود وقوله اني جاي"), "to=محمود body=اني جاي");
        ok("and it is not two requests", !ai.ingobia.voice.Split.secondRequest("ابعت لمحمود وقوله اني جاي"));
        ok("while a real two-request sentence still is", ai.ingobia.voice.Split.secondRequest("ابعت رسالة لـطارق وافتح لينكد ان"));

        // two names is a second recipient, not the message: «ابعت رسالة لمحمود وطارق» carried «وطارق» as the text
        ok("two names is a question", Recipient.split("ابعت رسالة لمحمود وطارق", tatweel).ambiguous);
        ok("and nothing is resolved for it", !Recipient.split("ابعت رسالة لمحمود وطارق", tatweel).found());
        ok("a body that is not a name is still a body",
                !Recipient.split("ابعت رسالة لمحمود قوله اني جاي", tatweel).ambiguous);

        System.out.println("RecipientTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
