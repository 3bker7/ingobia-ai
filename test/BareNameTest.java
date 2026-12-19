import ai.ingobia.voice.ShippedPath;

/**
 * A name he says on its own is the app.
 *
 * <p>Measured 17 December on the full path: the held-out «noun» family was 14 of 53 - the app said nothing at
 * all about programs it knows by name, because the door and the parser both wanted a verb in front. What is not
 * a bare name stays what it was: a capability on its own still asks for what it is missing («المنبه» has no
 * time), a placeholder names nothing, and a name inside a longer request is that request's business.
 */
public class BareNameTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String[] out = new String[1];

        String[] names = {"الجيميل", "الخرايط", "الكروم", "الدرايف", "الاكس", "البريد", "الجوجل", "الترجمة"};
        int open = 0;
        StringBuilder silent = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            String got = ShippedPath.act(names[i], true, true, out);
            if ("OPEN".equals(got)) open++;
            else silent.append(" «").append(names[i]).append("»→").append(got);
        }
        t(open == names.length, "a program he names on its own is opened: " + open + " of " + names.length
                + (silent.length() == 0 ? "" : " - not opened:" + silent));

        // the long vowels are the same name: «بينتريست» is «بينترست», the name the table ships (19 December). The
        // rule only answers when one name owns the shape, so a fold can never choose between two apps.
        t(ai.ingobia.voice.KnownApps.folded("بينتريست").equals(ai.ingobia.voice.KnownApps.folded("بنترست")),
                "a name with its long vowels taken out is the same name");
        // and the name said alone opens: «بينترست» with the long vowels is «بنترست», and several spellings of one app
        // are not an ambiguity - only two different apps sharing a shape make the fold answer nothing (19 December)
        t("OPEN".equals(ShippedPath.act("بينترست", true, true, out)), "«بينترست» alone opens Pinterest");
        t("OPEN".equals(ShippedPath.act("بينتريست", true, true, out)), "and so does «بينتريست» with the long vowels");
        // «جوجل كروم»: the maker's name in front of the app's own name, the rule the app already uses inside a
        // request; said on its own it asked what to open (measured 19 December)
        t("OPEN".equals(ShippedPath.act("جوجل كروم", true, true, out)), "«جوجل كروم» alone opens Chrome");
        t("OPEN".equals(ShippedPath.act("جوجل درايف", true, true, out)), "and «جوجل درايف» opens Drive");
        // the first word of a two-word name: «سناب» is «سناب شات», and only when one app owns that first word -
        // «جوجل» starts كروم ودرايف وماب, so it opens the search app and nothing else (19 December)
        t("OPEN".equals(ShippedPath.act("سناب", true, true, out)), "«سناب» alone opens Snapchat");

        // a capability on its own is not a program: the alarm has no time in it, so the question is the answer
        String alarm = ShippedPath.act("المنبه", true, true, out);
        t(!"OPEN".equals(alarm), "«المنبه» alone is not opened as a program: " + alarm);

        // a placeholder is not a name
        String vague = ShippedPath.act("حاجة من التطبيقات", true, true, out);
        t(!"OPEN".equals(vague), "«حاجة من التطبيقات» names nothing and is not opened: " + vague);

        // a word that is not a program he has is not opened as one
        String unknown = ShippedPath.act("الزفت", true, true, out);
        t(!"OPEN".equals(unknown), "«الزفت» is not a program and is not opened: " + unknown);

        // a name inside a request keeps its request: it is not a bare name, so this rule does not touch it - and
        // the app asks for the message it does not have, which is the right answer for an unfinished request
        String inside = ShippedPath.act("ابعت رسالة على الواتساب", true, true, out);
        t(!"OPEN".equals(inside), "a name inside a request is not opened as a bare name: " + inside);

        System.out.println("BareNameTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
