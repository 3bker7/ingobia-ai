import ai.ingobia.voice.Revalidate;

import java.util.ArrayList;
import java.util.List;

/**
 * The number, checked again at the moment of the act.
 *
 * The cases are the four things that can happen between his confirmation and the dial: the number is the same,
 * the contact's number was changed, the contact was deleted, and the contacts could not be read at all.
 */
public class RevalidateTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static List<String[]> list(String... pairs) {
        List<String[]> l = new ArrayList<String[]>();
        for (int i = 0; i + 1 < pairs.length; i += 2) l.add(new String[]{pairs[i], pairs[i + 1]});
        return l;
    }

    public static void main(String[] a) {
        List<String[]> live = list("محمود عبد الرحمن", "+201012345678", "سمر", "01011112222");

        ok("the same number goes ahead",
                Revalidate.check("محمود عبد الرحمن", "+201012345678", live) == Revalidate.SAME);
        ok("the same number written another way still goes ahead",
                Revalidate.check("محمود عبد الرحمن", "01012345678", live) == Revalidate.SAME);

        ok("a changed number stops",
                Revalidate.check("محمود عبد الرحمن", "+201099999999", live) == Revalidate.CHANGED);
        ok("a deleted contact stops",
                Revalidate.check("حد مش موجود", "+201012345678", live) == Revalidate.GONE);
        ok("an unreadable list stops",
                Revalidate.check("محمود عبد الرحمن", "+201012345678", null) == Revalidate.UNREADABLE);

        ok("the same number has nothing to say", Revalidate.said(Revalidate.SAME, "محمود").length() == 0);
        ok("a changed number says which contact", Revalidate.said(Revalidate.CHANGED, "محمود").indexOf("محمود") >= 0);
        ok("a deleted contact says which contact", Revalidate.said(Revalidate.GONE, "سمر").indexOf("سمر") >= 0);
        ok("every stop is a sentence he can hear",
                Revalidate.said(Revalidate.CHANGED, "x").length() > 15
                        && Revalidate.said(Revalidate.GONE, "x").length() > 15
                        && Revalidate.said(Revalidate.UNREADABLE, "x").length() > 15);

        System.out.println("RevalidateTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
