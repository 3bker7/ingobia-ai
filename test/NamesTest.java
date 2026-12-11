import ai.ingobia.voice.Names;
import ai.ingobia.voice.Pick;

/** The name rules: no folding that merges two people, cheap confusion pairs, article forms, thin margin asks. */
public class NamesTest {
    static int bad = 0;

    static void score(String name, String said, int atLeast, int atMost) {
        int s = Names.score(name, said);
        boolean ok = s >= atLeast && s <= atMost;
        if (!ok) bad++;
        System.out.println((ok ? "OK   " : "BAD  ") + "score(" + name + ", " + said + ")=" + s
                + " wanted " + atLeast + ".." + atMost);
    }

    static void margin(int best, int second, boolean want) {
        boolean got = Names.thinMargin(best, second);
        if (got != want) bad++;
        System.out.println((got == want ? "OK   " : "BAD  ") + "thinMargin(" + best + "," + second + ")=" + got);
    }

    static void dist(String a, String b, double want) {
        double d = Names.dist(Names.light(a), Names.light(b));
        boolean ok = Math.abs(d - want) < 0.01;
        if (!ok) bad++;
        System.out.println((ok ? "OK   " : "BAD  ") + "dist(" + a + "," + b + ")=" + d + " wanted " + want);
    }

    public static void main(String[] a) {
        // the whole name is the whole name
        score("محمود", "محمود", 100, 100);
        score("محمود أحمد", "محمود", 92, 92);
        score("محمود أحمد علي", "محمود", 92, 92);
        // «ال» on one side only is the same name
        score("النور", "نور", 99, 99);
        score("نور", "النور", 99, 99);
        // a confusion pair is a cheap edit, not a different person
        dist("سالم", "صالم", 0.35);
        dist("تامر", "طامر", 0.35);
        dist("كريم", "قريم", 0.35);
        dist("سلمى", "سلمه", 0.35);
        score("سالم", "صالم", 90, 90);          // heard right enough to offer, never certain on its own
        // and it is NOT folded into the same key: two real contacts stay two
        score("سالم", "سالم", 100, 100);
        score("صالح", "سالم", 0, 80);
        // a different name stays a different name
        score("محمد", "مصطفى", 0, 40);
        score("سارة", "نورة", 0, 60);
        // a transposition costs one edit
        dist("احمد", "احدم", 1.0);
        // Latin written in Arabic letters still fits
        score("Mahmoud Ali", "mahmoud", 92, 100);
        // empty and junk never match
        score("", "محمود", 0, 0);
        score("محمود", "", 0, 0);
        // the margin rule: a thin margin always asks
        margin(100, 92, true);
        margin(100, 60, false);
        margin(92, 40, false);       // one whole word of the name is certain, and 40 is not close
        margin(70, 0, true);
        margin(0, 0, true);
        margin(99, 85, true);
        System.out.println(bad == 0 ? "ALL PASS" : (bad + " FAILED"));
    }
}
